#!/bin/sh
set -eu

: "${PGHOST:?PGHOST is required}"
: "${PGUSER:?PGUSER is required}"
: "${PGPASSWORD:?PGPASSWORD is required}"
: "${PGDATABASE:?PGDATABASE is required}"

psql --host "$PGHOST" --username "$PGUSER" --dbname "$PGDATABASE" -v ON_ERROR_STOP=1 \
  -f /ops/postgres/verify-migrations.sql
