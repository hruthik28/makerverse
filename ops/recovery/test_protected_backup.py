import hashlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import protected_backup as backup


class ProtectedBackupTests(unittest.TestCase):
    def setUp(self):
        self.config = dict(sourceId="test-project", host="source.example", port=5432,
                           database="testdb", connectionUser="runtime", role="runtime",
                           recipientFingerprint="A" * 40, caSha256="b" * 64, network="bridge")
        self.env = dict(PGHOST="source.example", PGPORT="5432", PGDATABASE="testdb",
                        PGUSER="runtime", PGPASSWORD="synthetic-test-value")

    def test_source_binding_and_password_are_required(self):
        self.assertEqual(backup.settings(self.config, self.env)[-1], "runtime")
        for change in (dict(PGHOST="other.example"), dict(PGUSER="admin"),
                       dict(PGDATABASE="other"), dict(PGPASSWORD=""),
                       dict(PGPASSWORD="bad\ninput")):
            with self.subTest(change=list(change)), self.assertRaises(ValueError):
                backup.settings(self.config, dict(self.env, **change))

    def test_invalid_policy_is_rejected(self):
        for change in (dict(network="host"), dict(port=0), dict(role="bad;sql"),
                       dict(recipientFingerprint="123"), dict(caSha256="invalid"), dict(extra="unexpected")):
            with self.subTest(change=list(change)), self.assertRaises(ValueError):
                backup.settings(dict(self.config, **change), self.env)

    def test_confirmation_precedes_any_container_operation(self):
        with patch.object(backup, "run_container") as run:
            with self.assertRaises(ValueError):
                backup.create(self.config, self.env, "missing", "missing", "missing", "other")
            run.assert_not_called()

    def test_duplicate_config_fields_and_repository_storage_are_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            config = Path(temp) / "config.json"
            config.write_text('{"sourceId":"one","sourceId":"two"}', encoding="utf-8")
            with self.assertRaises(ValueError):
                backup.read_config(config)
        root = Path(backup.__file__).resolve().parents[2]
        with patch.object(backup, "regular_file", side_effect=lambda p: Path(p)), \
             patch.object(backup, "private_directory", return_value=root), \
             patch.object(backup, "run_container") as run:
            with self.assertRaises(ValueError):
                backup.create(self.config, self.env, "ca", "public", root, "test-project")
            run.assert_not_called()

    def test_container_does_not_put_password_in_arguments(self):
        values = backup.settings(self.config, self.env)
        with patch.object(backup.subprocess, "run") as run:
            run.return_value.returncode = 0
            run.return_value.stdout = b"19|170012\n"
            backup.run_container(self.config, values, Path("ca"), Path("public"), "probe", backup.subprocess.PIPE)
            args, kwargs = run.call_args
            self.assertNotIn(self.env["PGPASSWORD"], " ".join(args[0]))
            self.assertIn(self.env["PGPASSWORD"].encode(), kwargs["input"])
            self.assertIn("--log-driver=none", args[0])
            self.assertIn("--read-only", args[0])
            self.assertIn("--pull=never", args[0])

    def test_failed_dump_never_issues_a_receipt(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp)
            with patch.object(backup, "regular_file", side_effect=lambda p: Path(p)), \
                 patch.object(backup, "private_directory", return_value=directory), \
                 patch.object(backup, "run_container", side_effect=[b"19|170012\n", ValueError("failed")]):
                with self.assertRaises(ValueError):
                    backup.create(self.config, self.env, "ca", "public", directory, "test-project")
            self.assertEqual(list(directory.iterdir()), [])

    def test_manifest_hashes_only_encrypted_bytes(self):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp)
            ciphertext = bytes([0xC1]) + b"synthetic-ciphertext" * 4
            def run(config, values, ca, recipient, mode, output):
                if mode == "probe":
                    return b"19|170012\n"
                output.write(ciphertext)
            with patch.object(backup, "regular_file", side_effect=lambda p: Path(p)), \
                 patch.object(backup, "private_directory", return_value=directory), \
                 patch.object(backup, "run_container", side_effect=run):
                manifest = backup.create(self.config, self.env, "ca", "public", directory, "test-project")
            import json
            record = json.loads(manifest.read_text())
            self.assertEqual(record["archiveSha256"], hashlib.sha256(ciphertext).hexdigest())
            self.assertFalse(record["restoreVerified"])
            self.assertNotIn(self.env["PGPASSWORD"], manifest.read_text())


if __name__ == "__main__":
    unittest.main()
