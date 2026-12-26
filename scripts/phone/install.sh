#!/usr/bin/env bash
# Puts the user's Cosmos and Cosmos Test on the phone (the phone asks for a tap for each).
#   scripts/phone/install.sh [test|daily]     only that one
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 2
export MSYS_NO_PATHCONV=1
adb="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
out=app/build/outputs/apk
test=$out/benchmark/app-benchmark.apk; daily=$out/daily/app-daily.apk
case "${1:-both}" in
  test) apks=("$test") ;;
  daily) apks=("$daily") ;;
  both) apks=("$test" "$daily") ;;
  *) echo "usage: scripts/phone/install.sh [test|daily]"; exit 2 ;;
esac
for apk in "${apks[@]}"; do [ -s "$apk" ] || { echo "no $apk: ./gradlew :app:assembleDaily :app:assembleBenchmark"; exit 1; }; done
# One after the other: the OPPO shows no question for install-multi-package and waits forever.
for apk in "${apks[@]}"; do
  echo "tap Install on the phone: $(basename "$apk")"
  timeout "${TAP_TIMEOUT:-600}" "$adb" install -r -t "$apk" || { echo "not installed: $apk"; exit 1; }
done
# Compiled by its baseline profile, as a store install is.
case "${1:-both}" in test) ;; *) "$adb" shell cmd package compile -f -m speed-profile app.cosmos.editor </dev/null ;; esac
