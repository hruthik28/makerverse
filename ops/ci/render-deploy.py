"""Request a Render image deploy without disclosing the secret hook URL."""
import json
import os
import re
import urllib.error
import urllib.parse
import urllib.request


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def validate_hook(hook, service_id):
    """Require the protected environment's exact service and an unmodified hook."""
    parsed = urllib.parse.urlsplit(hook)
    query = urllib.parse.parse_qsl(parsed.query, keep_blank_values=True, strict_parsing=True)
    if (not re.fullmatch(r"srv-[a-z0-9]+(?:-[a-z0-9]+)*", service_id)
            or parsed.scheme != "https" or parsed.netloc != "api.render.com"
            or parsed.path != "/deploy/" + service_id or parsed.fragment
            or len(query) != 1 or query[0][0] != "key" or not query[0][1]):
        raise ValueError("Invalid deployment hook binding")
    return parsed


def validate_service(service, service_id, image):
    """Render image overrides require an image-backed service with the same repository."""
    repository = image.split("@", 1)[0]
    configured = service.get("imagePath") or ""
    configured = configured.split("@", 1)[0]
    if ":" in configured.rsplit("/", 1)[-1]:
        configured = configured.rsplit(":", 1)[0]
    if (service.get("id") != service_id or service.get("type") != "web_service"
            or service.get("suspended") != "not_suspended"
            or service.get("autoDeployTrigger") != "off" or service.get("repo")
            or not configured or configured != repository):
        raise ValueError("Service is not an eligible image-backed deployment target")


def verify_service(service_id, image):
    token = os.environ.get("RENDER_API_KEY", "")
    if not token:
        raise ValueError("Render API credential required")
    request = urllib.request.Request(
        "https://api.render.com/v1/services/" + service_id,
        headers={"Authorization": "Bearer " + token, "Accept": "application/json"})
    with urllib.request.build_opener(NoRedirect()).open(request, timeout=30) as response:
        data = response.read(1024 * 1024 + 1)
        if response.status != 200 or len(data) > 1024 * 1024:
            raise ValueError("Invalid service response")
    validate_service(json.loads(data), service_id, image)


def main():
    hook = os.environ.get("RENDER_DEPLOY_HOOK", "")
    image = os.environ.get("CANDIDATE_IMAGE", "")
    try:
        parsed = validate_hook(hook, os.environ.get("RENDER_SERVICE_ID", ""))
    except ValueError:
        raise SystemExit("Invalid deployment configuration.") from None
    if not re.fullmatch(r"ghcr\.io/[a-z0-9._/-]+@sha256:[0-9a-f]{64}", image):
        raise SystemExit("Invalid deployment configuration.")
    try:
        verify_service(os.environ["RENDER_SERVICE_ID"], image)
    except (KeyError, OSError, ValueError, TypeError):
        raise SystemExit("Render target verification failed.") from None
    query = urllib.parse.parse_qsl(parsed.query, keep_blank_values=True)
    query.append(("imgURL", image))
    url = urllib.parse.urlunsplit(parsed._replace(query=urllib.parse.urlencode(query)))
    try:
        request = urllib.request.Request(url, method="POST")
        with urllib.request.build_opener(NoRedirect()).open(request, timeout=30) as response:
            if response.status not in (200, 202):
                raise SystemExit("Deployment request was not accepted.")
    except (urllib.error.URLError, TimeoutError, ValueError):
        raise SystemExit("Deployment request failed. Inspect the provider dashboard securely.") from None
    print("Deployment requested. Verify provider rollout and run the approved smoke workflow.")


if __name__ == "__main__":
    main()
