#!/usr/bin/env bash
# Starts the Android emulator Cosmos is tried on when the phone is busy, and waits until it is up.
#   scripts/emulator/start.sh            prints its serial; made the first time (API 35, 2 GB, 360 x 800 dp)
#   scripts/emulator/start.sh --window   with a window to look at
#   scripts/emulator/start.sh --stop
# Needs `sdkmanager emulator "system-images;android-35;default;x86_64"` and virtualisation.
# Never judge smoothness here: it has no phone's decoder or graphics chip.
set -uo pipefail
export MSYS_NO_PATHCONV=1
sdk="${ANDROID_HOME:?set ANDROID_HOME}"; adb="$sdk/platform-tools/adb"
name=cosmos35; port=5560; serial=emulator-$port
image="system-images;android-35;default;x86_64"
up() { [ "$("$adb" -s $serial shell getprop sys.boot_completed 2>/dev/null </dev/null | tr -d '\r')" = 1 ]; }

if [ "${1:-}" = --stop ]; then "$adb" -s $serial emu kill; exit; fi
if up; then echo $serial; exit 0; fi
home="${ANDROID_AVD_HOME:-$HOME/.android/avd}"
if [ ! -d "$home/$name.avd" ]; then
  tool="$sdk/cmdline-tools/latest/bin/avdmanager"; [ -f "$tool.bat" ] && tool="$tool.bat"
  echo no | "$tool" create avd -n $name -k "$image" >/dev/null || exit 1
  cat >>"$home/$name.avd/config.ini" <<INI
hw.ramSize=2048
hw.cpu.ncore=4
hw.lcd.width=720
hw.lcd.height=1600
hw.lcd.density=320
hw.keyboard=yes
hw.gpu.enabled=yes
disk.dataPartition.size=4G
INI
fi
window=-no-window; [ "${1:-}" = --window ] && window=
log="${TMPDIR:-/tmp}/cosmos-emulator.log"
nohup "$sdk/emulator/emulator" -avd $name -port $port -memory 2048 $window -no-audio -no-boot-anim \
  -no-snapshot-save -gpu "${EMULATOR_GPU:-host}" >"$log" 2>&1 </dev/null &
for _ in $(seq 90); do
  up && { "$adb" -s $serial shell settings put global window_animation_scale 0 </dev/null; echo $serial; exit 0; }
  kill -0 $! 2>/dev/null || { echo "the emulator stopped:"; tail -5 "$log"; exit 1; }
  sleep 2
done
echo "not up after 3 minutes, log: $log"; exit 1
