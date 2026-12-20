#!/bin/sh
set -eu
# Invoked only in the label-verified recovery-db service by the sanctioned runner.
project=${1:?Disposable project required}
suffix=${project#makerverse-e2e-}
case "$project" in makerverse-e2e-*) ;; *) exit 1 ;; esac
case "$suffix" in *[!0-9a-f]*|'') exit 1 ;; esac
[ "${#suffix}" -eq 32 ] || exit 1
[ "${MAKERVERSE_TEST_DISPOSABLE_DATABASES:-}" = true ] || exit 1
source_id=$(psql -h database -U postgres -d makerverse -Atqc 'select system_identifier from pg_control_system()')
target_id=$(psql -h 127.0.0.1 -U postgres -d makerverse -Atqc 'select system_identifier from pg_control_system()')
[ -n "$source_id" ] && [ -n "$target_id" ] && [ "$source_id" != "$target_id" ] ||
  { echo 'Distinct disposable clusters required' >&2; exit 1; }
db="mv_cross_$suffix"
scratch=$(mktemp -d)
created=false
cleanup() {
  result=$?
  trap - EXIT
  if [ "$created" = true ]; then
    dropdb -h 127.0.0.1 -U postgres --if-exists "$db" || { echo 'Restore database cleanup failed' >&2; result=1; }
  fi
  rm -f "$scratch/backup.dump" "$scratch/source.txt" "$scratch/target.txt" "$scratch/source-observations.txt" "$scratch/target-observations.txt" || result=1
  rmdir "$scratch" || result=1
  exit "$result"
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM
createdb -h 127.0.0.1 -U postgres "$db"
created=true
pg_dump -h database -U postgres -d makerverse --format=custom --file="$scratch/backup.dump"
hash=$(sha256sum "$scratch/backup.dump")
pg_restore --list "$scratch/backup.dump" > /dev/null
pg_restore -h 127.0.0.1 -U postgres -d "$db" --exit-on-error "$scratch/backup.dump"
[ "$hash" = "$(sha256sum "$scratch/backup.dump")" ] || { echo 'Archive integrity mismatch' >&2; exit 1; }
tables=$(psql -h database -U postgres -d makerverse -Atqc "select tablename from pg_tables where schemaname = 'public' order by tablename")
[ -n "$tables" ] || exit 1
for table in $tables; do
  case "$table" in *[!a-z0-9_]*|'') exit 1 ;; esac
  query="select count(*), md5(coalesce(string_agg(md5(row_to_json(t)::text), '' order by md5(row_to_json(t)::text)), '')) from public.\"$table\" t"
  source=$(psql -h database -U postgres -d makerverse -Atqc "$query")
  target=$(psql -h 127.0.0.1 -U postgres -d "$db" -Atqc "$query")
  [ "$source" = "$target" ] || { echo 'Restored table data mismatch' >&2; exit 1; }
done
psql -h database -U postgres -d makerverse -Atq -v ON_ERROR_STOP=1 -f /ops/postgres/backup-schema-signature.sql > "$scratch/source.txt"
psql -h 127.0.0.1 -U postgres -d "$db" -Atq -v ON_ERROR_STOP=1 -f /ops/postgres/backup-schema-signature.sql > "$scratch/target.txt"
if ! cmp -s "$scratch/source.txt" "$scratch/target.txt"; then
  echo 'Restored structure or privileges differ' >&2
  diff -u "$scratch/source.txt" "$scratch/target.txt" >&2 || true
  exit 1
fi
echo 'Disposable cross-cluster restore verified for data, structure and effective application privileges.'
