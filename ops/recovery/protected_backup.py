"""Stream a PostgreSQL dump to a pinned OpenPGP recipient without plaintext files.

The source connection is supplied only through PG* environment variables.
The container receives the allowlisted values over stdin and has logging disabled.
This tool does not create authority, keys, storage, or a restore destination.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import uuid
from datetime import datetime, timezone

IMAGE = "postgres@sha256:97fb53376be3e4fb1a8a61421daa69dcc3bf2fa39bda3259f5245f9a455af1a9"

# No connection data is interpolated into this program or passed in argv.
CONTAINER = r"""
set -euo pipefail
umask 077
[[ $(sha256sum /run/source-ca.pem | cut -d ' ' -f 1) == "$3" ]] || exit 1
for name in PGHOST PGPORT PGDATABASE PGUSER PGPASSWORD EXPECTED_ROLE; do
  IFS= read -r "$name" || exit 1
  export "$name"
done
export PGSSLMODE=verify-full PGSSLROOTCERT=/run/source-ca.pem PGCONNECT_TIMEOUT=15
export PGAPPNAME=makerverse-protected-backup
actual=$(psql -X -w -qAt -v ON_ERROR_STOP=1 -c "SELECT current_database() || '|' || current_user")
[[ "$actual" == "$PGDATABASE|$EXPECTED_ROLE" ]] || exit 1
if [[ "$1" == probe ]]; then
  version=$(psql -X -w -qAt -v ON_ERROR_STOP=1 -c "SELECT version FROM public.flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank DESC LIMIT 1")
  server=$(psql -X -w -qAt -v ON_ERROR_STOP=1 -c "SHOW server_version_num")
  [[ "$version" =~ ^[0-9]+([.][0-9]+)*$ && "$server" =~ ^[0-9]+$ ]] || exit 1
  printf '%s|%s\n' "$version" "$server"
  exit 0
fi
[[ "$1" == dump ]] || exit 1
mkdir -m 700 /tmp/gnupg
export GNUPGHOME=/tmp/gnupg
gpg --batch --with-colons --import-options show-only --import /run/recipient.asc > /tmp/key-info
[[ $(grep -c '^pub:' /tmp/key-info) == 1 ]] || exit 1
! grep -q '^sec:' /tmp/key-info || exit 1
fingerprint=$(awk -F: '/^fpr:/ {print $10; exit}' /tmp/key-info)
[[ "$fingerprint" == "$2" ]] || exit 1
gpg --batch --import /run/recipient.asc >/dev/null
pg_dump --no-password --format=custom | gpg --batch --trust-model always --cipher-algo AES256 --compress-algo none --encrypt --recipient "$fingerprint"
"""


def utc():
    return datetime.now(timezone.utc).isoformat()


def regular_file(path):
    if ".." in Path(path).parts:
        raise ValueError("Parent traversal is not permitted")
    path = Path(path).absolute()
    if not path.is_file() or any(p.is_symlink() or
            getattr(p.lstat(), "st_file_attributes", 0) & 0x400
            for p in (path, *path.parents)):
        raise ValueError("A regular, non-link input file is required")
    return path


def private_directory(path):
    if ".." in Path(path).parts:
        raise ValueError("Parent traversal is not permitted")
    path = Path(path).absolute()
    if not path.is_dir() or any(p.is_symlink() or
            getattr(p.lstat(), "st_file_attributes", 0) & 0x400
            for p in (path, *path.parents)):
        raise ValueError("A non-link protected output directory is required")
    if os.name == "nt":
        check = r"""
$ErrorActionPreference='Stop'
$acl=Get-Acl -LiteralPath $env:MV_ACL_PATH
$me=[Security.Principal.WindowsIdentity]::GetCurrent().User.Value
$allowed=@($me,'S-1-5-18','S-1-5-32-544')
$owner=$acl.GetOwner([Security.Principal.SecurityIdentifier]).Value
$bad=@($acl.GetAccessRules($true,$true,[Security.Principal.SecurityIdentifier]) | Where-Object {
  $_.AccessControlType -eq 'Allow' -and $_.IdentityReference.Value -notin $allowed
})
if ($owner -ne $me -or $bad.Count -ne 0) { exit 1 }
"""
        result = subprocess.run(["pwsh", "-NoProfile", "-NonInteractive", "-Command", check],
                                env=dict(os.environ, MV_ACL_PATH=str(path)),
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        if result.returncode:
            raise ValueError("Output directory ACL is not restricted to the owner and system administrators")
    else:
        st = path.stat()
        if st.st_uid != os.getuid() or stat.S_IMODE(st.st_mode) & 0o077:
            raise ValueError("Output directory must be owned by the caller with mode 0700")
    return path


def settings(config, env):
    keys = {"sourceId", "host", "port", "database", "connectionUser", "role",
            "recipientFingerprint", "caSha256", "network"}
    if set(config) != keys:
        raise ValueError("Invalid backup configuration fields")
    if (not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9.-]*", config["host"]) or
            not re.fullmatch(r"[a-zA-Z0-9_-]{1,80}", config["sourceId"]) or
            not re.fullmatch(r"[0-9]{1,5}", str(config["port"])) or
            not 1 <= int(config["port"]) <= 65535 or
            not re.fullmatch(r"[a-zA-Z0-9_]+", config["database"]) or
            not re.fullmatch(r"[a-zA-Z0-9_.-]+", config["connectionUser"]) or
            not re.fullmatch(r"[a-zA-Z0-9_]+", config["role"]) or
            not re.fullmatch(r"(?:[0-9A-F]{40}|[0-9A-F]{64})", config["recipientFingerprint"]) or
            not re.fullmatch(r"[0-9a-f]{64}", config["caSha256"]) or
            not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9_.-]*", config["network"]) or
            config["network"] in {"host", "none"}):
        raise ValueError("Invalid source, recipient or network binding")
    expected = {"PGHOST": config["host"], "PGPORT": str(config["port"]),
                "PGDATABASE": config["database"], "PGUSER": config["connectionUser"]}
    if any(env.get(k) != v for k, v in expected.items()):
        raise ValueError("Connection does not match the approved source binding")
    password = env.get("PGPASSWORD", "")
    if not password or any(c in password for c in "\r\n\0"):
        raise ValueError("A nonempty single-line password is required")
    return [*expected.values(), password, config["role"]]


def mount(path, target):
    if "," in str(path):
        raise ValueError("Mount paths cannot contain commas")
    return f"type=bind,source={path},target={target},readonly"


def read_config(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("Duplicate configuration field")
            result[key] = value
        return result
    path = regular_file(path)
    if path.stat().st_size > 16384:
        raise ValueError("Configuration exceeds size limit")
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)


def run_container(config, values, ca, recipient, mode, output):
    token = uuid.uuid4().hex
    name = "mv-protected-backup-" + token
    command = ["docker", "run", "--rm", "--name", name, "--label", "makerverse.backup-run=" + token,
               "--pull=never", "--interactive",
               "--log-driver=none", "--read-only", "--cap-drop=ALL",
               "--security-opt=no-new-privileges", "--network", config["network"],
               "--tmpfs", "/tmp:rw,nosuid,mode=0700",
               "--tmpfs", "/var/lib/postgresql/data:rw,nosuid",
               "--mount", mount(ca, "/run/source-ca.pem"),
               "--mount", mount(recipient, "/run/recipient.asc"),
               "--entrypoint", "bash", IMAGE, "-c", CONTAINER, "--", mode,
               config["recipientFingerprint"], config["caSha256"]]
    data = ("\n".join(values) + "\n").encode()
    try:
        result = subprocess.run(command, input=data, stdout=output, stderr=subprocess.DEVNULL,
                                timeout=3700, check=False)
    except (subprocess.TimeoutExpired, KeyboardInterrupt):
        # A terminated Docker client can leave the container running. Remove
        # only the container bearing this invocation's unpredictable label.
        label = subprocess.run(["docker", "inspect", "--format",
                                '{{index .Config.Labels "makerverse.backup-run"}}', name],
                               stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, timeout=30)
        if label.returncode == 0 and label.stdout.strip() == token.encode():
            subprocess.run(["docker", "rm", "-f", "-v", name], check=True, timeout=30,
                           stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        raise ValueError("Protected container interrupted") from None
    if result.returncode:
        raise ValueError("Protected container operation failed; no backup accepted")
    return result.stdout


def create(config, env, ca, recipient, directory, confirmed_source):
    values = settings(config, env)
    if confirmed_source != config["sourceId"]:
        raise ValueError("Explicit source confirmation required")
    ca, recipient = regular_file(ca), regular_file(recipient)
    directory = private_directory(directory)
    if (directory.is_relative_to(Path(__file__).resolve().parents[2]) or
            any((parent / ".git").exists() for parent in (directory, *directory.parents))):
        raise ValueError("Backup storage must be outside the repository")
    started = utc()
    probe = run_container(config, values, ca, recipient, "probe", subprocess.PIPE)
    match = re.fullmatch(rb"([0-9]+(?:\.[0-9]+)*)\|([0-9]+)\n", probe or b"")
    if not match:
        raise ValueError("Source schema metadata is unavailable")
    identifier = uuid.uuid4().hex
    partial = directory / (identifier + ".partial")
    archive = directory / (identifier + ".pgdump.gpg")
    manifest = directory / (identifier + ".json")
    try:
        fd = os.open(partial, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        with os.fdopen(fd, "wb") as stream:
            run_container(config, values, ca, recipient, "dump", stream)
            stream.flush()
            os.fsync(stream.fileno())
        with partial.open("rb") as stream:
            if partial.stat().st_size < 32 or not (stream.read(1)[0] & 0x80):
                raise ValueError("Encrypted archive is empty or malformed")
            stream.seek(0)
            checksum = hashlib.file_digest(stream, "sha256").hexdigest()
        # Windows rename refuses an existing destination. POSIX hard links provide
        # the same no-replacement property without a check-then-rename race.
        if os.name == "nt":
            os.rename(partial, archive)
        else:
            os.link(partial, archive)
            partial.unlink()
        record = dict(schemaVersion=1, scope="protected-logical-export",
                      sourceId=config["sourceId"],
                      sourceBindingSha256=hashlib.sha256(
                          "|".join(map(str, values[:4] + [values[5]])).encode()).hexdigest(),
                      flywayVersion=match[1].decode(), serverVersionNumber=match[2].decode(),
                      startedAt=started, completedAt=utc(), archive=archive.name,
                      archiveSha256=checksum, recipientFingerprint=config["recipientFingerprint"],
                      toolImage=IMAGE, restoreVerified=False)
        with manifest.open("x", encoding="utf-8") as stream:
            json.dump(record, stream, indent=2)
            stream.write("\n")
        return manifest
    finally:
        if partial.exists():
            partial.unlink()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--ca", type=Path, required=True)
    parser.add_argument("--recipient", type=Path, required=True)
    parser.add_argument("--output-dir", type=Path, required=True)
    parser.add_argument("--confirm-source", required=True)
    parser.add_argument("--execute", action="store_true")
    args = parser.parse_args()
    if not args.execute:
        parser.error("Explicit --execute is required")
    try:
        config = read_config(args.config)
        create(config, os.environ, args.ca, args.recipient, args.output_dir, args.confirm_source)
    except (ValueError, OSError, KeyError, TypeError, subprocess.SubprocessError):
        raise SystemExit("Protected backup failed. No successful receipt was issued.") from None
    print("Encrypted backup and integrity manifest created. Isolated restore remains unverified.")


if __name__ == "__main__":
    main()
