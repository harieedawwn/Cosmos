#!/usr/bin/env bash
# Tests Cosmos on the connected phone by itself, prints a table of what it measured and writes it to
# docs/perf/<phone>-<date>.md. Nobody touches the screen; it takes 6 to 10 minutes.
#
#   ./gradlew installBenchmark      (the phone asks for a tap)
#   scripts/phone/smoke.sh [--note "before"] [--no-report]
#   scripts/phone/smoke.sh --parts scrub1,play [--trace FILE]    (only those parts, in a minute or two)
#
# It makes its own videos and never reads the user's. SmokeActivity (app/src/smoke, debug and
# benchmark builds only) imports them, builds the projects, drags, plays, edits and exports.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
export MSYS_NO_PATHCONV=1   # Git Bash would turn /sdcard into a Windows path
APP=app.cosmos.editor.test
REMOTE=/sdcard/Android/data/$APP/files
WORK=app/build/smoke
SECONDS_LONG=43
note=""; report=yes; parts=""; tune=""; trace=""; until=""
while [ $# -gt 0 ]; do case "$1" in
  --note) note=$2; shift 2 ;;
  --no-report) report=no; shift ;;
  --parts) parts=$2; report=no; shift 2 ;;   # see SmokeRun.run; "first" imports afresh
  --tune) tune=$2; report=no; shift 2 ;;     # switches of PreviewTuning, for comparing
  --trace-until) until=$2; shift 2 ;;        # the trace ends when this row is there
  --trace) trace=$2; shift 2 ;;              # a system trace as text, for scripts/phone/trace.py
  *) echo "usage: scripts/phone/smoke.sh [--note TEXT] [--no-report]"; exit 2 ;;
esac; done

adb="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
py=$(command -v python || command -v python3)
[ "$("$adb" get-state 2>/dev/null)" = device ] || { echo "no phone connected"; exit 1; }
"$adb" shell pm path $APP </dev/null >/dev/null || { echo "Cosmos is not installed: ./gradlew installBenchmark"; exit 1; }
mkdir -p $WORK

make_clip() {  # number, hue: 1080x1920, 30 fps, about 17 Mbps with stereo sound, as a phone films
  [ -s "$WORK/clip$1.mp4" ] && return
  if command -v ffmpeg >/dev/null; then
    ffmpeg -nostdin -v error -y -f lavfi -i "testsrc2=s=1080x1920:r=30:d=$SECONDS_LONG" \
      -f lavfi -i "sine=f=$((220 * $1)):r=48000:d=$SECONDS_LONG" \
      -vf "hue=h=$2,noise=alls=14:allf=t" -c:v libx264 -preset veryfast -profile:v high -bf 0 -g 30 \
      -b:v 17M -maxrate 20M -bufsize 20M -pix_fmt yuv420p -c:a aac -ac 2 -b:a 128k \
      -movflags +faststart "$WORK/part$1.mp4"
    mv "$WORK/part$1.mp4" "$WORK/clip$1.mp4"
  else  # no ffmpeg here: the phone films its own screen, without sound
    "$adb" shell screenrecord --bit-rate 17000000 --time-limit $SECONDS_LONG "$REMOTE/clip$1.mp4" </dev/null
  fi
}
"$adb" shell "mkdir -p $REMOTE; rm -f $REMOTE/smoke.tsv $REMOTE/export.mp4"
for n in 1 2 3; do make_clip $n $((n * 100)); done
for n in 1 2 3; do
  [ -s "$WORK/clip$n.mp4" ] || continue
  there=$("$adb" shell "stat -c %s $REMOTE/clip$n.mp4 2>/dev/null" </dev/null | tr -d '\r') || true   # not there yet
  [ "$there" = "$(stat -c %s "$WORK/clip$n.mp4")" ] || "$adb" push "$WORK/clip$n.mp4" "$REMOTE/" >/dev/null
done

rm -f $WORK/smoke.tsv $WORK/export.mp4
"$adb" shell input keyevent KEYCODE_WAKEUP </dev/null || true
"$adb" shell am force-stop $APP </dev/null
# Compiled by its baseline profile, as a store install is; adb leaves the app to run uncompiled.
"$adb" shell cmd package compile -f -m speed-profile $APP </dev/null | grep -q Success || { echo "the phone could not compile Cosmos"; exit 1; }
if [ -n "$trace" ]; then
  "$adb" shell "atrace --async_start -c -b 65536 -a $APP sched freq gfx view video am >/dev/null 2>&1" </dev/null
fi
"$adb" shell am start -W -n $APP/tech.idct.clipra.smoke.SmokeActivity --es parts "'$parts'" --es tune "'$tune'" </dev/null | grep -iE "error|exception" && exit 1
started=$SECONDS
stop_trace() { "$adb" exec-out atrace --async_stop </dev/null >"$trace"; until=""; traced=yes; }
traced=no
while ! "$adb" shell "grep -q '^end' $REMOTE/smoke.tsv 2>/dev/null" </dev/null; do
  sleep 5
  if [ -n "$trace" ] && [ -n "$until" ] && "$adb" shell "grep -q '^$until' $REMOTE/smoke.tsv 2>/dev/null" </dev/null; then
    stop_trace
  fi
  if ! "$adb" shell pidof $APP </dev/null >/dev/null; then
    "$adb" shell "grep -q '^end' $REMOTE/smoke.tsv" </dev/null || { echo "Cosmos stopped"; "$adb" logcat -d -b crash -t 40; exit 1; }
  fi
  [ $((SECONDS - started)) -lt 2400 ] || { echo "no result after 40 minutes"; exit 1; }
done
[ -z "$trace" ] || [ $traced = yes ] || stop_trace
"$adb" pull "$REMOTE/smoke.tsv" $WORK/smoke.tsv >/dev/null
if "$adb" pull "$REMOTE/export.mp4" $WORK/export.mp4 >/dev/null 2>&1 && command -v ffmpeg >/dev/null; then
  # Decodes every frame and sound of the export here too.
  if errors=$(ffmpeg -nostdin -v error -i $WORK/export.mp4 -f null - 2>&1) && [ -z "$errors" ]; then
    printf 'export_decoded\tyes\n' >>$WORK/smoke.tsv
  else
    printf 'export_decoded\tno: %s\n' "$(echo "$errors" | head -1)" >>$WORK/smoke.tsv
  fi
fi
if [ -n "$parts" ]; then cat $WORK/smoke.tsv; exit 0; fi
"$adb" shell "rm -f $REMOTE/smoke.tsv $REMOTE/export.mp4 $REMOTE/clip*.mp4"

{
  for p in ro.product.model ro.product.brand ro.soc.model ro.build.version.release; do
    printf '%s\t%s\n' "$p" "$("$adb" shell getprop $p </dev/null | tr -d '\r')"
  done
  printf 'ram_kb\t%s\n' "$("$adb" shell cat /proc/meminfo </dev/null | tr -d '\r' | awk '/MemTotal/ {print $2}')"
  printf 'size\t%s\n' "$("$adb" shell wm size </dev/null | tr -d '\r' | awk 'NR==1 {print $NF}')"
  printf 'battery\t%s\n' "$("$adb" shell dumpsys battery </dev/null | tr -d '\r' | awk '/ level:/ {l=$2} /temperature:/ {t=$2/10} END {print l "%, " t " °C"}')"
  printf 'commit\t%s\n' "$(git rev-parse --short HEAD)$(git diff --quiet HEAD -- || echo ' + local changes')"
  printf 'debuggable\t%s\n' "$("$adb" shell dumpsys package $APP </dev/null | grep -qE 'flags=.*DEBUGGABLE' && echo yes || echo no)"
} >$WORK/device.tsv
"$py" scripts/phone/report.py $WORK/smoke.tsv $WORK/device.tsv "$note" $report
