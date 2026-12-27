import importlib
import hashlib
import unittest
from unittest.mock import patch
from contextlib import redirect_stdout
import io


class TransitionTests(unittest.TestCase):
    def service(self):
        return dict(id="srv-example", ownerId="own-example", type="web_service", suspended="not_suspended",
                    autoDeployTrigger="off", repo="https://github.com/example/app", branch="acceptance",
                    serviceDetails=dict(runtime="docker", plan="free"))

    def source(self, image):
        return dict(id="src-example", ownerId="own-example",
                    image=dict(imageUrl=image), serviceLinks=[])

    def test_builds_only_image_configuration_for_exact_service(self):
        transition = importlib.import_module("render_transition")
        image = "ghcr.io/example/app@sha256:" + "a" * 64
        payload = transition.plan(self.service(), "srv-example", "own-example", "example/app", image,
                                  "src-example", self.source(image))
        self.assertEqual(payload, {"buildSourceId": "src-example", "autoDeployTrigger": "off"})

    def test_rejects_unexpected_source_or_automatic_deploy(self):
        transition = importlib.import_module("render_transition")
        image = "ghcr.io/example/app@sha256:" + "a" * 64
        for change in (dict(id="srv-other"), dict(ownerId="own-other"), dict(repo="https://github.com/other/app"),
                       dict(autoDeployTrigger="commit"), dict(suspended="suspended"),
                       dict(serviceDetails=dict(runtime="native", plan="free")),
                       dict(serviceDetails=dict(runtime="docker", plan="starter"))):
            with self.subTest(change=change), self.assertRaises(ValueError):
                transition.plan(dict(self.service(), **change), "srv-example", "own-example", "example/app",
                                image, "src-example", self.source(image))

    def test_previous_deployment_must_match(self):
        transition = importlib.import_module("render_transition")
        commit = "a" * 40
        entries = [{"deploy": {"id": "dep-example", "status": "live", "commit": {"id": commit}}}]
        transition.verify_live_deploy(entries, "dep-example", commit)
        for dep, sha in (("dep-other", commit), ("dep-example", "b" * 40)):
            with self.assertRaises(ValueError):
                transition.verify_live_deploy(entries, dep, sha)

    def test_transition_is_disabled_without_protected_opt_in(self):
        transition = importlib.import_module("render_transition")
        with patch.dict("os.environ", {}, clear=True), patch.object(transition, "request") as request:
            with self.assertRaises(SystemExit):
                transition.main()
            request.assert_not_called()

    def environment(self):
        return dict(MAKERVERSE_RENDER_TRANSITION_AUTHORIZED="true", CANDIDATE_COMMIT="b" * 40,
                    CANDIDATE_DIGEST="sha256:" + "a" * 64, EVIDENCE_REFERENCE="test",
                    RENDER_SERVICE_ID="srv-example", MAKERVERSE_RELEASE_SERVICE_ID="srv-example",
                    CANDIDATE_IMAGE="ghcr.io/example/app@sha256:" + "a" * 64, REPOSITORY="example/app",
                    RENDER_DEPLOY_HOOK="https://api.render.com/deploy/srv-example?key=test",
                    RENDER_API_KEY="test", MAKERVERSE_RENDER_OWNER_ID="own-example",
                    MAKERVERSE_RENDER_PREVIOUS_DEPLOY_ID="dep-example",
                    MAKERVERSE_RENDER_PREVIOUS_COMMIT="c" * 40,
                    MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID="src-example")

    def test_transition_checks_authority_and_live_deploy_before_patch(self):
        transition = importlib.import_module("render_transition")
        live = [{"deploy": {"id": "dep-example", "status": "live", "commit": {"id": "d" * 40}}}]
        with patch.dict("os.environ", self.environment(), clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization") as authority, patch.object(
                transition, "request", side_effect=[self.service(), self.source(
                    self.environment()["CANDIDATE_IMAGE"]), live]) as request:
            with self.assertRaises(SystemExit):
                transition.main()
            authority.assert_called_once()
            self.assertTrue(all(len(call.args) == 2 for call in request.call_args_list))

    def test_verified_transition_patches_only_configuration(self):
        transition = importlib.import_module("render_transition")
        env = self.environment()
        live = [{"deploy": {"id": "dep-example", "status": "live", "commit": {"id": "c" * 40}}}]
        updated = dict(self.service(), repo="", imagePath=env["CANDIDATE_IMAGE"],
                       buildSourceId=env["MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID"],
                       serviceDetails=dict(runtime="image", plan="free"))
        with patch.dict("os.environ", env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization") as authority, patch.object(
                transition, "request", side_effect=[self.service(), self.source(env["CANDIDATE_IMAGE"]),
                                                    live, {}, updated]) as request, redirect_stdout(io.StringIO()):
            transition.main()
            authority.assert_called_once_with("test", "b" * 40, "sha256:" + "a" * 64)
            self.assertEqual(request.call_args_list[3].args[2], "PATCH")
            self.assertEqual(request.call_args_list[3].args[3]["buildSourceId"],
                             env["MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID"])
            self.assertEqual(len(request.call_args_list), 5)

    def test_requires_immutable_matching_image(self):
        transition = importlib.import_module("render_transition")
        for image in ("ghcr.io/example/app:main", "ghcr.io/other/app@sha256:" + "a" * 64):
            with self.assertRaises(ValueError):
                transition.plan(self.service(), "srv-example", "own-example", "example/app", image,
                                "src-example", self.source(image))

    def test_rejects_wrong_or_shared_build_source(self):
        transition = importlib.import_module("render_transition")
        image = "ghcr.io/example/app@sha256:" + "a" * 64
        for change in (dict(id="src-other"), dict(ownerId="own-other"), dict(git={ "branch": "main" }),
                       dict(image=dict(imageUrl="ghcr.io/example/app:latest")),
                       dict(serviceLinks=[dict(id="srv-other")])):
            with self.subTest(change=change), self.assertRaises(ValueError):
                transition.plan(self.service(), "srv-example", "own-example", "example/app", image,
                                "src-example", dict(self.source(image), **change))

    def provisioned_source(self, image):
        return dict(self.source(image), name="makerverse-" + hashlib.sha256(image.encode()).hexdigest()[:32],
                    image=dict(ownerId="own-example", imageUrl=image))

    def test_provisions_unlinked_image_without_service_or_plan_changes(self):
        transition = importlib.import_module("render_transition")
        image = self.environment()["CANDIDATE_IMAGE"]
        source = self.provisioned_source(image)
        with patch.object(transition, "request", side_effect=[[], source, source]) as request:
            source_id, actual = transition.provision_image_source(
                "test", self.service(), "srv-example", "own-example", "example/app", image)
        self.assertEqual((source_id, actual), ("src-example", source))
        post = request.call_args_list[1].args
        self.assertEqual(post[:3], ("test", "build-sources", "POST"))
        self.assertEqual(post[3], dict(ownerId="own-example", name=source["name"], image=source["image"]))
        self.assertNotIn("serviceIds", post[3])

    def test_reuses_exact_source_and_rejects_ambiguous_or_shared_source(self):
        transition = importlib.import_module("render_transition")
        image = self.environment()["CANDIDATE_IMAGE"]
        source = self.provisioned_source(image)
        page = [{"buildSource": source, "cursor": "next"}]
        with patch.object(transition, "request", side_effect=[page, [], source]) as request:
            self.assertEqual(transition.provision_image_source(
                "test", self.service(), "srv-example", "own-example", "example/app", image)[0], "src-example")
            self.assertTrue(all(len(call.args) == 2 for call in request.call_args_list))
        for bad_page, fresh in ((page + page, None), (page, dict(source, serviceLinks=[{"id": "srv-other"}])),
                                (page, dict(source, image={"ownerId": "own-other", "imageUrl": image}))):
            responses = [bad_page, []] + ([fresh] if fresh else [])
            with self.subTest(fresh=fresh), patch.object(transition, "request", side_effect=responses) as request:
                with self.assertRaises(ValueError):
                    transition.provision_image_source("test", self.service(), "srv-example", "own-example",
                                                     "example/app", image)
                self.assertTrue(all(len(call.args) == 2 for call in request.call_args_list))

    def test_provision_requires_authorization_and_unchanged_live_deployment(self):
        transition = importlib.import_module("render_transition")
        env = self.environment()
        env.pop("MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID")
        env["MAKERVERSE_RENDER_PROVISION_IMAGE_SOURCE"] = "true"
        live = [{"deploy": {"id": "dep-other", "status": "live", "commit": {"id": "c" * 40}}}]
        with patch.dict("os.environ", env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization", side_effect=ValueError), patch.object(
                transition, "request") as request:
            with self.assertRaises(SystemExit):
                transition.main()
            request.assert_not_called()
        with patch.dict("os.environ", env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization"), patch.object(
                transition, "request", side_effect=[self.service(), live]) as request:
            with self.assertRaises(SystemExit):
                transition.main()
            self.assertTrue(all(len(call.args) == 2 for call in request.call_args_list))

    def test_provision_then_rechecks_live_before_configuration_patch(self):
        transition = importlib.import_module("render_transition")
        env = self.environment()
        env.pop("MAKERVERSE_RENDER_IMAGE_BUILD_SOURCE_ID")
        env["MAKERVERSE_RENDER_PROVISION_IMAGE_SOURCE"] = "true"
        source = self.provisioned_source(env["CANDIDATE_IMAGE"])
        live = [{"deploy": {"id": "dep-example", "status": "live", "commit": {"id": "c" * 40}}}]
        changed = [{"deploy": {"id": "dep-new", "status": "live", "commit": {"id": "d" * 40}}}]
        with patch.dict("os.environ", env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization"), patch.object(
                transition, "request", side_effect=[self.service(), live, [], source, source, changed]) as request:
            with self.assertRaises(SystemExit):
                transition.main()
            self.assertEqual([c.args[2] for c in request.call_args_list if len(c.args) > 2], ["POST"])

    def test_provision_rejects_conflicting_existing_source_id(self):
        transition = importlib.import_module("render_transition")
        env = dict(self.environment(), MAKERVERSE_RENDER_PROVISION_IMAGE_SOURCE="true")
        with patch.dict("os.environ", env, clear=True), patch(
                "verify_wp14_candidate.verify_release_authorization"), patch.object(
                transition, "request", return_value=self.service()) as request:
            with self.assertRaises(SystemExit):
                transition.main()
            self.assertEqual(request.call_count, 1)


if __name__ == "__main__":
    unittest.main()
