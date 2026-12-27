"""Local-only rehearsal against a synthetic migrated PostgreSQL database.

This does not establish production backup recovery or historical artifact identity.
"""
import argparse
import base64
import os
from pathlib import Path
import re
import secrets
import subprocess
import time
import uuid

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--previous-image", required=True, help="Local Docker image ID, sha256:<64 hex>")
parser.add_argument("--previous-commit", required=True, help="Full source commit recorded in the image label")
args = parser.parse_args()
if not re.fullmatch(r"sha256:[0-9a-f]{64}", args.previous_image) or not re.fullmatch(
        r"[0-9a-f]{40}", args.previous_commit):
    raise SystemExit("A full local image ID and source commit are required")
root = Path(__file__).resolve().parents[2]
project = "makerverse-e2e-" + uuid.uuid4().hex
docker = ["docker", "--context", "desktop-linux"]
endpoint = subprocess.check_output(
    docker + ["context", "inspect", "desktop-linux", "--format", "{{.Endpoints.docker.Host}}"], text=True
).strip()
if endpoint != "npipe:////./pipe/dockerDesktopLinuxEngine" or any(
        key in os.environ for key in ("DOCKER_HOST", "DOCKER_CONTEXT")):
    raise SystemExit("Local Docker Desktop required")
revision = subprocess.check_output(docker + ["image", "inspect", args.previous_image, "--format",
    '{{index .Config.Labels "org.opencontainers.image.revision"}}'], text=True).strip()
if revision != args.previous_commit:
    raise SystemExit("Previous local image revision does not match")
env = {k: v for k, v in os.environ.items() if not k.upper().startswith(("MAKERVERSE_", "SPRING_", "COMPOSE_"))}
env["COMPOSE_DISABLE_ENV_FILE"] = "1"
for key in ("MAKERVERSE_DB_ADMIN_PASSWORD", "MAKERVERSE_DATABASE_PASSWORD", "MAKERVERSE_MIGRATION_DATABASE_PASSWORD",
            "MAKERVERSE_RATE_LIMIT_HMAC_KEY", "MAKERVERSE_TEST_CSRF_KEY", "MAKERVERSE_TEST_OUTBOX_KEY",
            "MAKERVERSE_TEST_RATE_LIMIT_KEY"):
    env[key] = base64.b64encode(secrets.token_bytes(32)).decode()
env.update(MAKERVERSE_E2E_PROJECT=project, MAKERVERSE_TEST_DISPOSABLE_DATABASES="true")
compose = docker + ["compose", "--project-name", project, "--profile", "tests", "-f", "compose.yaml"]


def run(command, check=True):
    result = subprocess.run(command, cwd=root, env=env, capture_output=True, text=True)
    if check and result.returncode:
        for clue in ("required variable", "invalid interpolation", "no such file", "permission denied",
                     "failed to solve", "service unhealthy", "didn't complete successfully",
                     "dependency failed", "no configuration file", "invalid project name",
                     "no space left", "connection refused", "password authentication failed"):
            if clue in (result.stdout + result.stderr).lower():
                print("Diagnostic category:", clue, flush=True)
        raise RuntimeError("Disposable command failed; exit " + str(result.returncode))
    return result


container = None
try:
    run(compose + ["up", "--wait", "--wait-timeout", "120", "database"])
    for service in ("reconcile-roles", "migrate", "migration-check"):
        run(compose + ["run", "--rm", "--build", "--no-deps", service])
    print("Current migrations and schema verification passed", flush=True)
    env.update(SPRING_PROFILES_ACTIVE="", SPRING_FLYWAY_ENABLED="false", MAKERVERSE_DATABASE_URL="jdbc:postgresql://database:5432/makerverse",
               MAKERVERSE_DATABASE_USER="makerverse_app", MAKERVERSE_CSRF_KEY_ID="rehearsal-csrf",
               MAKERVERSE_CSRF_KEY=env["MAKERVERSE_TEST_CSRF_KEY"], MAKERVERSE_EMAIL_OUTBOX_KEY_ID="rehearsal-outbox",
               MAKERVERSE_EMAIL_OUTBOX_KEY=env["MAKERVERSE_TEST_OUTBOX_KEY"])
    container = run(docker + ["run", "--detach", "--pull=never", "--network", project + "_default",
                             "-e", "SPRING_PROFILES_ACTIVE", "-e", "MAKERVERSE_DATABASE_URL",
                             "-e", "MAKERVERSE_DATABASE_USER", "-e", "MAKERVERSE_DATABASE_PASSWORD",
                             "-e", "SPRING_FLYWAY_ENABLED", "-e", "MAKERVERSE_CSRF_KEY_ID",
                             "-e", "MAKERVERSE_CSRF_KEY", "-e", "MAKERVERSE_EMAIL_OUTBOX_KEY_ID",
                             "-e", "MAKERVERSE_EMAIL_OUTBOX_KEY", "-e", "MAKERVERSE_RATE_LIMIT_HMAC_KEY",
                             args.previous_image]).stdout.strip()
    if len(container) != 64 or not all(c in "0123456789abcdef" for c in container):
        raise RuntimeError("Invalid disposable container identity")
    for _ in range(60):
        result = run(docker + ["exec", container, "curl", "--fail", "--silent",
                               "http://127.0.0.1:8080/api/v1/health/ready"], check=False)
        if result.returncode == 0:
            print("Rebuilt previous source reached readiness against current disposable schema", flush=True)
            break
        state = run(docker + ["inspect", "--format", "{{.State.Status}}", container]).stdout.strip()
        if state == "exited":
            break
        time.sleep(2)
    if result.returncode != 0:
        logs = run(docker + ["logs", container], check=False)
        text = logs.stdout + logs.stderr
        for name in sorted(set(re.findall(r"Error creating bean with name '([A-Za-z0-9_.$-]+)'", text))):
            print("Startup bean:", name, flush=True)
        for name in sorted(set(re.findall(r"Caused by: ([A-Za-z0-9_.$]+(?:Exception|Error))", text))):
            print("Startup exception:", name, flush=True)
        for clue in ("Application run failed", "Flyway", "password authentication failed", "permission denied",
                     "Connection refused", "Caused by:", "must be configured", "required", "Exception"):
            if clue.lower() in text.lower():
                print("Startup diagnostic category:", clue, flush=True)
        raise RuntimeError("Previous source did not reach readiness")
finally:
    if container and len(container) == 64 and all(c in "0123456789abcdef" for c in container):
        run(docker + ["rm", "--force", container], check=False)
    run(compose + ["down", "--volumes", "--remove-orphans"], check=False)
    remaining = run(docker + ["ps", "--all", "--quiet", "--filter",
                              "label=com.docker.compose.project=" + project]).stdout.strip()
    if remaining:
        raise RuntimeError("Disposable project containers remain")
    print("Disposable project cleanup checked", flush=True)
