"""Opt-in, network-isolated synthetic TLS PostgreSQL recovery rehearsal."""
import json
import hashlib
import os
from pathlib import Path
import secrets
import subprocess
import tempfile
import time
import unittest
import uuid

import protected_backup as backup


def docker(*args, input=None, stdout=subprocess.PIPE):
    return subprocess.run(["docker", *args], input=input, stdout=stdout,
                          stderr=subprocess.DEVNULL, check=True).stdout


def restrict(directory):
    if os.name != "nt":
        directory.chmod(0o700)
        return
    script = r"""
$ErrorActionPreference='Stop'
$sid=[Security.Principal.WindowsIdentity]::GetCurrent().User.Value
& icacls $env:MV_TEST_DIR /inheritance:r /grant:r "*${sid}:(OI)(CI)F" | Out-Null
if ($LASTEXITCODE -ne 0) { exit 1 }
"""
    subprocess.run(["pwsh", "-NoProfile", "-NonInteractive", "-Command", script],
                   env=dict(os.environ, MV_TEST_DIR=str(directory)), check=True,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


@unittest.skipUnless(os.environ.get("MAKERVERSE_RUN_BACKUP_INTEGRATION") == "1",
                     "Synthetic Docker recovery test is opt-in")
class ProtectedBackupIntegration(unittest.TestCase):
    def test_tls_dump_decrypt_restore(self):
        suffix = uuid.uuid4().hex
        network, source, restore, key = ["mv-" + kind + "-" + suffix
                                        for kind in ("net", "source", "restore", "key")]
        server = r"""
openssl req -x509 -newkey rsa:2048 -nodes -keyout /tmp/server.key -out /tmp/server.crt \
  -days 1 -subj /CN=source -addext subjectAltName=DNS:source >/dev/null 2>&1
chown postgres:postgres /tmp/server.key /tmp/server.crt
chmod 600 /tmp/server.key
exec docker-entrypoint.sh postgres -c ssl=on -c ssl_cert_file=/tmp/server.crt -c ssl_key_file=/tmp/server.key
"""
        created = []
        network_created = False
        try:
            docker("network", "create", "--internal", network)
            network_created = True
            common = ["--detach", "--log-driver=none", "--tmpfs", "/var/lib/postgresql/data",
                      "--tmpfs", "/tmp", "-e", "POSTGRES_HOST_AUTH_METHOD=trust",
                      "-e", "POSTGRES_USER=backup_test", "-e", "POSTGRES_DB=makerverse_test"]
            docker("run", *common, "--network", network, "--network-alias", "source",
                   "--name", source, "--entrypoint", "bash", backup.IMAGE, "-ceu", server)
            created.append(source)
            docker("run", *common, "--network", "none", "--name", restore, backup.IMAGE)
            created.append(restore)
            docker("run", "--detach", "--network", "none", "--log-driver=none",
                   "--tmpfs", "/run/keys:rw,mode=0700", "--tmpfs", "/var/lib/postgresql/data",
                   "--name", key, "--entrypoint", "sleep", backup.IMAGE, "3600")
            created.append(key)
            for container in (source, restore):
                for _ in range(90):
                    try:
                        docker("exec", container, "pg_isready", "-h", "127.0.0.1",
                               "-U", "backup_test", "-d", "makerverse_test")
                        break
                    except subprocess.CalledProcessError:
                        time.sleep(1)
                else:
                    self.fail("Disposable PostgreSQL did not start")
            docker("exec", key, "gpg", "--homedir", "/run/keys", "--batch",
                   "--pinentry-mode", "loopback", "--passphrase", "", "--quick-generate-key",
                   "synthetic-recovery", "rsa3072", "encr", "1d")
            listing = docker("exec", key, "gpg", "--homedir", "/run/keys", "--batch",
                             "--with-colons", "--list-keys").decode()
            fingerprint = next(line.split(":")[9] for line in listing.splitlines() if line.startswith("fpr:"))
            public = docker("exec", key, "gpg", "--homedir", "/run/keys", "--batch", "--armor", "--export")
            ca = docker("exec", source, "cat", "/tmp/server.crt")
            sql = (b"CREATE TABLE flyway_schema_history(installed_rank int, version text, success boolean);"
                   b"INSERT INTO flyway_schema_history VALUES (1,'19',true);"
                   b"CREATE TABLE sample(id int PRIMARY KEY, value text NOT NULL);"
                   b"INSERT INTO sample VALUES (1,'synthetic'),(2,'fixture');")
            docker("exec", "-i", source, "psql", "-X", "-v", "ON_ERROR_STOP=1",
                   "-U", "backup_test", "-d", "makerverse_test", input=sql)
            with tempfile.TemporaryDirectory(prefix="mv-backup-test-") as tmp:
                directory = Path(tmp)
                restrict(directory)
                ca_path, public_path = directory / "ca.pem", directory / "recipient.asc"
                ca_path.write_bytes(ca)
                public_path.write_bytes(public)
                output = directory / "output"
                output.mkdir()
                restrict(output)
                config = dict(sourceId="synthetic", host="source", port=5432,
                              database="makerverse_test", connectionUser="backup_test",
                              role="backup_test", recipientFingerprint=fingerprint,
                              caSha256=hashlib.sha256(ca).hexdigest(), network=network)
                env = dict(PGHOST="source", PGPORT="5432", PGDATABASE="makerverse_test",
                           PGUSER="backup_test", PGPASSWORD=secrets.token_urlsafe(24))
                with self.assertRaises(ValueError):
                    backup.create(dict(config, role="wrong"), env, ca_path, public_path, output, "synthetic")
                with self.assertRaises(ValueError):
                    backup.create(dict(config, caSha256="0" * 64), env, ca_path, public_path, output, "synthetic")
                with self.assertRaises(ValueError):
                    backup.create(dict(config, recipientFingerprint="0" * 40), env, ca_path, public_path,
                                  output, "synthetic")
                self.assertEqual(list(output.iterdir()), [])
                receipt = json.loads(backup.create(config, env, ca_path, public_path, output,
                                                  "synthetic").read_text())
                archive = output / receipt["archive"]
                with archive.open("rb") as stream:
                    self.assertEqual(hashlib.file_digest(stream, "sha256").hexdigest(), receipt["archiveSha256"])
                self.assertFalse(receipt["restoreVerified"])
                with archive.open("rb") as encrypted:
                    decrypt = subprocess.Popen(["docker", "exec", "-i", key, "gpg", "--homedir",
                        "/run/keys", "--batch", "--decrypt"], stdin=encrypted, stdout=subprocess.PIPE,
                        stderr=subprocess.DEVNULL)
                    try:
                        result = subprocess.run(["docker", "exec", "-i", restore, "pg_restore",
                            "--exit-on-error", "--no-owner", "--no-acl", "-U", "backup_test",
                            "-d", "makerverse_test"], stdin=decrypt.stdout, stdout=subprocess.DEVNULL,
                            stderr=subprocess.DEVNULL, check=False)
                    finally:
                        decrypt.stdout.close()
                    self.assertEqual(decrypt.wait(), 0)
                    self.assertEqual(result.returncode, 0)
                query = "SELECT count(*), md5(string_agg(id::text || value, ',' ORDER BY id)) FROM sample"
                observations = [docker("exec", c, "psql", "-X", "-qAt", "-U", "backup_test",
                                       "-d", "makerverse_test", "-c", query) for c in (source, restore)]
                self.assertEqual(observations[0], observations[1])
        finally:
            for container in reversed(created):
                subprocess.run(["docker", "rm", "-f", "-v", container],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            if network_created:
                subprocess.run(["docker", "network", "rm", network],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


if __name__ == "__main__":
    unittest.main()
