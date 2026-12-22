#!/bin/sh
set -eu

# All commands below are substitutes. No database connection is made.
script_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
root=$(mktemp -d)
trap '/bin/rm -rf -- "$root"' EXIT
trap 'exit 1' HUP INT TERM
mkdir "$root/bin"
cat > "$root/bin/mock" <<'MOCK'
#!/bin/sh
set -eu
command=${0##*/}
echo "$command" >> "$TEST_ROOT/calls"
case "$command" in
  psql)
    case "$*" in
      *current_database*) [ "$CASE" = wrong_database ] && echo wrong || echo makerverse ;;
      *pg_tables*) echo app_user ;;
      *backup-schema-signature.sql*)
        case "$*" in *mv_restore_*) [ "$CASE" = schema_mismatch ] && echo 2 || echo 1 ;; *) echo 1 ;; esac ;;
      *flyway_schema_history*)
        case "$*" in *mv_restore_*) [ "$CASE" = history_mismatch ] && echo 2 || echo 1 ;; *) echo 1 ;; esac ;;
      *)
        case "$*" in *mv_restore_*) [ "$CASE" = count_mismatch ] && echo 2 || echo 1 ;; *) echo 1 ;; esac ;;
    esac ;;
  mktemp) mkdir "$TEST_ROOT/scratch"; echo "$TEST_ROOT/scratch" ;;
  createdb) [ "$CASE" != create_failure ] ;;
  pg_dump)
    [ "$CASE" != dump_failure ] || exit 1
    if [ "$CASE" = interrupted ]; then kill -TERM "$PPID"; exit 1; fi
    for arg do
      case "$arg" in --file=*) : > "${arg#--file=}" ;; esac
    done ;;
  pg_restore)
    case "$*" in
      *--list*) [ "$CASE" != archive_failure ] ;;
      *) [ "$CASE" != restore_failure ]
         if [ "$CASE" = integrity_failure ]; then
           for arg do case "$arg" in */backup.dump) echo changed >> "$arg" ;; esac; done
         fi ;;
    esac ;;
  dropdb) [ "$CASE" != drop_failure ] ;;
  rm)
    [ "$CASE" != dump_cleanup_failure ] || exit 1
    /bin/rm "$@" ;;
  *) exit 99 ;;
esac
MOCK
chmod +x "$root/bin/mock"
for command in psql mktemp createdb pg_dump pg_restore dropdb rm; do
  ln -s mock "$root/bin/$command"
done

project=makerverse-e2e-0123456789abcdef0123456789abcdef
for scenario in success create_failure dump_failure archive_failure restore_failure integrity_failure history_mismatch count_mismatch schema_mismatch drop_failure dump_cleanup_failure interrupted wrong_database invalid_project missing_flag; do
  export TEST_ROOT="$root" CASE="$scenario"
  export MAKERVERSE_TEST_DISPOSABLE_DATABASES=true
  [ "$scenario" != missing_flag ] || MAKERVERSE_TEST_DISPOSABLE_DATABASES=false
  : > "$root/calls"
  candidate=$project
  [ "$scenario" != invalid_project ] || candidate=makerverse-production
  if PATH="$root/bin:$PATH" /bin/sh "$script_dir/verify-disposable-backup.sh" "$candidate" > "$root/output" 2>&1; then
    [ "$scenario" = success ] || { echo "Unexpected success: $scenario" >&2; exit 1; }
  else
    [ "$scenario" != success ] || { echo "Unexpected failure: $scenario" >&2; cat "$root/output" >&2; exit 1; }
  fi
  case "$scenario" in
    success|dump_failure|archive_failure|restore_failure|integrity_failure|history_mismatch|count_mismatch|schema_mismatch|drop_failure|dump_cleanup_failure|interrupted)
      [ "$(grep -c '^dropdb$' "$root/calls")" -eq 1 ] ||
        { echo "Missing database cleanup: $scenario" >&2; exit 1; } ;;
    *)
      if grep -q '^dropdb$' "$root/calls"; then
        echo "Unexpected database cleanup: $scenario" >&2; exit 1
      fi ;;
  esac
  if { [ "$scenario" = invalid_project ] || [ "$scenario" = missing_flag ]; } && [ -s "$root/calls" ]; then
    echo "Rejected context invoked commands" >&2; exit 1
  fi
  case "$scenario" in
    history_mismatch) expected='Restored migration history differs' ;;
    count_mismatch) expected='Restored row count or digest differs for app_user' ;;
    schema_mismatch) expected='Restored schema or runtime privileges differ' ;;
    integrity_failure) expected='Disposable backup integrity changed' ;;
    drop_failure) expected='Disposable restore database cleanup failed' ;;
    dump_cleanup_failure) expected='Disposable dump cleanup failed' ;;
    wrong_database) expected='Unexpected source database' ;;
    invalid_project) expected='Disposable project required' ;;
    *) expected='' ;;
  esac
  if [ -n "$expected" ] && ! grep -Fq "$expected" "$root/output"; then
    echo "Wrong failure point: $scenario" >&2; cat "$root/output" >&2; exit 1
  fi
  case "$scenario" in
    create_failure)
      if grep -q '^pg_dump$' "$root/calls"; then
        echo "Dump attempted after creation failure" >&2; exit 1
      fi ;;
    dump_failure|interrupted)
      if grep -q '^pg_restore$' "$root/calls"; then
        echo "Restore attempted after dump failure" >&2; exit 1
      fi ;;
  esac
  if [ "$scenario" != drop_failure ] && [ "$scenario" != dump_cleanup_failure ] &&
     [ -d "$root/scratch" ]; then
    echo "Scratch directory retained: $scenario" >&2; exit 1
  fi
  /bin/rm -rf -- "$root/scratch"
done
echo "Disposable backup failure-path tests passed (15 scenarios)."
