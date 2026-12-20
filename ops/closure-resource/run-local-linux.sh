#!/bin/sh
set -eu
# Run inside a disposable Linux container with the repository mounted read-only at /source.
work=$(mktemp -d "${TMPDIR:-/tmp}/makerverse-local-resource.XXXXXXXX")
cleanup() {
  rm -rf -- "$work"
  [ ! -e "$work" ] || { echo 'Cleanup failed' >&2; exit 1; }
  echo 'Local resource workspace removed'
}
trap cleanup 0
trap 'exit 130' INT
trap 'exit 143' TERM HUP
mkdir -p "$work/backend" "$work/ops"
cp /source/backend/pom.xml "$work/backend/"
cp -R /source/backend/src "$work/backend/"
cp /source/ops/measure-brick-export-memory.sh /source/ops/measure-brick-export-memory.Tests.sh "$work/ops/"
cd "$work"
sh ops/measure-brick-export-memory.Tests.sh
repetitions=${1:-2}
case "$repetitions" in 2|3|4|5) ;; *) echo 'Repetitions must be 2 to 5' >&2; exit 2 ;; esac
repetition=1
while [ "$repetition" -le "$repetitions" ]; do
  for format in CSV PDF; do
    echo "Local repetition=$repetition format=$format"
    sh ops/measure-brick-export-memory.sh "$format"
  done
  repetition=$((repetition + 1))
done
