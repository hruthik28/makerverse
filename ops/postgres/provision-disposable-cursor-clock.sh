#!/bin/sh
set -eu
case "${MAKERVERSE_TEST_DISPOSABLE_DATABASES:-}" in true) ;; *) echo "Refusing cursor-clock provisioning outside disposable E2E mode." >&2; exit 2 ;; esac
case "${PGDATABASE:-}" in makerverse) ;; *) echo "Refusing cursor-clock provisioning for an unexpected database." >&2; exit 2 ;; esac
case "${PGUSER:-}" in makerverse_migrator) ;; *) echo "Refusing cursor-clock provisioning without the migration role." >&2; exit 2 ;; esac
case "${MAKERVERSE_E2E_PROJECT:-}" in makerverse-e2e-[0-9a-f][0-9a-f]*) ;; *) echo "Refusing cursor-clock provisioning without a unique E2E project identity." >&2; exit 2 ;; esac
case "${MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID:-}" in ????????-????-????-????-????????????) ;; *) echo "Invalid disposable clock lineage identifier." >&2; exit 2 ;; esac
case "${MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH:-}" in ????????-????-????-????-????????????) ;; *) echo "Invalid disposable clock epoch identifier." >&2; exit 2 ;; esac
psql -X -v ON_ERROR_STOP=1 \
  -v lineage="$MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID" \
  -v epoch="$MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH" \
  -v evidence="disposable-e2e:$MAKERVERSE_E2E_PROJECT" \
  -f /ops/postgres/provision-disposable-cursor-clock.sql
