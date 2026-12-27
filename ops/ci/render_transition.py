"""Protected Render backing transition. No deployment is requested by this module."""
import json
import os
import re
import urllib.error
import urllib.request


def plan(service, service_id, owner_id, repository, image, credential_id):
    if (not re.fullmatch(r"srv-[a-z0-9]+", service_id)
            or not re.fullmatch(r"[a-z]+-[a-z0-9]+", owner_id)
            or not re.fullmatch(r"[a-z0-9_.-]+/[a-z0-9_.-]+", repository.lower())
            or not re.fullmatch(r"ghcr\.io/" + re.escape(repository.lower()) + r"@sha256:[0-9a-f]{64}", image)
            or service.get("id") != service_id or service.get("ownerId") != owner_id
            or service.get("type") != "web_service" or service.get("suspended") != "not_suspended"
            or service.get("autoDeployTrigger") != "off"
            or (service.get("repo") or "").lower() != "https://github.com/" + repository.lower()
            or not service.get("branch") or service.get("imagePath")
            or service.get("serviceDetails", {}).get("runtime") != "docker"
            or service.get("serviceDetails", {}).get("plan") != "free"):
        raise ValueError("Unexpected Render source configuration")
    if credential_id and not re.fullmatch(r"[a-z]+-[a-z0-9]+", credential_id):
        raise ValueError("Invalid registry credential reference")
    image_config = {"ownerId": owner_id, "imageUrl": image}
    if credential_id:
        image_config["registryCredentialId"] = credential_id
    return {"image": image_config, "serviceDetails": {"runtime": "image"}, "autoDeployTrigger": "off"}


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def request(token, path, method="GET", payload=None):
    if not token:
        raise ValueError("Render credential missing")
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request("https://api.render.com/v1/" + path, data=data, method=method,
                                 headers={"Authorization": "Bearer " + token, "Accept": "application/json",
                                          "Content-Type": "application/json"})
    with urllib.request.build_opener(NoRedirect()).open(req, timeout=30) as response:
        raw = response.read(1024 * 1024 + 1)
        if response.status not in (200, 201, 202) or len(raw) > 1024 * 1024:
            raise ValueError("Invalid Render response")
        return json.loads(raw)


def verify_live_deploy(entries, deploy_id, commit):
    if not re.fullmatch(r"dep-[a-z0-9]+", deploy_id) or not re.fullmatch(r"[0-9a-f]{40}", commit):
        raise ValueError("Previous deployment binding required")
    live = [entry.get("deploy", entry) for entry in entries
            if entry.get("deploy", entry).get("status") == "live"]
    if (len(live) != 1 or live[0].get("id") != deploy_id
            or (live[0].get("commit") or {}).get("id") != commit):
        raise ValueError("Live deployment changed")


def main():
    # The caller first verifies the published candidate and its image digest.
    # Recheck the protected signed release and migration evidence here as well.
    from verify_wp14_candidate import verify_release_authorization
    env = os.environ
    if env.get("MAKERVERSE_RENDER_TRANSITION_AUTHORIZED") != "true":
        raise SystemExit("Render transition is not authorized.")
    try:
        commit, digest = env["CANDIDATE_COMMIT"], env["CANDIDATE_DIGEST"]
        verify_release_authorization(env["EVIDENCE_REFERENCE"], commit, digest)
        service_id = env["RENDER_SERVICE_ID"]
        if not re.fullmatch(r"srv-[a-z0-9]+", service_id) or service_id != env["MAKERVERSE_RELEASE_SERVICE_ID"]:
            raise ValueError("Service binding mismatch")
        image, repository = env["CANDIDATE_IMAGE"], env["REPOSITORY"]
        if image != "ghcr.io/" + repository.lower() + "@" + digest:
            raise ValueError("Candidate binding mismatch")
        # The hook must be valid before changing the backing source.
        import importlib.util
        from pathlib import Path
        spec = importlib.util.spec_from_file_location("render_deploy", Path(__file__).with_name("render-deploy.py"))
        deploy = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(deploy)
        deploy.validate_hook(env["RENDER_DEPLOY_HOOK"], service_id)
        token = env["RENDER_API_KEY"]
        path = "services/" + service_id
        service = request(token, path)
        payload = plan(service, service_id, env["MAKERVERSE_RENDER_OWNER_ID"], repository, image,
                       env.get("MAKERVERSE_RENDER_REGISTRY_CREDENTIAL_ID", ""))
        verify_live_deploy(request(token, path + "/deploys?limit=20"),
                           env["MAKERVERSE_RENDER_PREVIOUS_DEPLOY_ID"],
                           env["MAKERVERSE_RENDER_PREVIOUS_COMMIT"])
        # Render documents PATCH as configuration-only. No deploy is requested here.
        request(token, path, "PATCH", payload)
        updated = request(token, path)
        deploy.validate_service(updated, service_id, image)
        if updated.get("imagePath") != image or updated.get("ownerId") != service.get("ownerId"):
            raise ValueError("Updated image binding could not be verified")
    except (KeyError, ValueError, TypeError, OSError, AttributeError):
        raise SystemExit("Render transition failed. Inspect service configuration before retrying.") from None
    print("Render backing configuration verified. No deployment requested by transition.")


if __name__ == "__main__":
    main()
