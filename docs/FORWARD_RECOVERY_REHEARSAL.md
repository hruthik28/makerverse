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
PostgreSQL is pinned to the repository's approved image digest and is never
pulled by the rehearsal.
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

PostgreSQL accepts trusted administration over its private Unix socket.
TCP requires SCRAM and is tested without credentials and with the application
password against privileged roles. The administrator has a separate random
password, supplied through the Docker process environment. The migration
and application group roles cannot log in. The application login is checked
over TCP. No administrator password is passed to the application container.

The rehearsal fingerprints pre-existing project, revision, Book and Brick
rows before and after the exercise, excluding only the synthetic projects.
It revalidates foreign keys. A snapshot with no pre-existing projects cannot
demonstrate reading a pre-existing user project.

Normal completion and handled failures remove the owned containers and
verify their absence. A forced process kill or unavailable Docker daemon
can prevent cleanup. The unique `makerverse.forward-recovery` label identifies
resources for subsequent inspection. Confirm ownership before removal.

## Evidence boundaries

The recovery profile must be enabled with its explicit acknowledgement.
Scheduled-job exclusion is checked in the pinned source and the recovery
profile is used at startup. The rehearsal does not inspect the running
Spring bean inventory. Independent published artifact provenance, target
authorization, target deployment and target security evidence remain
separate gates. A passing local rehearsal does not authorize deployment.

The earlier `forward-recovery-clean.json` and
`forward-recovery-populated.json` reports used a TCP-trust configuration.
They are historical and superseded by the `*-scram.json` reports, which
exercise the restricted authentication boundary.
