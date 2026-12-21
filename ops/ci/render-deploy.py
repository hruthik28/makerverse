"""Request a Render image deploy without disclosing the secret hook URL."""
import os
import re
import urllib.error
import urllib.parse
import urllib.request


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def main():
    hook = os.environ.get("RENDER_DEPLOY_HOOK", "")
    image = os.environ.get("CANDIDATE_IMAGE", "")
    parsed = urllib.parse.urlsplit(hook)
    if (parsed.scheme != "https" or parsed.netloc != "api.render.com"
            or not parsed.path.startswith("/deploy/") or parsed.fragment
            or not re.fullmatch(r"ghcr\.io/[a-z0-9._/-]+@sha256:[0-9a-f]{64}", image)):
        raise SystemExit("Invalid deployment configuration.")
    query = urllib.parse.parse_qsl(parsed.query, keep_blank_values=True)
    if any(key == "imgURL" for key, _ in query):
        raise SystemExit("Deploy hook must not contain an image override.")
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
