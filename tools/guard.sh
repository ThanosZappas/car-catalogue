#!/usr/bin/env bash
# Run a heavy command (Gradle build, data pipeline) without risking the machine:
#  - CPU: pinned to all cores but one (or GUARD_CORES), at low priority (<= 75% on 4 cores)
#  - RAM: the whole process group is killed if available memory drops below GUARD_MIN_FREE_PCT
#    of total (default 12%, i.e. total usage never goes past ~90%)
#  - disk: stopped if free space on this filesystem drops below GUARD_MIN_DISK_MB (1.5 GB)
#  - non-JVM commands also get a hard virtual-memory cap (GUARD_VMEM_KB, default 3.5 GB)
# Usage: tools/guard.sh <command> [args...]
set -u
MIN_FREE_PCT=${GUARD_MIN_FREE_PCT:-12}
VMEM_KB=${GUARD_VMEM_KB:-3500000}
CORES=$(nproc)
USE=${GUARD_CORES:-$(( CORES > 1 ? CORES - 1 : 1 ))}   # cores the command may use
LAST=$(( USE - 1 ))
total_kb=$(awk '/MemTotal/ {print $2}' /proc/meminfo)
min_free_kb=$(( total_kb * MIN_FREE_PCT / 100 ))
MIN_DISK_MB=${GUARD_MIN_DISK_MB:-1500}   # stop if the disk gets this close to full

case "$1" in
  *gradlew*|*java*) limit="" ;;                 # JVM heaps are capped in gradle.properties instead
  *) limit="ulimit -v $VMEM_KB;" ;;
esac

setsid bash -c "$limit exec taskset -c 0-$LAST nice -n 15 \"\$@\"" _ "$@" &
pid=$!
peak=0
while kill -0 "$pid" 2>/dev/null; do
  avail=$(awk '/MemAvailable/ {print $2}' /proc/meminfo)
  used_pct=$(( 100 - avail * 100 / total_kb ))
  (( used_pct > peak )) && peak=$used_pct
  disk_mb=$(df -Pm . | awk 'NR==2 {print $4}')
  if (( disk_mb < MIN_DISK_MB )); then
    echo "guard: only ${disk_mb} MB disk left, stopping '$*'" >&2
    kill -TERM -- "-$pid" 2>/dev/null; sleep 3; kill -KILL -- "-$pid" 2>/dev/null
    wait "$pid" 2>/dev/null
    exit 137
  fi
  if (( avail < min_free_kb )); then
    echo "guard: only $((avail / 1024)) MB RAM left, stopping '$*' to protect the machine" >&2
    kill -TERM -- "-$pid" 2>/dev/null; sleep 3; kill -KILL -- "-$pid" 2>/dev/null
    wait "$pid" 2>/dev/null
    exit 137
  fi
  sleep 1
done
wait "$pid"; rc=$?
echo "guard: peak system RAM use ${peak}%" >&2
exit $rc
