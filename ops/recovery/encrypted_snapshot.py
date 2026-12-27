"""Create an encrypted, read-only application snapshot using libpq and pgcrypto.

The database encrypts before sending any application rows to the client. This is
an application export, not a Supabase managed backup or a cluster dump.
"""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from datetime import datetime, timezone

PROJECT = "bnxhamosvkvttubtghut"
TABLES = (
    "app_user", "auth_email_outbox", "auth_session", "book_configuration",
    "brick_catalogue_release", "brick_configuration", "cursor_nonce_key_prefix",
    "database_clock_watermark", "email_verification_token", "flyway_schema_history",
    "idempotency_record", "mutation_recovery_attempt", "mutation_recovery_record",
    "paper_configuration", "paper_sheet_profile", "paper_stock_profile",
    "password_reset_token", "pre_auth_session", "project", "project_operation_receipt",
    "project_revision", "rate_limit_bucket",
)


def validate_connection(env):
    host = env.get("PGHOST", "")
    user = env.get("PGUSER", "")
    direct = host == f"db.{PROJECT}.supabase.co"
    pooler = (re.fullmatch(r"[a-z0-9-]+(?:\.[a-z0-9-]+)*\.pooler\.supabase\.com", host)
              and user.endswith("." + PROJECT))
    if not (direct or pooler) or env.get("PGDATABASE") != "postgres":
        raise ValueError("Unexpected database binding")
    port = env.get("PGPORT", "5432")
    if not re.fullmatch(r"[0-9]{1,5}", port) or not 1 <= int(port) <= 65535:
        raise ValueError("Invalid database port")
    if env.get("PGSSLMODE") != "verify-full" or not Path(env.get("PGSSLROOTCERT", "")).is_file():
        raise ValueError("Verified TLS and a CA file are required")
    if not user or not (env.get("PGPASSWORD") or env.get("PGPASSFILE")):
        raise ValueError("Explicit libpq authentication is required")


def public_key(path, expected_sha):
    key = path.read_bytes()
    if (not re.fullmatch(r"[a-f0-9]{64}", expected_sha)
            or hashlib.sha256(key).hexdigest() != expected_sha
            or not key.startswith(b"-----BEGIN PGP PUBLIC KEY BLOCK-----")):
        raise ValueError("Public key pin mismatch")
    return key


def snapshot_sql(key):
    encoded = base64.b64encode(key).decode("ascii")
    expected = ", ".join("'" + name + "'" for name in TABLES)
    tables = ",\n".join(
        f"'{name}', coalesce((select jsonb_agg(to_jsonb(t)) from public.\"{name}\" t), '[]'::jsonb)"
        for name in TABLES)
    return f"""begin isolation level repeatable read read only;
set local search_path = pg_catalog, extensions, public;
set local row_security = off;
set local statement_timeout = '300s';
select replace(encode(pgp_pub_encrypt_bytea(
  convert_to(jsonb_build_object(
    'project', '{PROJECT}', 'database', current_database(),
    'snapshot', pg_current_snapshot()::text, 'capturedAt', clock_timestamp(),
    'tables', jsonb_build_object({tables}),
    'sequences', (select jsonb_build_object('cursor_nonce_counter_seq',
      jsonb_build_object('last_value', last_value, 'is_called', is_called))
      from public.cursor_nonce_counter_seq)
  )::text, 'UTF8'),
  dearmor(convert_from(decode('{encoded}', 'base64'), 'UTF8')),
  'cipher-algo=aes256,compress-algo=1'
), 'base64'), E'\\n', '')
where not exists (
  select 1 from pg_class c join pg_namespace n on n.oid = c.relnamespace
  where n.nspname = 'public' and c.relkind in ('r', 'p')
    and not (c.relname = any(array[{expected}]::text[]))
);
commit;
"""


def export(key, env):
    validate_connection(env)
    # Ignore ambient libpq overrides such as PGSERVICE and PGOPTIONS.
    allowed = ("PATH", "SystemRoot", "SYSTEMROOT", "HOME", "PGHOST", "PGPORT",
               "PGDATABASE", "PGUSER", "PGPASSWORD", "PGPASSFILE", "PGSSLMODE", "PGSSLROOTCERT")
    child = {k: env[k] for k in allowed if k in env}
    child["PGCONNECT_TIMEOUT"] = "15"
    try:
        result = subprocess.run(["psql", "-X", "-q", "-A", "-t", "--no-password",
                                 "-v", "ON_ERROR_STOP=1", "-P", "pager=off"],
                                input=snapshot_sql(key).encode(), stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, env=child, timeout=330, check=False)
        if result.returncode:
            raise ValueError("Database export failed")
        ciphertext = base64.b64decode(result.stdout.strip(), validate=True)
        if len(ciphertext) < 100:
            raise ValueError("Invalid encrypted output")
        return ciphertext
    except (OSError, subprocess.TimeoutExpired, ValueError) as exc:
        raise ValueError("Database export failed") from None


def private_directory(directory):
    # Windows mode bits do not establish a restrictive ACL. Refuse execution
    # until an ACL-aware implementation has been independently verified.
    if os.name != "posix":
        raise ValueError("A POSIX runner with private directory permissions is required")
    directory = directory.resolve(strict=True)
    root = Path(__file__).resolve().parents[2]
    repository_roots = [root] + [p for p in root.parents if (p / ".git").exists()]
    if not directory.is_dir() or any(directory.is_relative_to(p) for p in repository_roots):
        raise ValueError("Use a private directory outside the repository")
    stat = directory.stat()
    if stat.st_uid != os.getuid() or stat.st_mode & 0o077:
        raise ValueError("Output directory must be private to the current user")
    return directory


def save(directory, ciphertext, key_sha):
    directory = private_directory(directory)
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    target = directory / f"makerverse-{stamp}.pgp"
    manifest = target.with_suffix(".json")
    data = dict(schemaVersion=1, scope="application-logical-export", project=PROJECT,
                createdUtc=stamp, ciphertextSha256=hashlib.sha256(ciphertext).hexdigest(),
                recipientKeySha256=key_sha)
    for path, content in ((target, ciphertext), (manifest, (json.dumps(data, indent=2) + "\n").encode())):
        fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        with os.fdopen(fd, "wb") as out:
            out.write(content)
            out.flush()
            os.fsync(out.fileno())
    return data["ciphertextSha256"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--public-key", type=Path, required=True)
    parser.add_argument("--public-key-sha256", required=True)
    parser.add_argument("--output-directory", type=Path, required=True)
    args = parser.parse_args()
    try:
        key = public_key(args.public_key, args.public_key_sha256)
        # Validate the output location before opening a database connection.
        directory = private_directory(args.output_directory)
        digest = save(directory, export(key, os.environ), args.public_key_sha256)
        print("Encrypted application export created. SHA-256:", digest)
        return 0
    except (OSError, ValueError):
        print("Encrypted application export failed. Check local configuration securely.", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
