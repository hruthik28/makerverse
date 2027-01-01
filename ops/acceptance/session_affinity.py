"""Verify session affinity with two independent psql sessions. No table writes.

Target use requires an independently approved service, hostname and window.
Transient session advisory locks are used and explicitly released.
"""
import argparse
import json
import queue
import re
import secrets
import subprocess
import threading
import time


class Session:
    def __init__(self, command, timeout=15):
        self.timeout = timeout
        self.lines = queue.Queue()
        self.process = subprocess.Popen(command, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                        stderr=subprocess.DEVNULL, text=True, bufsize=1)
        threading.Thread(target=self._read, daemon=True).start()

    def _read(self):
        for line in self.process.stdout:
            self.lines.put(line.rstrip("\r\n"))
        self.lines.put(None)

    def query(self, sql):
        marker = "mv_probe_" + secrets.token_hex(12)
        if self.process.poll() is not None:
            raise RuntimeError("psql session ended")
        self.process.stdin.write(sql + "\n\\echo " + marker + "\n")
        self.process.stdin.flush()
        deadline = time.monotonic() + self.timeout
        output = []
        while True:
            try:
                line = self.lines.get(timeout=max(0.01, deadline - time.monotonic()))
            except queue.Empty as exc:
                raise RuntimeError("psql session timed out") from exc
            if line is None:
                raise RuntimeError("psql session ended")
            if line == marker:
                return output
            if line:
                output.append(line)
            if time.monotonic() > deadline:
                raise RuntimeError("psql session timed out")

    def scalar(self, sql):
        result = self.query(sql)
        if len(result) != 1:
            raise RuntimeError("unexpected query result")
        return result[0]

    def close(self):
        if self.process.poll() is None:
            try:
                self.process.stdin.write("\\q\n")
                self.process.stdin.flush()
                self.process.wait(timeout=3)
            except (OSError, subprocess.TimeoutExpired):
                self.process.kill()
                self.process.wait(timeout=3)
        self.process.stdin.close()
        self.process.stdout.close()


def inspect(session, database):
    row = json.loads(session.scalar(
        "SELECT json_build_object('database', current_database(), 'primary', NOT pg_is_in_recovery(), "
        "'pid', pg_backend_pid())::text;"))
    if row["database"] != database or row["primary"] is not True or type(row["pid"]) is not int:
        raise RuntimeError("unexpected database or non-primary")
    return row["pid"]


def probe(command, database):
    # The random key is unrelated to the application clock fence.
    a, b = secrets.randbelow(2**30) + 1, secrets.randbelow(2**30) + 1
    sessions = []
    acquired = False
    try:
        for _ in range(2):
            sessions.append(Session(command))
        holder, challenger = sessions
        holder_pid = inspect(holder, database)
        challenger_pid = inspect(challenger, database)
        if holder_pid == challenger_pid:
            raise RuntimeError("independent backend sessions required")
        # Check multiple explicit transaction boundaries before touching a session lock.
        for session, pid in ((holder, holder_pid), (challenger, challenger_pid)):
            session.query("BEGIN; COMMIT;")
            if inspect(session, database) != pid:
                raise RuntimeError("backend changed across transaction boundary")
        if holder.scalar(f"SELECT pg_try_advisory_lock({a}, {b});") != "t":
            raise RuntimeError("test lock unavailable")
        acquired = True
        holder.query("BEGIN; COMMIT;")
        if inspect(holder, database) != holder_pid or inspect(challenger, database) != challenger_pid:
            raise RuntimeError("backend changed during lock test")
        if challenger.scalar(f"SELECT pg_try_advisory_lock({a}, {b});") != "f":
            # If routing has changed, release any lock this connection acquired.
            challenger.scalar(f"SELECT pg_advisory_unlock({a}, {b});")
            raise RuntimeError("independent session did not observe contention")
        if holder.scalar(f"SELECT pg_advisory_unlock({a}, {b});") != "t":
            raise RuntimeError("holder could not release lock")
        acquired = False
        if challenger.scalar(f"SELECT pg_try_advisory_lock({a}, {b});") != "t":
            raise RuntimeError("lock did not become available")
        acquired = True
        if challenger.scalar(f"SELECT pg_advisory_unlock({a}, {b});") != "t":
            raise RuntimeError("challenger could not release lock")
        acquired = False
        return {"status": "PASS", "primary": True, "distinctBackends": True,
                "stableAcrossTransactions": True, "contentionObserved": True,
                "releasedAndReacquired": True, "cleanupVerified": True}
    finally:
        # Best-effort unlock on both connections if an intermediate check failed.
        if acquired:
            for session in sessions:
                try:
                    session.scalar(f"SELECT pg_advisory_unlock({a}, {b});")
                except (RuntimeError, OSError):
                    pass
        for session in sessions:
            session.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--service", required=True, help="Externally configured libpq service")
    parser.add_argument("--host", required=True, help="Independently verified TLS hostname")
    parser.add_argument("--database", required=True, help="Expected database name")
    parser.add_argument("--authorization-reference", required=True, help="Approved scoped window reference")
    parser.add_argument("--execute-authorized-probe", action="store_true")
    args = parser.parse_args()
    if (not args.execute_authorized_probe or not args.authorization_reference.strip()
            or not re.fullmatch(r"[A-Za-z0-9_-]+", args.service)
            or not re.fullmatch(r"[A-Za-z0-9.-]+", args.host)
            or not re.fullmatch(r"[A-Za-z0-9_]+", args.database)):
        parser.error("explicit approval and validated service, hostname and database are required")
    # Explicit sslmode overrides any weaker setting in the service definition.
    conninfo = f"service={args.service} host={args.host} dbname={args.database} sslmode=verify-full gssencmode=disable connect_timeout=10"
    command = ["psql", "-X", "-qAt", "-v", "ON_ERROR_STOP=1", "--dbname", conninfo]
    try:
        result = probe(command, args.database)
    except (RuntimeError, OSError, ValueError, subprocess.SubprocessError):
        print(json.dumps({"status": "FAILED", "cleanupVerified": False,
                          "action": "Stop and have the custodian inspect session locks before retrying."}))
        return 1
    result["clientTlsPolicy"] = "verify-full"
    result["scope"] = "authorized-session-affinity-probe"
    print(json.dumps(result, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
