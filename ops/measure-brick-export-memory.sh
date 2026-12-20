#!/bin/sh
set -eu

# Linux-only local evidence. stdout is one JSON record on success.
fail() { printf '%s\n' "$1" >&2; exit 1; }
[ "$#" -eq 1 ] || { echo 'Usage: sh ops/measure-brick-export-memory.sh CSV|PDF' >&2; exit 2; }
format=$1
case "$format" in CSV|PDF) ;; *) echo 'Format must be CSV or PDF' >&2; exit 2 ;; esac
for tool in java mvn awk mktemp rm dirname setsid timeout; do
  command -v "$tool" >/dev/null 2>&1 || fail "Required tool unavailable: $tool"
done
timeout_seconds=${MAKERVERSE_MEASUREMENT_TIMEOUT_SECONDS:-180}
case "$timeout_seconds" in ''|*[!0-9]*|0*|????*) fail 'Measurement timeout must be 1–600 seconds' ;; esac
[ "$timeout_seconds" -le 600 ] || fail 'Measurement timeout must be 1–600 seconds'
[ -r /proc/self/status ] && [ -r /sys/fs/cgroup/memory.current ] &&
  [ -r /sys/fs/cgroup/memory.max ] || fail 'Linux procfs and cgroup v2 memory measurements required'
java_version=$(java -version 2>&1) || fail 'Java version check failed'
printf '%s\n' "$java_version" | awk '/version "21[."]/ { ok=1 } END { exit !ok }' ||
  fail 'JDK 21 required'
maven_version=$(mvn -version 2>&1) || fail 'Maven version check failed'
printf '%s\n' "$maven_version" | awk '/Java version: 21[., ]/ { ok=1 } END { exit !ok }' ||
  fail 'Maven must use JDK 21'
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$root/backend"
tmp=$(mktemp -d "${TMPDIR:-/tmp}/makerverse-measure.XXXXXXXX") || fail 'Cannot create measurement directory'
child=
cleanup() {
  if [ -n "$child" ]; then
    kill -TERM "-$child" 2>/dev/null || kill -TERM "$child" 2>/dev/null || :
    wait "$child" 2>/dev/null || :
  fi
  rm -rf -- "$tmp"
}
trap cleanup 0
trap 'exit 130' INT
trap 'exit 143' TERM
trap 'exit 129' HUP
setsid timeout --signal=TERM --kill-after=5 "$timeout_seconds" mvn -B -DforkCount=1 -DreuseForks=false \
  -DargLine=-XX:NativeMemoryTracking=summary -Dmakerverse.measure.native=true "-Dmakerverse.measure.format=$format" \
  '-Dtest=BrickExportAllocationEvidenceTest#sampleIsolatedJvmMemoryDuringConcurrentExports' test >"$tmp/maven.log" 2>&1 &
child=$!
if wait "$child"; then
  child=
else
  status=$?
  child=
  [ "$status" -ne 124 ] || fail 'Measurement workload timed out'
  fail 'Measurement workload failed; Maven output withheld to avoid disclosing configuration'
fi
awk -v format="$format" '
  function number(s) { return s ~ /^[0-9]+([.][0-9]+)?$/ }
  function hash(s,    i) { return length(s)==64 && s !~ /[^0-9a-f]/ }
  function fields(    i, pair) {
    for (i=1; i<=NF; i++) if (index($i,"=")) {
      split($i,pair,"="); value[pair[1]]=pair[2]
    }
  }
  function clear(    key) { for (key in value) delete value[key] }
  /Brick memory workload:/ {
    work++; fields()
    if (value["format"] != format || !number(value["sequentialBytes"]) ||
        !number(value["sequentialMs"]) || !number(value["concurrentMs"]) || !number(value["cpuNs"]) ||
        value["sequentialBytes"] <= 0 || value["sequentialMs"] <= 0 || value["concurrentMs"] <= 0 || value["cpuNs"] <= 0 ||
        !hash(value["artifactSha256"]) || !hash(value["catalogueSha256"])) bad=1
    bytes=value["sequentialBytes"]; ms=value["sequentialMs"]; concurrent=value["concurrentMs"]; cpu=value["cpuNs"]
    artifact=value["artifactSha256"]; catalogue=value["catalogueSha256"]; clear()
  }
  /Brick memory sample:/ {
    samples++; fields()
    if (value["format"] != format) bad=1
    split("rssBytes processHwmKiB heapUsedBytes nonHeapUsedBytes cgroupCurrentBytes cgroupLimitBytes", keys, " ")
    for (i=1; i<=6; i++) if (!number(value[keys[i]]) || value[keys[i]] <= 0) bad=1
    rss=value["rssBytes"]; hwm=value["processHwmKiB"]; heap=value["heapUsedBytes"]
    nonheap=value["nonHeapUsedBytes"]; current=value["cgroupCurrentBytes"]; limit=value["cgroupLimitBytes"]
    clear()
  }
  /Brick native memory snapshot:/ {
    native++
    if ($0 ~ /Total: reserved=[0-9]+KB, committed=[0-9]+KB/) nativeAvailable="true"
    else if ($0 ~ /Brick native memory snapshot: unavailable/) nativeAvailable="false"
    else bad=1
  }
  END {
    if (bad || work != 1 || samples != 1 || native != 1) exit 1
    printf "{\"schemaVersion\":2,\"format\":\"%s\",\"placements\":2000,\"sequentialBytes\":%s,\"sequentialMs\":%s,\"concurrentMs\":%s,\"processCpuNs\":%s,\"artifactSha256\":\"%s\",\"catalogueSha256\":\"%s\",\"correctnessVerified\":true,\"processPeakRssBytes\":%s,\"processHwmKiB\":%s,\"jvmHeapPeakUsedBytes\":%s,\"jvmNonHeapPeakUsedBytes\":%s,\"cgroupPeakCurrentBytes\":%s,\"cgroupLimitBytes\":%s,\"nativeSnapshotAvailable\":%s,\"workerAllocationBytes\":null}\n", format,bytes,ms,concurrent,cpu,artifact,catalogue,rss,hwm,heap,nonheap,current,limit,nativeAvailable
  }
' "$tmp/maven.log" || fail 'Required measurement missing or malformed'
