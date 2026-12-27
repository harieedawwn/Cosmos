#!/usr/bin/env bash
# P02 in one command: installs the benchmark APK (one tap on the phone), measures everything once,
# with traces of the slow moments, opens the compatibility set, and writes docs/perf/p02.md and docs/perf/compat.md.
# A step that has its numbers is not run again; --fresh starts over. --table only writes the tables.
# --switches NAME measures instead that switch of PreviewTuning off and on, and writes docs/perf/switches.md
# (--switches NAME --table, --switches NAME --fresh). One tap.
# Drives Cosmos Test only, and only while scripts/phone/free.sh says the phone is free: it stops when somebody
# takes the phone, throws away the step they were in the way of, and goes on from there when run again.
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 2
export MSYS_NO_PATHCONV=1
APK=${APK:-app/build/outputs/apk/benchmark/app-benchmark.apk}
RUNS=app/build/smoke/p02; kind=; switch=
if [ "${1:-}" = --switches ]; then
  switch=${2:-}; RUNS=app/build/smoke/switches; kind="--switches $switch"
  grep -qE "^ +$switch,$" core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/PreviewTuning.kt && [ -n "$switch" ] ||
    { echo "PreviewTuning.Switch has no \"$switch\""; exit 2; }
  shift 2
fi
adb="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
py=$(command -v python || command -v python3)
table() { "$py" scripts/phone/p02.py $RUNS $kind; }
[ "${1:-}" = --table ] && { table; exit; }
[ "${1:-}" = --fresh ] && rm -rf $RUNS
mkdir -p $RUNS
[ "$("$adb" get-state 2>/dev/null)" = device ] || { echo "no phone connected"; exit 1; }
[ -s "$APK" ] || { echo "no APK: ./gradlew :app:assembleBenchmark"; exit 1; }
sum=$(sha256sum "$APK" | cut -c1-16)
if [ "$(cat $RUNS/apk 2>/dev/null)" != "$sum" ]; then
  [ -e $RUNS/apk ] && { echo "another APK than the numbers in $RUNS were taken with: run with --fresh"; exit 1; }
  echo "tap Install on the phone"
  "$adb" install -r -t "$APK" || exit 1
  echo "$sum" >$RUNS/apk
  # Right after an install the phone is busy with it: the same app measured a third slower.
  sleep 120
fi

step() {  # name, parts, [until this row, with a trace], [switches that are on]
  local name=$1 parts=$2 until=${3:-} tune=${4:-}
  grep -q $'^end\tok' "$RUNS/$name.tsv" 2>/dev/null && { echo "have $name"; return; }
  scripts/phone/free.sh || { echo "stopped before $name: run again when the phone is free"; table >/dev/null; exit 3; }
  local began=$SECONDS
  echo "== $name: ${parts:-everything}, ${tune:-nothing} switched on"
  local args=(--no-report --tune "$tune"); [ -n "$parts" ] && args+=(--parts "$parts")
  [ -n "$until" ] && args+=(--trace "$RUNS/$name.trace" --trace-until "$until")
  rm -f app/build/smoke/smoke.tsv
  scripts/phone/smoke.sh "${args[@]}" >"$RUNS/$name.log" 2>&1 || { echo "$name failed:"; tail -3 "$RUNS/$name.log"; }
  # Seconds since the step began: a touch in that time spoiled it.
  if ! QUIET=$((SECONDS - began)) scripts/phone/free.sh; then
    "$adb" shell am force-stop app.cosmos.editor.test </dev/null; rm -f "$RUNS/$name.trace"
    echo "$name thrown away: run again when the phone is free"; exit 3
  fi
  [ -f app/build/smoke/smoke.tsv ] || { echo "$name measured nothing: $RUNS/$name.log"; exit 1; }
  cp app/build/smoke/smoke.tsv "$RUNS/$name.tsv"
  [ -f app/build/smoke/device.tsv ] && cp app/build/smoke/device.tsv "$RUNS/device.tsv"
  # The commit the APK was built from, not the one checked out now.
  [ -f "$APK.commit" ] && [ -f "$RUNS/device.tsv" ] && sed -i "s/^commit\t.*/commit\t$(cat "$APK.commit")/" "$RUNS/device.tsv"
  [ -f "$RUNS/$name.trace" ] && "$py" scripts/phone/trace.py "$RUNS/$name.trace" >"$RUNS/$name-trace.md"
  sleep 20   # the phone cools a little, the same before each step
}

if [ -n "$kind" ]; then
  # Off and on in turns: a switch has to beat both times without it, the phone varies that much.
  step off scrub1,scrub3
  step on scrub1,scrub3 "" "$switch"
  step off-again scrub1,scrub3
  step on-again scrub1,scrub3 "" "$switch"
  table; exit
fi

# before.tsv holds the numbers from before P02; it is measured once and kept in docs/perf.
cp docs/perf/p02-before.tsv $RUNS/before.tsv
step after ""
step after-import-trace first first10s_fps
step after-open-trace open open_ms
step after-scrub-trace scrub3 scrub_3layers_longest_gap_ms
scripts/phone/compat.sh --push >/dev/null && step compat compat
table
