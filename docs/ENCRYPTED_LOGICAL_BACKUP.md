# Encrypted application snapshots

The optional [snapshot tool](../ops/recovery/encrypted_snapshot.py) runs a
read-only, repeatable-read PostgreSQL transaction. It encrypts application
rows inside PostgreSQL using the installed pgcrypto extension and an RSA
OpenPGP encryption public key. No private key is needed on the export runner.
The source must already provide pgcrypto and the reader must already have
SELECT access to all listed application tables and the cursor sequence. The
tool never creates extensions, grants privileges or changes the database.
Unexpected public tables cause the export to fail until the table inventory
has been reviewed. Missing tables or sequence access also fail the export.

This is an application-level logical snapshot. It excludes Supabase-managed
schemas, role definitions, grants, provider settings, secrets, and infrastructure.
It is not a provider-managed backup or a complete cluster dump. Sequence values
are not transactional in PostgreSQL. Restore only to an isolated database and
verify schema, data, ownership, privileges and migration history before use.
Never reset a live cursor sequence from an export.

## Unattended invocation

Use an existing authorized POSIX runner with Python, `psql`, a trusted CA file,
and a private output directory outside the repository. Windows execution is
refused because mode bits do not verify Windows ACLs. Supply libpq settings through
the runner's existing secret mechanism. Required settings are `PGHOST`,
`PGDATABASE`, `PGUSER`, `PGSSLMODE=verify-full`, `PGSSLROOTCERT`, and either
`PGPASSWORD` or `PGPASSFILE`. The host must be the designated project's direct
endpoint or its Supabase pooler endpoint with the project reference in the
username. `PGPORT` is optional. Do not put credentials in command arguments,
source files, task definitions, or logs.

Pin the SHA-256 of the exported armored public key through an independent
trusted configuration. Use a key with an RSA encryption subkey. Keep the
private key in the existing protected recovery custody and test decryption
from that custody separately. The command accepts only the public key.

```text
python ops/recovery/encrypted_snapshot.py --public-key <public-key-file> --public-key-sha256 <pinned-sha256> --output-directory <private-directory>
```

The output consists of a timestamped OpenPGP ciphertext and a JSON manifest
with the ciphertext and recipient-key checksums. POSIX output directories must
be owned by the current user with no group or other access. The manifest is a
checksum record, not an independently signed provider attestation. Keep the
ciphertext and manifest together in authorized protected storage, and verify
the checksum and authenticated decryption before an isolated restore.

## Scheduling and custody

The command is suitable for an existing authorized scheduler. Configure a
schedule only after verifying a read-only connection, protected public-key pin,
private-key custody, protected retention destination, and alert delivery.
The current repository has no configured protected GitHub environment or
verified recurring backup credential and retention destination. No schedule
is enabled here. GitHub Actions artifacts are not a permanent backup store.
Do not place exports in the repository or send them to an unapproved service.
Use existing storage and quota only, and check that a restore from a retained
copy works. A local copy on the same disk does not protect against disk loss.

## Verification

Run `python -B ops/recovery/test_encrypted_snapshot.py` for the offline tests.
With Docker and the locally available `postgres:17` image, set
`MAKERVERSE_TEST_DOCKER=1` and run the same command for a network-isolated
synthetic PostgreSQL encryption/decryption and schema-drift test. This
verifies the tool locally. It does not prove production credentials, retention,
or a scheduled backup. Do not use the production database for the test.
