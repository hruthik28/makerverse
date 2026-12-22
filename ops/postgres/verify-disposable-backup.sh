#!/bin/sh
set -eu

# Called by the sanctioned runner inside its label-scoped disposable database container.
project=${1:?Disposable Compose project required}
[ "${MAKERVERSE_TEST_DISPOSABLE_DATABASES:-}" = true ] ||
  { echo "Disposable database flag required" >&2; exit 1; }
case "$project" in
  makerverse-e2e-*) ;;
  *) echo "Disposable project required" >&2; exit 1 ;;
esac
suffix=${project#makerverse-e2e-}
case "$suffix" in
  *[!0-9a-f]*|'') echo "Invalid disposable project identity" >&2; exit 1 ;;
esac
[ "${#suffix}" -eq 32 ] || { echo "Invalid disposable project identity" >&2; exit 1; }
[ "$(psql -U postgres -d makerverse -Atqc 'select current_database()')" = makerverse ] ||
  { echo "Unexpected source database" >&2; exit 1; }

restore_db="mv_restore_$suffix"
scratch=$(mktemp -d)
created=false
cleanup() {
  result=$?
  trap - EXIT
  if [ "$created" = true ]; then
    if ! dropdb -U postgres --if-exists "$restore_db"; then
      echo "Disposable restore database cleanup failed" >&2
      result=1
    fi
  fi
  if ! rm -f "$scratch/backup.dump" "$scratch/source-schema.txt" "$scratch/restored-schema.txt" "$scratch/source-observations.txt" "$scratch/restored-observations.txt"; then
    echo "Disposable dump cleanup failed" >&2
    result=1
  fi
  if ! rmdir "$scratch"; then
    echo "Disposable scratch directory cleanup failed" >&2
    result=1
  fi
  exit "$result"
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM

# Never overwrite an existing database.
createdb -U postgres "$restore_db"
created=true
pg_dump -U postgres -d makerverse --format=custom --file="$scratch/backup.dump"
backup_hash=$(sha256sum "$scratch/backup.dump")
pg_restore --list "$scratch/backup.dump" > /dev/null
pg_restore -U postgres -d "$restore_db" --exit-on-error "$scratch/backup.dump"
[ "$backup_hash" = "$(sha256sum "$scratch/backup.dump")" ] || { echo "Disposable backup integrity changed" >&2; exit 1; }
history_query="select installed_rank, version, checksum, success from public.flyway_schema_history order by installed_rank"
source_history=$(psql -U postgres -d makerverse -Atqc "$history_query")
restored_history=$(psql -U postgres -d "$restore_db" -Atqc "$history_query")
[ "$source_history" = "$restored_history" ] || { echo "Restored migration history differs" >&2; exit 1; }
tables=$(psql -U postgres -d makerverse -Atqc "select tablename from pg_tables where schemaname = 'public' order by tablename")
[ -n "$tables" ] || { echo "No source tables found" >&2; exit 1; }
for table in $tables; do
  case "$table" in *[!a-z0-9_]*|'') echo "Unexpected table name" >&2; exit 1 ;; esac
  query="select count(*), md5(coalesce(string_agg(md5(row_to_json(t)::text), '' order by md5(row_to_json(t)::text)), '')) from public.\"$table\" t"
  source_data=$(psql -U postgres -d makerverse -Atqc "$query")
  restored_data=$(psql -U postgres -d "$restore_db" -Atqc "$query")
  [ "$source_data" = "$restored_data" ] || { echo "Restored row count or digest differs for $table" >&2; exit 1; }
done
psql -U postgres -d makerverse -Atq -v ON_ERROR_STOP=1 -f /ops/postgres/backup-schema-signature.sql > "$scratch/source-schema.txt"
psql -U postgres -d "$restore_db" -Atq -v ON_ERROR_STOP=1 -f /ops/postgres/backup-schema-signature.sql > "$scratch/restored-schema.txt"
if ! cmp -s "$scratch/source-schema.txt" "$scratch/restored-schema.txt"; then
  echo "Restored schema or runtime privileges differ (object names and digests only)" >&2
  diff -u "$scratch/source-schema.txt" "$scratch/restored-schema.txt" >&2 || true
  exit 1
fi
echo "Disposable backup/restore verified for ordered migration history, public table data, schema and runtime privileges."
