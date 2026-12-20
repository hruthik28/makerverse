#!/bin/sh
set -eu
script=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)/measure-brick-export-memory.sh
root=$(mktemp -d)
trap 'rm -rf -- "$root"' 0
trap 'exit 130' INT
trap 'exit 143' TERM HUP
mkdir -p "$root/ops" "$root/backend" "$root/bin" "$root/tmp"
cp "$script" "$root/ops/measure-brick-export-memory.sh"
cat > "$root/bin/java" <<'EOF'
#!/bin/sh
if [ "${MODE:-}" = oldjava ]; then echo 'openjdk version "17.0.1"' >&2
else echo 'openjdk version "21.0.1"' >&2; fi
EOF
cat > "$root/bin/mvn" <<'EOF'
#!/bin/sh
if [ "$1" = -version ]; then
  if [ "${MODE:-}" = oldmaven ]; then echo 'Java version: 17.0.1'
  else echo 'Java version: 21.0.1'; fi
  exit
fi
case "${MODE:-}" in
  fail) exit 1 ;;
  interrupt) printf '%s\n' "$$" > "$TMPDIR/started"; exec sleep 30 ;;
  hang) printf '%s\n' "$$" > "$TMPDIR/started"; exec sleep 30 ;;
  missing) echo 'Brick memory workload: format=CSV sequentialBytes=12 sequentialMs=1.000'; exit ;;
  malformed) echo 'Brick memory sample: format=CSV rssBytes=invalid'; exit ;;
esac
format=
for arg do case "$arg" in -Dmakerverse.measure.format=*) format=${arg#*=} ;; esac; done
hash=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef
if [ "${MODE:-}" = missingcpu ]; then cpu=; else cpu=123; fi
echo "Brick memory workload: format=$format sequentialBytes=12 sequentialMs=1.000 concurrentMs=2.000 cpuNs=$cpu artifactSha256=$hash catalogueSha256=$hash"
echo 'Brick native memory snapshot: Total: reserved=12KB, committed=10KB'
echo "Brick memory sample: format=$format pid=1 rssBytes=1024 processHwmKiB=2 heapUsedBytes=3 nonHeapUsedBytes=4 cgroupCurrentBytes=5 cgroupLimitBytes=6"
EOF
chmod +x "$root/bin/java" "$root/bin/mvn"
export PATH="$root/bin:$PATH" TMPDIR="$root/tmp"
run() { sh "$root/ops/measure-brick-export-memory.sh" "$@" > "$root/out" 2> "$root/err"; }
empty() {
  [ -z "$(find "$root/tmp" -mindepth 1 -maxdepth 1 ! -name started -print)" ] ||
    { echo 'Temporary files retained' >&2; exit 1; }
}
for format in CSV PDF; do
  MODE=ok; export MODE
  run "$format"
  awk -v f="$format" 'NR==1 && index($0, "\"format\":\"" f "\"") && /"workerAllocationBytes":null/ {ok=1} END {exit !ok || NR!=1}' "$root/out"
  empty
done
if run; then echo 'Accepted missing argument' >&2; exit 1; fi
if run 'CSV;bad'; then echo 'Accepted invalid format' >&2; exit 1; fi
for MODE in oldjava oldmaven fail missing malformed missingcpu; do
  export MODE
  if run CSV; then echo "Unexpected success: $MODE" >&2; exit 1; fi
  [ ! -s "$root/out" ] || { echo 'Unexpected output on failure' >&2; exit 1; }
  empty
done
mkdir "$root/tools"
for tool in java awk mktemp rm dirname setsid timeout; do
  ln -s "$(command -v "$tool")" "$root/tools/$tool"
done
if PATH="$root/tools" /bin/sh "$root/ops/measure-brick-export-memory.sh" CSV > "$root/out" 2> "$root/err"; then
  echo 'Accepted missing Maven' >&2; exit 1
fi
empty
for invalid_timeout in 0 601 9999 abc 01; do
  if MAKERVERSE_MEASUREMENT_TIMEOUT_SECONDS=$invalid_timeout run CSV; then
    echo 'Accepted invalid timeout' >&2; exit 1
  fi
  empty
done
MODE=hang; export MODE
if MAKERVERSE_MEASUREMENT_TIMEOUT_SECONDS=1 run CSV; then echo 'Timed-out workload succeeded' >&2; exit 1; fi
grep -q 'timed out' "$root/err" || { echo 'Missing timeout diagnostic' >&2; exit 1; }
workload_pid=$(cat "$TMPDIR/started")
if kill -0 "$workload_pid" 2>/dev/null; then echo 'Timed-out workload process remains' >&2; exit 1; fi
rm -f "$TMPDIR/started"
empty
MODE=interrupt; export MODE
sh "$root/ops/measure-brick-export-memory.sh" CSV > "$root/out" 2> "$root/err" &
pid=$!
i=0
while [ ! -s "$TMPDIR/started" ] && kill -0 "$pid" 2>/dev/null && [ "$i" -lt 100 ]; do
  sleep .1; i=$((i+1))
done
[ -s "$TMPDIR/started" ] || { kill "$pid" 2>/dev/null || :; echo 'Workload did not start' >&2; exit 1; }
kill -TERM "$pid"
if wait "$pid"; then echo 'Interrupted workload succeeded' >&2; exit 1; fi
workload_pid=$(cat "$TMPDIR/started")
if kill -0 "$workload_pid" 2>/dev/null; then
  echo 'Interrupted workload process remains' >&2; exit 1
fi
empty
echo 'Linux measurement script tests passed (success, inputs, dependencies, failure, missing metrics, interruption, cleanup)'
