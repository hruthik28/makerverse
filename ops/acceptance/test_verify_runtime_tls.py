import json
from pathlib import Path
import tempfile
import unittest

from verify_runtime_tls import connection_info, conn_quote, statements, summarize


class RuntimeTlsTests(unittest.TestCase):
    def rows(self, **changes):
        row = dict(roleMatches=True, primary=True, backendPid=17, postgresTls=True)
        row.update(changes)
        return "\n".join(json.dumps(row) for _ in range(3))

    def test_full_verification_cannot_be_downgraded(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory) / "root certificate.crt"
            root.write_text("test fixture")
            info = connection_info("approved", "pool.example", "postgres", root)
            self.assertIn("sslmode=verify-full", info)
            self.assertIn("sslrootcert=", info)
            for service, host, db, cert in [
                ("x sslmode=disable", "pool.example", "postgres", root),
                ("approved", "host sslmode=disable", "postgres", root),
                ("approved", "pool.example", "postgres", root.parent / "missing"),
            ]:
                with self.assertRaises(ValueError):
                    connection_info(service, host, db, cert)
        self.assertEqual(conn_quote("a'b"), "'a\\'b'")

    def test_readonly_and_role_validation(self):
        self.assertEqual(statements("runtime").count("BEGIN READ ONLY"), 3)
        with self.assertRaises(ValueError):
            statements("runtime' OR true")

    def test_requires_role_primary_and_postgres_tls(self):
        self.assertEqual(summarize(self.rows())["status"], "PASS")
        for change in (dict(roleMatches=False), dict(primary=False), dict(postgresTls=False),
                       dict(postgresTls=None), dict(backendPid=None), dict(backendPid=0), dict(backendPid=-1)):
            self.assertEqual(summarize(self.rows(**change))["status"], "BLOCKED")

    def test_rejects_incomplete_and_unstable_samples(self):
        rows = self.rows().splitlines()
        with self.assertRaises(ValueError):
            summarize("\n".join(rows[:2]))
        rows[2] = rows[2].replace("17", "18")
        self.assertEqual(summarize("\n".join(rows))["status"], "BLOCKED")


if __name__ == "__main__":
    unittest.main()
