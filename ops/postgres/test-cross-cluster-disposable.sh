#!/bin/sh
set -eu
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
      *pg_control_system*)
        case "$*" in
          *'-h database'*) echo 111 ;;
          *) [ "$CASE" = same_cluster ] && echo 111 || echo 222 ;;
        esac ;;
      *backup-schema-signature.sql*)
        case "$*" in *'-h database'*) echo structure ;; *) [ "$CASE" = schema_failure ] && echo changed || echo structure ;; esac ;;
      *pg_tables*) echo app_user ;;
      *) case "$*" in *'-h database'*) echo data ;; *) [ "$CASE" = data_failure ] && echo changed || echo data ;; esac ;;
    esac ;;
  mktemp) mkdir "$TEST_ROOT/scratch"; echo "$TEST_ROOT/scratch" ;;
  createdb) [ "$CASE" != create_failure ] ;;
  pg_dump)
    [ "$CASE" != dump_failure ] || exit 1
    for arg do case "$arg" in --file=*) : > "${arg#--file=}" ;; esac; done ;;
  pg_restore)
    case "$*" in *--list*) [ "$CASE" != archive_failure ] ;; *) [ "$CASE" != restore_failure ] ;; esac ;;
  dropdb) [ "$CASE" != cleanup_failure ] ;;
  *) exit 99 ;;
esac
MOCK
chmod +x "$root/bin/mock"
for command in psql mktemp createdb pg_dump pg_restore dropdb; do ln -s mock "$root/bin/$command"; done
project=makerverse-e2e-0123456789abcdef0123456789abcdef
for scenario in success invalid_project missing_flag same_cluster create_failure dump_failure archive_failure restore_failure data_failure schema_failure cleanup_failure; do
  export TEST_ROOT="$root" CASE="$scenario" MAKERVERSE_TEST_DISPOSABLE_DATABASES=true
  candidate=$project
  [ "$scenario" != invalid_project ] || candidate=production
  [ "$scenario" != missing_flag ] || MAKERVERSE_TEST_DISPOSABLE_DATABASES=false
  : > "$root/calls"
  if PATH="$root/bin:$PATH" /bin/sh "$script_dir/verify-cross-cluster-disposable.sh" "$candidate" > "$root/output" 2>&1; then
    [ "$scenario" = success ] || { echo "Unexpected success: $scenario" >&2; exit 1; }
  else
    [ "$scenario" != success ] || { echo 'Unexpected failure' >&2; cat "$root/output" >&2; exit 1; }
  fi
  case "$scenario" in
    invalid_project|missing_flag|same_cluster)
      if grep -Eq '^(createdb|dropdb|pg_dump|pg_restore)$' "$root/calls"; then echo "Mutation after rejection: $scenario" >&2; exit 1; fi ;;
    create_failure)
      if grep -q '^dropdb$' "$root/calls"; then echo 'Dropped uncreated database' >&2; exit 1; fi ;;
    *)
      [ "$(grep -c '^dropdb$' "$root/calls")" -eq 1 ] || { echo "Missing cleanup: $scenario" >&2; exit 1; } ;;
  esac
  [ ! -d "$root/scratch" ] || { echo "Scratch retained: $scenario" >&2; exit 1; }
done
echo 'Disposable cross-cluster failure-path tests passed (11 scenarios).'
