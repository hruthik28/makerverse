"""Read-only libpq TLS and backend-session observations. Never emits connection secrets."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess


def conn_quote(value):
    return "'" + str(value).replace("\\", "\\\\").replace("'", "\\'") + "'"


def connection_info(service, host, database, root):
    if (not re.fullmatch(r"[A-Za-z0-9_-]+", service)
            or not re.fullmatch(r"[A-Za-z0-9.-]+", host)
            or not re.fullmatch(r"[A-Za-z0-9_]+", database)
            or not Path(root).is_absolute() or not Path(root).is_file()):
        raise ValueError("Invalid connection inputs")
    return (f"service={service} host={host} dbname={database} sslmode=verify-full "
            f"sslrootcert={conn_quote(root)} gssencmode=disable connect_timeout=10")


def statements(role):
    if not re.fullmatch(r"[a-z_][a-z0-9_]*", role):
        raise ValueError("Invalid runtime role")
    sample = ("SELECT json_build_object('roleMatches', session_user = '" + role + "', "
              "'primary', NOT pg_is_in_recovery(), 'backendPid', pg_backend_pid(), "
              "'postgresTls', (SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()))::text;")
    return "\n".join(["BEGIN READ ONLY;", sample, "COMMIT;"] * 3) + "\n"


def summarize(output):
    rows = [json.loads(line) for line in output.splitlines() if line.strip()]
    if len(rows) != 3 or any(set(row) != {"roleMatches", "primary", "backendPid", "postgresTls"} for row in rows):
        raise ValueError("Unexpected database response")
    identity = all(row["roleMatches"] is True and row["primary"] is True
                   and type(row["backendPid"]) is int and row["backendPid"] > 0 for row in rows)
    affinity = identity and len({row["backendPid"] for row in rows}) == 1
    encrypted = identity and all(row["postgresTls"] is True for row in rows)
    return {"status": "PASS" if affinity and encrypted else "BLOCKED",
            "clientTlsPolicy": "verify-full", "runtimeRoleAndPrimary": identity,
            "postgresFacingTls": encrypted, "stableAcrossThreeTransactions": affinity,
            "limitation": "Finite PID sampling does not prove session-mode routing or pool configuration."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("service", "host", "database", "root-cert", "runtime-role", "authorization-reference"):
        parser.add_argument("--" + name, required=True)
    parser.add_argument("--execute-readonly", action="store_true")
    args = parser.parse_args()
    if not args.execute_readonly or not args.authorization_reference.strip():
        parser.error("An approved read-only connection window is required")
    try:
        info = connection_info(args.service, args.host, args.database, args.root_cert)
        sql = statements(args.runtime_role)
        # Explicit host and verify-full override service defaults. Suppress stderr,
        # which can include endpoint or authentication details.
        env = {key: value for key, value in os.environ.items()
               if not key.upper().startswith("PG") or key.upper() in {"PGSERVICEFILE", "PGPASSFILE"}}
        result = subprocess.run(["psql", "-X", "-qAt", "-w", "-v", "ON_ERROR_STOP=1",
                                 "--dbname", info], input=sql, text=True, capture_output=True,
                                timeout=40, env=env, check=False)
        if result.returncode:
            raise ValueError("Connection or query failed")
        report = summarize(result.stdout)
    except (OSError, ValueError, subprocess.SubprocessError):
        report = {"status": "BLOCKED", "reason": "Connection, input or response validation failed"}
    print(json.dumps(report, sort_keys=True))
    return 0 if report["status"] == "PASS" else 1


if __name__ == "__main__":
    raise SystemExit(main())
