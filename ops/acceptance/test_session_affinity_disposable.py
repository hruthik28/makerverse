"""Exercise the affinity probe only in an owned network-disabled disposable cluster."""
import json
import subprocess
import sys
import uuid
from session_affinity import probe

CONTEXT = "desktop-linux"
IMAGE = "docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7"


def docker(*args, check=True):
    return subprocess.run(["docker", "--context", CONTEXT, *args], capture_output=True,
                          text=True, timeout=60, check=check)


def main():
    endpoint = docker("context", "inspect", CONTEXT, "--format", "{{.Endpoints.docker.Host}}")
    if endpoint.stdout.strip() != "npipe:////./pipe/dockerDesktopLinuxEngine":
        raise RuntimeError("An allowlisted local Docker Desktop endpoint is required")
    run = uuid.uuid4().hex
    container = None
    try:
        result = docker("run", "--pull", "never", "--detach", "--rm", "--network", "none",
                        "--tmpfs", "/var/lib/postgresql/data", "--label",
                        "makerverse.affinity-test=" + run, "--name", "makerverse-affinity-" + run,
                        "-e", "POSTGRES_HOST_AUTH_METHOD=trust", "-e", "POSTGRES_DB=makerverse", IMAGE)
        container = result.stdout.strip()
        if len(container) != 64 or any(c not in "0123456789abcdef" for c in container):
            raise RuntimeError("invalid container identity")
        import time
        for _ in range(60):
            if docker("exec", container, "pg_isready", "-U", "postgres", "-d", "makerverse", check=False).returncode == 0:
                break
            time.sleep(1)
        else:
            raise RuntimeError("database not ready")
        command = ["docker", "--context", CONTEXT, "exec", "-i", container, "psql",
                   "-X", "-qAt", "-v", "ON_ERROR_STOP=1", "-U", "postgres", "-d", "makerverse"]
        result = probe(command, "makerverse")
        if not result["cleanupVerified"] or not result["contentionObserved"]:
            raise RuntimeError("probe did not pass")
        try:
            probe(command, "wrong_database")
        except RuntimeError:
            pass
        else:
            raise RuntimeError("database mismatch accepted")
        print(json.dumps({"scope": "disposable-network-disabled", "probe": result,
                          "wrongDatabaseRejected": True}, sort_keys=True))
    finally:
        if container and len(container) == 64 and all(c in "0123456789abcdef" for c in container):
            label = docker("inspect", "--format", '{{ index .Config.Labels "makerverse.affinity-test" }}',
                           container, check=False)
            if label.returncode != 0 or label.stdout.strip() != run:
                raise RuntimeError("container ownership unverified; inspect manually")
            docker("stop", "--time", "5", container)


if __name__ == "__main__":
    main()
