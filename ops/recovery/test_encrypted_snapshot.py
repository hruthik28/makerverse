import base64
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import time
import unittest
from unittest.mock import patch

import encrypted_snapshot as snapshot


class SnapshotTests(unittest.TestCase):
    def test_connection_requires_exact_project_and_verified_tls(self):
        with tempfile.NamedTemporaryFile() as ca:
            env = dict(PGHOST=f"db.{snapshot.PROJECT}.supabase.co", PGUSER="reader",
                       PGDATABASE="postgres", PGSSLMODE="verify-full",
                       PGSSLROOTCERT=ca.name, PGPASSWORD="synthetic")
            snapshot.validate_connection(env)
            for change in (dict(PGHOST="db.other.supabase.co"), dict(PGSSLMODE="require"),
                           dict(PGDATABASE="other"), dict(PGSSLROOTCERT="missing"),
                           dict(PGPASSWORD=""), dict(PGPORT="5432,5433"),
                           dict(PGHOST="evil.example,region.pooler.supabase.com",
                                PGUSER="reader." + snapshot.PROJECT)):
                with self.subTest(change=list(change)), self.assertRaises(ValueError):
                    snapshot.validate_connection(dict(env, **change))
            snapshot.validate_connection(dict(env, PGHOST="region.pooler.supabase.com",
                                              PGUSER="reader." + snapshot.PROJECT))
            with self.assertRaises(ValueError):
                snapshot.validate_connection(dict(env, PGHOST="region.pooler.supabase.com"))

    def test_key_pin_and_private_output(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            key = root / "public.asc"
            key.write_bytes(b"-----BEGIN PGP PUBLIC KEY BLOCK-----\nsynthetic")
            digest = hashlib.sha256(key.read_bytes()).hexdigest()
            self.assertEqual(snapshot.public_key(key, digest), key.read_bytes())
            with self.assertRaises(ValueError):
                snapshot.public_key(key, "0" * 64)

    @unittest.skipUnless(os.name == "posix", "private directory mode requires POSIX")
    def test_private_output(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            digest = "a" * 64
            digest_out = snapshot.save(root, b"encrypted" * 20, digest)
            files = list(root.glob("*.pgp"))
            self.assertEqual(len(files), 1)
            self.assertEqual(hashlib.sha256(files[0].read_bytes()).hexdigest(), digest_out)
            manifest = json.loads(files[0].with_suffix(".json").read_text())
            self.assertEqual(manifest["scope"], "application-logical-export")
            self.assertEqual(manifest["ciphertextSha256"], digest_out)
        with self.assertRaises(ValueError):
            snapshot.save(Path(__file__).resolve().parent, b"encrypted", "0" * 64)

    def test_non_posix_runner_is_rejected(self):
        directory = Path(__file__).resolve().parent
        with patch.object(snapshot.os, "name", "nt"):
            with self.assertRaisesRegex(ValueError, "POSIX"):
                snapshot.private_directory(directory)

    @unittest.skipUnless(os.name == "posix", "POSIX permissions required")
    def test_shared_output_directory_is_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            directory.chmod(0o755)
            with self.assertRaisesRegex(ValueError, "private"):
                snapshot.private_directory(directory)

    def test_failed_psql_does_not_disclose_errors(self):
        with tempfile.NamedTemporaryFile() as ca:
            env = dict(PGHOST=f"db.{snapshot.PROJECT}.supabase.co", PGUSER="reader",
                       PGDATABASE="postgres", PGSSLMODE="verify-full",
                       PGSSLROOTCERT=ca.name, PGPASSWORD="synthetic", PGSERVICE="untrusted")
            with patch.object(snapshot.subprocess, "run",
                              return_value=subprocess.CompletedProcess([], 1, b"", b"sensitive")) as run:
                with self.assertRaisesRegex(ValueError, "^Database export failed$"):
                    snapshot.export(b"public", env)
                self.assertNotIn("PGSERVICE", run.call_args.kwargs["env"])
                self.assertNotIn("synthetic", str(run.call_args.args))


@unittest.skipUnless(os.environ.get("MAKERVERSE_TEST_DOCKER") == "1", "opt-in local Docker test")
class PostgreSqlSnapshotTest(unittest.TestCase):
    def test_real_encrypt_and_decrypt_in_disposable_postgres(self):
        def docker(*args, data=None):
            result = subprocess.run(["docker", *args], input=data, capture_output=True, timeout=120)
            if result.returncode:
                # Synthetic fixture only. Never use this helper with a real database.
                if args[0] == "exec" and "psql" in args:
                    self.fail("Synthetic SQL failed: " + result.stderr.decode(errors="replace"))
                result.check_returncode()
            return result.stdout

        container = docker("run", "-d", "--rm", "--network", "none",
                           "--label", "makerverse.test=encrypted-snapshot",
                           "-e", "POSTGRES_HOST_AUTH_METHOD=trust", "postgres:17").decode().strip()
        try:
            def sql(query):
                return docker("exec", "-i", container, "psql", "-X", "-q", "-A", "-t",
                              "-U", "postgres", "-v", "ON_ERROR_STOP=1", data=query.encode())
            for _ in range(60):
                try:
                    docker("exec", container, "pg_isready", "-U", "postgres")
                    break
                except subprocess.CalledProcessError:
                    time.sleep(1)
            else:
                self.fail("Disposable PostgreSQL did not start")
            docker("exec", container, "sh", "-c",
                   "mkdir -m 700 /tmp/snapshot-gpg; "
                   "gpg --homedir /tmp/snapshot-gpg --batch --passphrase '' "
                   "--quick-generate-key 'Synthetic snapshot test' rsa2048 default 0 >/dev/null 2>&1; "
                   "fingerprint=$(gpg --homedir /tmp/snapshot-gpg --with-colons --list-keys "
                   "2>/dev/null | awk -F: '/^fpr:/ {print $10; exit}'); "
                   "gpg --homedir /tmp/snapshot-gpg --batch --passphrase '' "
                   "--quick-add-key \"$fingerprint\" rsa2048 encr 0")
            key = docker("exec", container, "gpg", "--homedir", "/tmp/snapshot-gpg",
                         "--armor", "--export")
            setup = "create extension pgcrypto; create sequence public.cursor_nonce_counter_seq;\n"
            setup += "\n".join(f'create table public."{t}" (id integer); '
                                f'insert into public."{t}" values (1);' for t in snapshot.TABLES)
            sql(setup)
            ciphertext = base64.b64decode(sql(snapshot.snapshot_sql(key)).strip(), validate=True)
            clear = docker("exec", "-i", container, "gpg", "--homedir", "/tmp/snapshot-gpg",
                           "--batch", "--decrypt", data=ciphertext)
            payload = json.loads(clear)
            self.assertEqual(payload["project"], snapshot.PROJECT)
            self.assertEqual(set(payload["tables"]), set(snapshot.TABLES))
            self.assertTrue(all(rows == [{"id": 1}] for rows in payload["tables"].values()))
            self.assertIn("cursor_nonce_counter_seq", payload["sequences"])
            sql("create role snapshot_reader; grant usage on schema public to snapshot_reader; "
                "grant select on all tables in schema public to snapshot_reader; "
                "grant select on all sequences in schema public to snapshot_reader; "
                'alter table public."app_user" enable row level security; '
                'create policy restricted on public."app_user" using (false);')
            # A restricted reader must fail instead of producing a partial backup.
            restricted = subprocess.run(
                ["docker", "exec", "-i", container, "psql", "-X", "-q", "-A", "-t",
                 "-U", "postgres", "-v", "ON_ERROR_STOP=1"],
                input=("set role snapshot_reader;\n" + snapshot.snapshot_sql(key)).encode(),
                capture_output=True, timeout=120)
            self.assertNotEqual(restricted.returncode, 0)
            self.assertIn(b"row-level security", restricted.stderr)
            self.assertEqual(restricted.stdout.strip(), b"")
            sql("create table public.unexpected_application_table (id integer);")
            self.assertEqual(sql(snapshot.snapshot_sql(key)).strip(), b"")
        finally:
            docker("rm", "-f", container)


if __name__ == "__main__":
    unittest.main()
