"""Request an authorized, digest-bound Render API deployment."""
import os
import re

from render_transition import request, verify_live_deploy


def validate_service(service, service_id, image):
    """Render image overrides require an image-backed service in the same repository."""
    repository = image.split("@", 1)[0]
    configured = (service.get("imagePath") or "").split("@", 1)[0]
    if ":" in configured.rsplit("/", 1)[-1]:
        configured = configured.rsplit(":", 1)[0]
    if (service.get("id") != service_id or service.get("type") != "web_service"
            or service.get("suspended") != "not_suspended"
            or service.get("autoDeployTrigger") != "off" or service.get("repo")
            or not configured or configured != repository):
        raise ValueError("Service is not an eligible image-backed deployment target")


def main():
    from verify_wp14_candidate import verify_release_authorization

    env = os.environ
    try:
        service_id = env["RENDER_SERVICE_ID"]
        commit, digest = env["CANDIDATE_COMMIT"], env["CANDIDATE_DIGEST"]
        repository, image = env["REPOSITORY"].lower(), env["CANDIDATE_IMAGE"]
        token = env["RENDER_API_KEY"]
        if (not re.fullmatch(r"srv-[a-z0-9]+", service_id)
                or service_id != env["MAKERVERSE_RELEASE_SERVICE_ID"]
                or not re.fullmatch(r"[a-z0-9_.-]+/[a-z0-9_.-]+", repository)
                or not re.fullmatch(r"[0-9a-f]{40}", commit)
                or not re.fullmatch(r"sha256:[0-9a-f]{64}", digest)
                or image != "ghcr.io/" + repository + "@" + digest or not token):
            raise ValueError("Invalid deployment binding")
        verify_release_authorization(env["EVIDENCE_REFERENCE"], commit, digest)
        path = "services/" + service_id
        service = request(token, path)
        validate_service(service, service_id, image)
        if (service.get("ownerId") != env["MAKERVERSE_RENDER_OWNER_ID"]
                or service.get("imagePath") != image):
            raise ValueError("Render image or owner binding mismatch")
        verify_live_deploy(request(token, path + "/deploys?limit=20"),
                           env["MAKERVERSE_RENDER_PREVIOUS_DEPLOY_ID"],
                           env["MAKERVERSE_RENDER_PREVIOUS_COMMIT"])
    except (KeyError, ValueError, TypeError, OSError, AttributeError):
        raise SystemExit("Render deployment preflight failed; no deploy requested.") from None

    try:
        # Render accepts imageUrl for image-backed services. Do not retry an
        # ambiguous POST because the provider may already have accepted it.
        request(token, path + "/deploys", "POST", {"imageUrl": image})
    except (ValueError, TypeError, OSError, AttributeError):
        raise SystemExit("Render deployment request outcome unknown. Inspect the provider before retrying.") from None
    print("Deployment requested. Verify provider rollout and run the approved smoke workflow.")


if __name__ == "__main__":
    main()
