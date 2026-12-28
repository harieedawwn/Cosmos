#!/usr/bin/env bash
# Whether scripts may use the phone: connected, unlocked, the user's Cosmos not in front, and no finger or
# button on it for QUIET seconds (default 180). Prints why not and exits 1. Changes nothing on the phone.
set -uo pipefail
export MSYS_NO_PATHCONV=1
adb="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
no() { echo "not free: $1"; exit 1; }
[ "$("$adb" get-state 2>/dev/null)" = device ] || no "not connected"
state=$("$adb" shell 'dumpsys window policy; echo ==focus; dumpsys window | grep mCurrentFocus; echo ==input; dumpsys input' </dev/null | tr -d '\r')
[ -n "$state" ] || no "the phone did not answer"
awk '/KeyguardServiceDelegate/ {k=1} k && /showing=/ {print; exit}' <<<"$state" | grep -q 'showing=true' && no "locked"
grep -qE 'mCurrentFocus=.* app\.cosmos\.editor/' <<<"$state" && no "Cosmos is in front"
# Touches made by scripts have the device id -1; the screen and the buttons have their own.
last=$(sed -n '/^==input/,$p' <<<"$state" | grep -E '(Motion|Key)Event\(deviceId=[0-9]' | grep -oE 'age=[0-9]+' | cut -d= -f2 | sort -n | head -1)
[ -n "$last" ] && [ "$last" -lt $((${QUIET:-180} * 1000)) ] && no "touched $((last / 1000)) s ago"
echo "free${last:+, last touched $((last / 60000)) min ago}"
