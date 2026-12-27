import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch
import zlib

import forward_recovery_database as database

spec = importlib.util.spec_from_file_location(
    "rehearsal", Path(__file__).with_name("rehearse-forward-recovery.py"))
rehearsal = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rehearsal)


class RecoveryPolicyTest(unittest.TestCase):
    def test_migration_checksum_uses_flyway_line_normalization(self):
        expected = zlib.crc32(b"SELECT 1;SELECT 2;")
        if expected >= 2**31:
            expected -= 2**32
        self.assertEqual(database.migration_checksum(b"SELECT 1;\r\nSELECT 2;\n"), expected)

    def test_snapshot_history_must_be_exact_reviewed_prefix(self):
        root = Path(__file__).resolve().parents[2]
        files = sorted((root / "backend/src/main/resources/db/migration").glob("V*__*.sql"),
                       key=lambda p: int(p.name.split("__")[0][1:]))
        rows = [[str(i), file.name, database.migration_checksum(file.read_bytes()), True]
                for i, file in enumerate(files, 1)]
        self.assertEqual(database.verified_migration_prefix(files, rows[:-1]), len(files) - 1)
        self.assertEqual(database.verified_migration_prefix(files, rows), len(files))
        invalid = [[], rows[1:], list(reversed(rows)), rows + [rows[-1]],
                   [[*rows[0][:2], 0, True], *rows[1:]],
                   [[*rows[0][:3], False], *rows[1:]]]
        for history in invalid:
            with self.subTest(length=len(history)), self.assertRaises(ValueError):
                database.verified_migration_prefix(files, history)

    def test_rejects_non_disposable_database_before_docker(self):
        with self.assertRaises(ValueError):
            database.provision(run=None, dx=None, sql=None, db="production", root=Path("."),
                               output=Path("."), snapshot_dir=None, snapshot_sha256=None, project=None,
                               docker_env={})

    def test_rejects_unbound_snapshot_before_docker(self):
        with self.assertRaises(ValueError):
            database.provision(run=None, dx=None, sql=None, db="mv-forward-0123456789ab-db",
                               root=Path("."), output=Path("."), snapshot_dir=Path("private"),
                               snapshot_sha256="bad", project="a" * 20, docker_env={})

    def test_rejects_trust_authentication(self):
        with self.assertRaises(ValueError):
            database.verify_tcp_password_required(None, lambda *_: b"f", "disposable")
        with self.assertRaises(ValueError):
            database.verify_tcp_password_required(lambda *_: b"", lambda *_: b"t", "disposable")

    def test_rejects_privileged_role_login_with_application_password(self):
        with self.assertRaises(ValueError):
            database.verify_role_separation(lambda *_, **__: b"", "disposable", {}, "synthetic")

    def test_admin_password_is_not_in_docker_arguments(self):
        class Captured(Exception):
            pass
        calls = []
        def capture(args, **kwargs):
            calls.append((args, kwargs))
            raise Captured()
        with self.assertRaises(Captured):
            database.provision(run=capture, dx=None, sql=None, db="mv-forward-0123456789ab-db",
                               root=Path("."), output=Path("."), snapshot_dir=None,
                               snapshot_sha256=None, project=None, docker_env={"PATH": "bin"})
        args, kwargs = calls[0]
        self.assertIn(database.POSTGRES_IMAGE, args)
        self.assertIn("POSTGRES_PASSWORD", args)
        self.assertNotIn(kwargs["env"]["POSTGRES_PASSWORD"], args)
        self.assertEqual(kwargs["env"]["PATH"], "bin")

    def test_rejects_docker_overrides_before_connecting(self):
        with patch.dict(rehearsal.os.environ, {"DOCKER_HOST": "tcp://remote"}, clear=True), \
                patch.object(rehearsal, "run") as run:
            with self.assertRaises(ValueError):
                rehearsal.verify_local_docker()
            run.assert_not_called()

    def test_rejects_remote_context(self):
        with patch.dict(rehearsal.os.environ, {}, clear=True), patch.object(
                rehearsal, "run", side_effect=[b"default", b'"tcp://remote:2375"']):
            with self.assertRaises(ValueError):
                rehearsal.verify_local_docker()

    def test_docker_environment_excludes_provider_credentials(self):
        with patch.dict(rehearsal.os.environ, {"PATH": "bin", "RENDER_API_KEY": "secret",
                                              "MAKERVERSE_DATABASE_PASSWORD": "secret"}, clear=True):
            self.assertEqual(rehearsal.client_environment(), {"PATH": "bin"})

    def test_cleanup_requires_ownership_label(self):
        with patch.object(rehearsal, "run", return_value=b"another-run") as run:
            rehearsal.stop("other-container")
            self.assertEqual(run.call_count, 1)
        with patch.object(rehearsal, "run", side_effect=[rehearsal.RUN.encode(), b"", b""]) as run:
            rehearsal.stop(rehearsal.APP)
            self.assertEqual(run.call_count, 3)
            self.assertEqual(run.call_args_list[1].args[0], ["docker", "rm", "-f", "-v", rehearsal.APP])


if __name__ == "__main__":
    unittest.main()
