"""Opt-in, network-isolated PostgreSQL backup and restore rehearsal."""
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time
import unittest
import uuid

from verify_backup_archive import verify_archive

IMAGE = ("docker.io/library/postgres:17.12@sha256:"
         "e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7")
DOCKER = ("docker", "--context", "desktop-linux")


def require_local_endpoint():
    result = subprocess.run([*DOCKER, "context", "inspect", "desktop-linux", "--format",
                             "{{.Endpoints.docker.Host}}"], check=True, capture_output=True, text=True)
    if result.stdout.strip() != "npipe:////./pipe/dockerDesktopLinuxEngine":
        raise RuntimeError("An allowlisted local Docker Desktop endpoint is required")


@unittest.skipUnless(os.environ.get("MAKERVERSE_TEST_OFFLINE_ARCHIVE_DOCKER") == "1",
                     "Disposable Docker rehearsal requires explicit opt-in")
class PostgresArchiveRehearsal(unittest.TestCase):
    def test_isolated_backup_validation_and_restore(self):
        require_local_endpoint()
        run = uuid.uuid4().hex

        def docker(*args, **kwargs):
            return subprocess.run([*DOCKER, *args], check=True, stderr=subprocess.DEVNULL, **kwargs)

        def cleanup(container):
            label = docker("inspect", "--format", '{{ index .Config.Labels "makerverse.archive-test" }}',
                           container, stdout=subprocess.PIPE, text=True).stdout.strip()
            if label != run:
                raise RuntimeError("Container ownership unverified; inspect manually")
            docker("rm", "--force", container, stdout=subprocess.DEVNULL)

        def start():
            name = "makerverse-archive-test-" + uuid.uuid4().hex
            result = docker("run", "--pull", "never", "--detach", "--name", name, "--label",
                   "makerverse.archive-test=" + run, "--network", "none",
                   "--tmpfs", "/var/lib/postgresql/data", "-e", "POSTGRES_HOST_AUTH_METHOD=trust",
                   IMAGE, stdout=subprocess.PIPE, text=True)
            container = result.stdout.strip()
            if not re.fullmatch(r"[0-9a-f]{64}", container):
                raise RuntimeError("Container identity unverified; inspect manually")
            self.addCleanup(cleanup, container)
            for _ in range(60):
                ready = subprocess.run([*DOCKER, "exec", container, "pg_isready", "-U", "postgres"],
                                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                if ready.returncode == 0:
                    return container
                time.sleep(1)
            self.fail("Disposable PostgreSQL did not start")

        source, target = start(), start()
        sql = "CREATE TABLE rehearsal (id integer PRIMARY KEY); INSERT INTO rehearsal VALUES (1),(2);"
        docker("exec", source, "psql", "-U", "postgres", "-v", "ON_ERROR_STOP=1", "-c", sql,
               stdout=subprocess.DEVNULL)
        archive = docker("exec", source, "pg_dump", "-U", "postgres", "-Fc", "postgres",
                         stdout=subprocess.PIPE).stdout
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "synthetic.dump"
            path.write_bytes(archive)
            result = verify_archive(path, hashlib.sha256(archive).hexdigest(),
                                    (*DOCKER, "run", "--rm", "--pull", "never", "--network", "none",
                                     "-i", IMAGE, "pg_restore", "--list"))
            self.assertTrue(result["catalogueReadable"])
            with path.open("rb") as stream:
                docker("exec", "-i", target, "pg_restore", "-U", "postgres", "-d", "postgres",
                       "--exit-on-error", stdin=stream, stdout=subprocess.DEVNULL)
        count = docker("exec", target, "psql", "-U", "postgres", "-Atqc",
                       "SELECT count(*) FROM rehearsal", stdout=subprocess.PIPE).stdout.strip()
        self.assertEqual(count, b"2")
