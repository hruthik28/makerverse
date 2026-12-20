#!/bin/sh
set -eu
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" -v ON_ERROR_STOP=1 --single-transaction \
  -f /ops/postgres/reconcile-roles.sql
