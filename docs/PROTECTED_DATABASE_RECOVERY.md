# Protected database recovery

## Scope

`ops/recovery/protected_backup.py` streams a PostgreSQL custom-format logical
dump into OpenPGP encryption inside a disposable, read-only container. Only
ciphertext leaves the container on stdout. Docker logging is disabled, stderr
is suppressed, and the connection password is delivered through stdin.
The tool never restores or changes the source database.

This is a logical export. It does not establish provider-managed retention,
cluster-global roles, external object storage, configuration, or a successful
restore. Supabase-managed schemas and permissions require separate review.
The manifest records source binding, migration version, tool image, timestamps,
ciphertext hash and recipient fingerprint. It explicitly leaves
`restoreVerified` false.

## Preconditions

- An authorized existing connection supplies `PGHOST`, `PGPORT`,
  `PGDATABASE`, `PGUSER` and `PGPASSWORD` through a protected process
  environment. Do not put values in arguments, files in the repository, logs,
  or CI output.
- Supply a reviewed external JSON configuration with exactly `sourceId`,
  `host`, `port`, `database`, `connectionUser`, `role`,
  `recipientFingerprint`, `caSha256` and `network`. The connection fields
  must match the environment. `role` is the actual PostgreSQL
  `current_user`, which can differ from a pooler connection username.
- Supply the trusted CA certificate and its independently pinned SHA-256.
  The container forces TLS `verify-full`. Supply an armored public OpenPGP
  key whose primary fingerprint matches the configuration. The private key
  stays with its authorized custodian and is never supplied to this exporter.
- Use an existing protected directory outside any Git working tree. On Windows
  it must be owned by the caller with allow entries limited to the caller,
  SYSTEM and Administrators. On POSIX it must be caller-owned with no group or
  other access. Protect the parent directory and arrange an approved retention
  and key-recovery policy.
- The pinned PostgreSQL image must already exist locally. The tool never pulls
  an image. The source must permit a complete logical dump, including the
  schema and objects required for recovery. A failed dump produces no success
  receipt.

## Invocation

With the authorized secret reference already injected into the process:

```text
python -B ops/recovery/protected_backup.py --config CONFIG_PATH --ca CA_PATH --recipient PUBLIC_KEY_PATH --output-dir PROTECTED_DIRECTORY --confirm-source SOURCE_ID --execute
```

The source identity and PostgreSQL role are checked before dumping. A
successful invocation produces a uniquely named encrypted archive and JSON
manifest. A manifest checksum is an integrity check, not independent proof of
custody or recovery. Do not treat a successful export as a restore result.

## Isolated recovery

Verify the ciphertext checksum against the retained manifest. Use the
authorized private-key custody mechanism to decrypt directly into
`pg_restore` in a newly created, isolated PostgreSQL instance. Never decrypt to
an unprotected file or restore into the source. Restore required roles and
grants through the approved role procedure, verify schema and migration
history, constraints, row integrity and effective privileges, and exercise
the exact candidate and previous release against that isolated copy. Record
the results and cleanup separately. A logical export excludes cluster globals;
do not assume it recreates roles or provider infrastructure.

The opt-in test below uses only synthetic data, a private Docker network and
disposable databases. It tests TLS, fingerprint and CA rejection, encrypted
streaming and isolated restore. It provides `PASS_LOCAL` evidence only.

```text
MAKERVERSE_RUN_BACKUP_INTEGRATION=1 python -B -m unittest discover -s ops/recovery -p test_protected_backup_integration.py
```

Set the environment variable using the shell's normal syntax. The test
requires Docker and the pinned image. CI runs this synthetic rehearsal without
production credentials or target access.
