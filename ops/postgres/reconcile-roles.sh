#!/bin/sh
set -eu

: "${PGHOST:?PGHOST is required}"
: "${PGUSER:?PGUSER is required}"
: "${PGPASSWORD:?PGPASSWORD is required}"
: "${PGDATABASE:?PGDATABASE is required}"
: "${MAKERVERSE_DATABASE_PASSWORD:?MAKERVERSE_DATABASE_PASSWORD is required}"
: "${MAKERVERSE_MIGRATION_DATABASE_PASSWORD:?MAKERVERSE_MIGRATION_DATABASE_PASSWORD is required}"

psql --host "$PGHOST" --username "$PGUSER" --dbname "$PGDATABASE" -v ON_ERROR_STOP=1 --single-transaction \
  -f /ops/postgres/reconcile-roles.sql
