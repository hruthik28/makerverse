"""Exercise guarded clock SQL in a new local PostgreSQL cluster only.

Requires a PostgreSQL bin directory as the sole argument. Never accepts a DSN.
"""
import os
from pathlib import Path
import socket
import subprocess
import sys
import tempfile
import time
from session_affinity import probe

ROOT = Path(__file__).resolve().parents[2]
LINEAGE = "11111111-1111-4111-8111-111111111111"
EPOCH = "22222222-2222-4222-8222-222222222222"
TRANSITION = "33333333-3333-4333-8333-333333333333"


def run(bin_dir):
    suffix = ".exe" if os.name == "nt" else ""
    env = {k: v for k, v in os.environ.items() if not k.upper().startswith("PG")}
    env["PGCONNECT_TIMEOUT"] = "5"

    def command(name, args, success=True):
        # A Windows postmaster can inherit pipe handles from pg_ctl. Avoid
        # waiting for pipe EOF while the intentionally long-lived server runs.
        output = dict(stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL) if name == "pg_ctl" else dict(capture_output=True)
        result = subprocess.run([str(bin_dir / (name + suffix)), *map(str, args)],
                                env=env, text=True, timeout=60, **output)
        if (result.returncode == 0) != success:
            raise RuntimeError(f"Unexpected {name} exit {result.returncode}: {result.stderr}")

    with tempfile.TemporaryDirectory(prefix="makerverse-clock-") as temporary:
        data = Path(temporary) / "data"
        command("initdb", ["-D", data, "-U", "postgres", "--auth=trust", "--no-locale"])
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            port = sock.getsockname()[1]
        started = False
        try:
            command("pg_ctl", ["-D", data, "-l", Path(temporary) / "server.log",
                               "-o", f"-h 127.0.0.1 -p {port}", "-w", "start"])
            started = True
            base = ["-X", "-qAt", "-h", "127.0.0.1", "-p", port, "-U", "postgres",
                    "-v", "ON_ERROR_STOP=1"]
            command("psql", [*base, "-d", "postgres", "-c", "CREATE DATABASE makerverse"])
            # The probe inherits the process environment. Remove libpq overrides
            # before opening its explicitly local connections.
            for key in list(os.environ):
                if key.upper().startswith("PG"):
                    del os.environ[key]
            probe_command = [str(bin_dir / ("psql" + suffix)), *map(str, base), "-d", "makerverse"]
            affinity = probe(probe_command, "makerverse")
            if not affinity["cleanupVerified"] or not affinity["contentionObserved"]:
                raise RuntimeError("Disposable affinity check failed")
            try:
                probe(probe_command, "wrong_database")
            except RuntimeError:
                pass
            else:
                raise RuntimeError("Wrong database accepted by affinity probe")

            def sql(args, success=True):
                command("psql", [*base, "-d", "makerverse", *args], success)

            sql(["-c", "CREATE ROLE makerverse_app; CREATE TABLE public.flyway_schema_history"
                 "(version text, success boolean); INSERT INTO public.flyway_schema_history VALUES ('21',true);"])
            sql(["-f", ROOT / "backend/src/main/resources/db/migration/V7__durable_database_clock_watermark.sql"])
            sql(["-v", "expected_database=makerverse", "-f", ROOT / "ops/acceptance/clock-preflight-readonly.sql"])
            sql(["-v", "expected_database=wrong", "-f", ROOT / "ops/acceptance/preflight-readonly.sql"], False)
            script = ROOT / "ops/acceptance/provision-clock-guarded.sql"

            def provision(lineage=LINEAGE, epoch=EPOCH, transition=TRANSITION, evidence="disposable-test-only",
                          success=True, role=None):
                sql([*(["-c", f"SET ROLE {role}"] if role else []),
                     "-v", "expected_database=makerverse", "-v", f"lineage={lineage}",
                     "-v", f"epoch={epoch}", "-v", f"transition={transition}",
                     "-v", f"evidence={evidence}", "-f", script], success)

            provision(lineage="00000000-0000-0000-0000-000000000000", success=False)
            provision(epoch=LINEAGE, success=False)
            provision(evidence="short", success=False)
            provision(role="makerverse_app", success=False)
            # A separate session holds the same advisory fence used by SQL.
            client = str(bin_dir / ("psql" + suffix))
            hold = subprocess.Popen([client, *map(str, base), "-d", "makerverse", "-c",
                                     "SELECT pg_advisory_lock(1297502802,1129074499); SELECT pg_sleep(5)"],
                                    env=env, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            try:
                for _ in range(40):
                    check = subprocess.run([client, *map(str, base), "-d", "makerverse", "-c",
                                            "SELECT count(*) FROM pg_locks WHERE locktype='advisory' "
                                            "AND classid=1297502802 AND objid=1129074499 AND granted"],
                                           env=env, capture_output=True, text=True, timeout=10)
                    if check.returncode == 0 and check.stdout.strip() == "1":
                        break
                    time.sleep(0.1)
                else:
                    raise RuntimeError("Disposable concurrent fence was not observed")
                provision(success=False)
            finally:
                hold.wait(timeout=15)
            # Failed attempts must leave the row pristine.
            sql(["-v", "expected_database=makerverse", "-f", ROOT / "ops/acceptance/clock-preflight-readonly.sql"])
            provision()
            provision(success=False)
            sql(["-c", f"SELECT advance_database_clock_watermark('{LINEAGE}','{EPOCH}');"])
            sql(["-c", f"SELECT advance_database_clock_watermark('{LINEAGE}','{TRANSITION}');"], False)
            sql(["-c", f"SELECT advance_database_clock_watermark('{TRANSITION}','{EPOCH}');"], False)
            print("PASS: disposable native affinity, clock preflight, invalid identities, evidence, single-use and fencing")
        finally:
            if started or (data / "postmaster.pid").exists():
                command("pg_ctl", ["-D", data, "-m", "fast", "-w", "stop"])


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: test_preflight_native.py <local-postgresql-bin-directory>")
    run(Path(sys.argv[1]).resolve())
