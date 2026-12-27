# Forward recovery rehearsal

The rehearsal starts a network-isolated PostgreSQL 17 container using tmpfs
for database and key material. It runs the candidate, creates and updates Book
and Brick projects, restarts the candidate, interrupts the application
container, and starts the separate read-only recovery image. It verifies both
revisions and exports, rejects business writes and checks retained rows and
Flyway checksums. This exercises forward recovery of service access.
Historical-artifact rollback remains a separate requirement.

## Local execution

Use a local Linux Docker engine with the required images already present.
Build candidate and recovery images from clean, independently identified
source commits with the production-studios UI build argument and the
`org.opencontainers.image.revision` label. Record their full Docker
configuration IDs with `docker image inspect`. A local configuration ID is
not a published OCI manifest digest.

Run `python ops/postgres/rehearse-forward-recovery.py --help` for the
required image and commit arguments. Run once with `--clean` and once with
`--snapshot-dir`, `--snapshot-sha256` and `--project`. The latter requires
the protected application snapshot `application-snapshot.pgp` and its
CurrentUser Windows DPAPI key `recovery-key.dpapi`. Supply the independently
recorded ciphertext checksum and project identity. The script imports the
key directly into container tmpfs and decrypts there. Do not commit snapshot
or key files. The export excludes provider-managed schemas and configuration.

The script rejects remote Docker endpoints and connection overrides, uses
only synthetic application credentials, disables container log storage and
removes only containers carrying its unique ownership label. Docker and
PostgreSQL must be available locally. The default output contains sanitized
results only. Use `--output` with a new file to preserve the result.

## Evidence boundaries

The recovery profile must be enabled with its explicit acknowledgement.
Scheduled-job exclusion is checked in the pinned source and the recovery
profile is used at startup. The rehearsal does not inspect the running
Spring bean inventory. Independent published artifact provenance, target
authorization, target deployment and target security evidence remain
separate gates. A passing local rehearsal does not authorize deployment.
