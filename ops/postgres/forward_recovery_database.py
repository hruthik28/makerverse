"""Disposable database setup for the forward-recovery rehearsal.

All plaintext stays inside the network-isolated PostgreSQL container's tmpfs.
"""
import ctypes
import hashlib
from pathlib import Path
import re
import secrets
import subprocess
import time
import zlib

TABLES = ("app_user", "auth_email_outbox", "auth_session", "book_configuration",
          "brick_catalogue_release", "brick_configuration", "cursor_nonce_key_prefix",
          "database_clock_watermark", "email_verification_token", "flyway_schema_history",
          "idempotency_record", "mutation_recovery_attempt", "mutation_recovery_record",
          "paper_configuration", "paper_sheet_profile", "paper_stock_profile",
          "password_reset_token", "pre_auth_session", "project", "project_operation_receipt",
          "project_revision", "rate_limit_bucket")
COLLABORATION_TABLES = ("project_member", "project_assistance", "project_workflow",
                        "project_collaboration_audit")
POSTGRES_IMAGE = ("postgres@sha256:"
                  "97fb53376be3e4fb1a8a61421daa69dcc3bf2fa39bda3259f5245f9a455af1a9")


def dpapi_unprotect(cipher):
    """Unprotect a CurrentUser DPAPI blob without writing the key to disk."""
    from ctypes import wintypes
    class Blob(ctypes.Structure):
        _fields_ = [("size", wintypes.DWORD), ("data", ctypes.POINTER(ctypes.c_ubyte))]
    buffer = (ctypes.c_ubyte * len(cipher)).from_buffer_copy(cipher)
    source, target = Blob(len(cipher), buffer), Blob()
    if not ctypes.windll.crypt32.CryptUnprotectData(ctypes.byref(source), None, None, None,
                                                     None, 0, ctypes.byref(target)):
        raise RuntimeError("DPAPI key unavailable")
    try:
        return ctypes.string_at(target.data, target.size)
    finally:
        ctypes.windll.kernel32.LocalFree(target.data)


def migration_checksum(raw):
    crc = 0
    for line in raw.decode("utf-8-sig").splitlines():
        crc = zlib.crc32(line.encode("utf-8"), crc)
    return crc if crc < 2**31 else crc - 2**32


def verify_tcp_password_required(dx, sql, db):
    # Local socket administration is intentional. The application shares the
    # network namespace, so TCP must never accept an unauthenticated superuser.
    unsafe = sql("SELECT count(*) > 0 AND bool_and(auth_method = 'scram-sha-256' AND error IS NULL) "
                 "FROM pg_hba_file_rules WHERE type LIKE 'host%';", "postgres")
    if unsafe.strip() != b"t":
        raise ValueError("TCP authentication is not restricted to SCRAM")
    try:
        dx(db, "sh", "-c", "PGPASSWORD= PGPASSFILE=/dev/null psql -X -w -h 127.0.0.1 "
           "-U postgres -d postgres -c 'SELECT 1'")
    except RuntimeError:
        return
    raise ValueError("Unauthenticated TCP superuser access was accepted")

def verify_role_separation(run, db, docker_env, app_password):
    env = {**docker_env, "PGPASSWORD": app_password}
    prefix = ["docker", "exec", "-e", "PGPASSWORD", db, "psql", "-X", "-w", "-h", "127.0.0.1"]
    for role in ("postgres", "makerverse_migrator"):
        try:
            run(prefix + ["-U", role, "-d", "postgres", "-c", "SELECT 1"], env=env)
        except RuntimeError:
            continue
        raise ValueError("Application password accepted for a privileged role")
    identity = run(prefix + ["-U", "makerverse_production_app", "-d", "makerverse_production",
                             "-t", "-A", "-c", "SELECT current_user"], env=env)
    if identity.strip() != b"makerverse_production_app":
        raise ValueError("Application TCP identity verification failed")


def verified_migration_prefix(files, rows):
    """Require an exact, nonempty prefix of the reviewed migration history."""
    if not isinstance(rows, list) or not 0 < len(rows) <= len(files):
        raise ValueError("Invalid snapshot migration history length")
    expected = [[str(int(file.name.split("__")[0][1:])), file.name,
                 migration_checksum(file.read_bytes()), True] for file in files[:len(rows)]]
    if rows != expected:
        raise ValueError("Snapshot migration history differs from source")
    return len(rows)


def provision(*, run, dx, sql, db, root, output, snapshot_dir, snapshot_sha256, project, docker_env):
    """Initialize only the caller's uniquely named disposable container."""
    if not re.fullmatch(r"mv-forward-[0-9a-f]{12}-db", db):
        raise ValueError("Disposable database name required")
    root = Path(root)
    if bool(snapshot_dir) != bool(snapshot_sha256) or bool(snapshot_dir) != bool(project):
        raise ValueError("Snapshot directory, checksum and project must be supplied together")
    if snapshot_sha256 and not re.fullmatch(r"[0-9a-f]{64}", snapshot_sha256):
        raise ValueError("Invalid snapshot checksum")
    if project and not re.fullmatch(r"[a-z0-9]{20}", project):
        raise ValueError("Invalid project identity")
    # Separate random admin password is passed only in the Docker process
    # environment. It is never included in the application environment.
    admin_env = {**docker_env, "POSTGRES_PASSWORD": secrets.token_urlsafe(48)}
    run(["docker", "run", "-d", "--pull", "never", "--log-driver", "none", "--name", db,
         "--label", "makerverse.forward-recovery=" + db[:-3],
         "--network", "none", "--tmpfs", "/var/lib/postgresql/data:rw",
         "--tmpfs", "/run/keys:rw,exec,mode=0700", "-e", "POSTGRES_PASSWORD",
         "-e", "POSTGRES_INITDB_ARGS=--auth-local=trust --auth-host=scram-sha-256",
         "-e", "POSTGRES_HOST_AUTH_METHOD=scram-sha-256",
         POSTGRES_IMAGE], env=admin_env)
    del admin_env
    for _ in range(120):
        try:
            dx(db, "pg_isready", "-h", "127.0.0.1", "-U", "postgres")
            break
        except RuntimeError:
            time.sleep(1)
    else:
        raise RuntimeError("PostgreSQL startup timeout")
    verify_tcp_password_required(dx, sql, db)
    dx(db, "sh", "-c", "mkdir -p /run/keys/gpg; chmod 700 /run/keys/gpg; chown -R postgres:postgres /run/keys")
    sql("CREATE ROLE makerverse_migrator NOLOGIN; CREATE ROLE makerverse_app NOLOGIN;", "postgres")
    sql("CREATE DATABASE makerverse_production OWNER makerverse_migrator;", "postgres")
    sql("GRANT USAGE, CREATE ON SCHEMA public TO makerverse_migrator; "
        "GRANT USAGE ON SCHEMA public TO makerverse_app;")
    sql("SET ROLE makerverse_migrator; CREATE TABLE public.flyway_schema_history "
        "(installed_rank INTEGER NOT NULL PRIMARY KEY, version VARCHAR(50), description VARCHAR(200) NOT NULL, "
        "type VARCHAR(20) NOT NULL, script VARCHAR(1000) NOT NULL, checksum INTEGER, installed_by VARCHAR(100) NOT NULL, "
        "installed_on TIMESTAMP NOT NULL DEFAULT now(), execution_time INTEGER NOT NULL, success BOOLEAN NOT NULL);")
    files = sorted((root / "backend/src/main/resources/db/migration").glob("V*__*.sql"),
                   key=lambda p: int(p.name.split("__")[0][1:]))
    if not files:
        raise ValueError("Migration files required")
    def apply_files(selected, first_rank):
        for rank, file in enumerate(selected, first_rank):
            raw = file.read_bytes()
            sql("SET ROLE makerverse_migrator;\n" + raw.decode("utf-8-sig"))
            version = str(int(file.name.split("__")[0][1:]))
            sql("SET ROLE makerverse_migrator; INSERT INTO flyway_schema_history "
                "(installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) "
                f"VALUES ({rank},'{version}','rehearsal','SQL','{file.name}',{migration_checksum(raw)},"
                "'makerverse_migrator',0,true);")

    prefix = len(files)
    if snapshot_dir:
        folder = Path(snapshot_dir)
        cipher = (folder / "application-snapshot.pgp").read_bytes()
        if hashlib.sha256(cipher).hexdigest() != snapshot_sha256:
            raise ValueError("Snapshot checksum mismatch")
        key = dpapi_unprotect((folder / "recovery-key.dpapi").read_bytes())
        try:
            dx("-i", db, "gpg", "--homedir", "/run/keys/gpg", "--batch", "--import", data=key)
        finally:
            del key
        dx("-i", db, "sh", "-c", "umask 077; gpg --homedir /run/keys/gpg --batch --decrypt "
           "> /run/keys/snapshot.json 2>/dev/null && chown postgres:postgres /run/keys/snapshot.json", data=cipher)
        identity = sql("SELECT (pg_read_file('/run/keys/snapshot.json')::jsonb->>'project') = '"
                       + project + "' AND (pg_read_file('/run/keys/snapshot.json')::jsonb->>'database') = 'postgres';")
        if identity.strip() != b"t":
            raise ValueError("Snapshot source identity mismatch")
        import json
        history = json.loads(sql("SELECT jsonb_agg(jsonb_build_array(x->>'version',x->>'script',"
                                 "(x->>'checksum')::integer,(x->>'success')::boolean) "
                                 "ORDER BY (x->>'installed_rank')::integer) FROM "
                                 "jsonb_array_elements(pg_read_file('/run/keys/snapshot.json')::jsonb"
                                 "->'tables'->'flyway_schema_history') x;"))
        prefix = verified_migration_prefix(files, history)
    apply_files(files[:prefix], 1)
    if snapshot_dir:
        tables = TABLES + (COLLABORATION_TABLES if prefix >= 21 else ())
        if prefix >= 21:
            complete = sql("SELECT (pg_read_file('/run/keys/snapshot.json')::jsonb->'tables') ?& "
                           "ARRAY['project_member','project_assistance','project_workflow','project_collaboration_audit'];")
            if complete.strip() != b"t":
                raise ValueError("Snapshot lacks collaboration tables")
        load = "SET session_replication_role=replica; TRUNCATE " + ",".join("public." + t for t in tables) + " CASCADE;\n"
        for table in tables:
            load += (f"INSERT INTO public.{table} OVERRIDING SYSTEM VALUE SELECT * FROM "
                     f"jsonb_populate_recordset(NULL::public.{table}, "
                     f"pg_read_file('/run/keys/snapshot.json')::jsonb->'tables'->'{table}');\n")
        load += ("SELECT setval('public.cursor_nonce_counter_seq', "
                 "(pg_read_file('/run/keys/snapshot.json')::jsonb->'sequences'->'cursor_nonce_counter_seq'->>'last_value')::bigint, "
                 "(pg_read_file('/run/keys/snapshot.json')::jsonb->'sequences'->'cursor_nonce_counter_seq'->>'is_called')::boolean);"
                 " SET session_replication_role=origin;")
        sql(load)
        for table in tables:
            equal = sql(f"SELECT coalesce((SELECT jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text) "
                        f"FROM public.{table} t),'[]'::jsonb) = coalesce((SELECT jsonb_agg(x ORDER BY x::text) "
                        f"FROM jsonb_array_elements(pg_read_file('/run/keys/snapshot.json')::jsonb->'tables'->'{table}') x),'[]'::jsonb);")
            if equal.strip() != b"t":
                raise ValueError("Snapshot row equality failed")
        verify_foreign_keys(sql)
        apply_files(files[prefix:], prefix + 1)
    verify_migrations(sql, root)
    grants = (root / "ops/postgres/reconcile-roles.sql").read_text(encoding="utf-8")
    grants = grants.replace("DATABASE makerverse ", "DATABASE makerverse_production ")
    grants = grants[grants.index("REVOKE ALL ON DATABASE"):]
    password = secrets.token_hex(32)
    sql("REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA public FROM PUBLIC;")
    sql(grants)
    sql("ALTER ROLE makerverse_app NOLOGIN; CREATE ROLE makerverse_production_app LOGIN INHERIT NOSUPERUSER "
        "NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD '" + password +
        "' IN ROLE makerverse_app; REVOKE TEMP ON DATABASE makerverse_production FROM PUBLIC;")
    verify_role_separation(run, db, docker_env, password)
    dx(db, "sh", "-c", "openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj /CN=localhost "
       "-addext subjectAltName=DNS:localhost -keyout /run/keys/server.key -out /run/keys/server.crt "
       ">/dev/null 2>&1; chown postgres:postgres /run/keys/server.*; chmod 600 /run/keys/server.key; chmod 644 /run/keys/server.crt")
    for setting in ("ssl_cert_file='/run/keys/server.crt'", "ssl_key_file='/run/keys/server.key'", "ssl=on"):
        sql("ALTER SYSTEM SET " + setting + ";", "postgres")
    sql("SELECT pg_reload_conf();", "postgres")
    (Path(output) / "server.crt").write_bytes(dx(db, "cat", "/run/keys/server.crt"))
    return password


def verify_migrations(sql, root):
    import json
    files = sorted((Path(root) / "backend/src/main/resources/db/migration").glob("V*__*.sql"),
                   key=lambda p: int(p.name.split("__")[0][1:]))
    rows = json.loads(sql("SELECT jsonb_agg(jsonb_build_array(version,checksum,success) "
                          "ORDER BY installed_rank) FROM flyway_schema_history;"))
    expected = [[str(int(f.name.split("__")[0][1:])), migration_checksum(f.read_bytes()), True] for f in files]
    if rows != expected:
        raise ValueError("Flyway history differs from source migrations")
    return len(expected)


def verify_foreign_keys(sql):
    # This DDL is restricted to the disposable database created by provision.
    sql("""DO $$ DECLARE r record; BEGIN
      FOR r IN SELECT conrelid::regclass AS tbl, conname, pg_get_constraintdef(oid) AS definition
        FROM pg_constraint WHERE contype='f' AND connamespace='public'::regnamespace LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I',r.tbl,r.conname);
        EXECUTE format('ALTER TABLE %s ADD CONSTRAINT %I %s NOT VALID',r.tbl,r.conname,r.definition);
        EXECUTE format('ALTER TABLE %s VALIDATE CONSTRAINT %I',r.tbl,r.conname);
      END LOOP; END $$;""")


def project_fingerprints(sql, excluded=()):
    import json
    import uuid
    if any(str(uuid.UUID(value)) != value for value in excluded):
        raise ValueError("Canonical synthetic project IDs required")
    ids = ",".join("'" + value + "'::uuid" for value in excluded)
    result = {}
    for table in ("project", "project_revision", "book_configuration", "brick_configuration"):
        where = ""
        if ids:
            if table == "project":
                where = f" WHERE t.id NOT IN ({ids})"
            elif table == "project_revision":
                where = f" WHERE t.project_id NOT IN ({ids})"
            else:
                where = (" WHERE t.revision_id NOT IN "
                         f"(SELECT id FROM project_revision WHERE project_id IN ({ids}))")
        result[table] = json.loads(sql(
            "SELECT jsonb_build_object('count',count(*),'sha256',"
            "encode(sha256(convert_to(coalesce(jsonb_agg(to_jsonb(t) ORDER BY to_jsonb(t)::text)::text,"
            f"'[]'),'UTF8')),'hex')) FROM public.{table} t{where};"))
    return result
