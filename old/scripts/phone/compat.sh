#!/usr/bin/env bash
# Makes the Compatibility test set of docs/spec/smoothness.md with ffmpeg and ImageMagick, in app/build/smoke/compat.
# --push also puts it on the phone, where SmokeActivity's part "compat" opens every file.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
export MSYS_NO_PATHCONV=1
OUT=app/build/smoke/compat; mkdir -p $OUT; PART=app/build/smoke/compat-part; mkdir -p $PART
ff() { ffmpeg -nostdin -v error -y "$@"; }
src() { echo "testsrc2=s=$1:r=$2:d=$3"; }
have() { [ -s "$OUT/$1" ]; }
x264=(-c:v libx264 -preset veryfast -pix_fmt yuv420p)
sound=(-f lavfi -i "sine=f=330:r=48000:d=10" -c:a aac -shortest)
put() { mv "$PART/$1" "$OUT/$1"; }

have 1-vfr.mp4 || { ff -f lavfi -i "$(src 1080x1920 30 10)" "${sound[@]}" \
  -vf "settb=1/90000,setpts='(N+0.35*mod(N*7\,3))*3000'" -fps_mode passthrough -enc_time_base 1/90000 "${x264[@]}" $PART/1-vfr.mp4; put 1-vfr.mp4; }
have 2-60fps.mp4 || { ff -f lavfi -i "$(src 1080x1920 60 10)" "${sound[@]}" "${x264[@]}" $PART/2-60fps.mp4; put 2-60fps.mp4; }
have 3-hevc10-hlg.mp4 || { ff -f lavfi -i "$(src 1080x1920 30 6)" "${sound[@]}" -c:v libx265 -preset veryfast -pix_fmt yuv420p10le -tag:v hvc1 \
  -color_primaries bt2020 -color_trc arib-std-b67 -colorspace bt2020nc \
  -x265-params "log-level=error:colorprim=bt2020:transfer=arib-std-b67:colormatrix=bt2020nc" $PART/3-hevc10-hlg.mp4; put 3-hevc10-hlg.mp4; }
have 4-rotated.mp4 || { ff -f lavfi -i "$(src 1920x1080 30 6)" "${sound[@]}" "${x264[@]}" $PART/upright.mp4
  ff -display_rotation 90 -i $PART/upright.mp4 -c copy $PART/4-rotated.mp4; rm $PART/upright.mp4; put 4-rotated.mp4; }
have 5-no-sound.mp4 || { ff -f lavfi -i "$(src 1080x1920 30 6)" "${x264[@]}" $PART/5-no-sound.mp4; put 5-no-sound.mp4; }
# Neither side a multiple of 16, as cut or downloaded videos often are.
have 6-odd-size.mp4 || { ff -f lavfi -i "$(src 854x482 30 6)" "${sound[@]}" "${x264[@]}" $PART/6-odd-size.mp4; put 6-odd-size.mp4; }
have 7-photo-48mp.jpg || { ff -f lavfi -i "$(src 8000x6000 1 1)" -frames:v 1 -q:v 4 $PART/7-photo-48mp.jpg; put 7-photo-48mp.jpg; }
have 8-one-hour.mp4 || { ff -f lavfi -i "$(src 1080x1920 30 10)" "${sound[@]}" "${x264[@]}" -b:v 400k -maxrate 500k -bufsize 500k -b:a 32k -g 30 $PART/ten.mp4
  ff -stream_loop 359 -i $PART/ten.mp4 -c copy -movflags +faststart $PART/8-one-hour.mp4; rm $PART/ten.mp4; put 8-one-hour.mp4; }
rmdir $PART 2>/dev/null || true
for f in $OUT/*; do printf '%s\t%s\n' "$(basename "$f")" "$(ffprobe -v error -select_streams v:0 \
  -show_entries stream=codec_name,pix_fmt,width,height,r_frame_rate,avg_frame_rate,color_transfer:format=duration:stream_side_data=rotation -of csv=p=0 "$f" | tr '\r\n' '  ')"; done

[ "${1:-}" = --push ] || exit 0
adb="${ANDROID_HOME:?set ANDROID_HOME}/platform-tools/adb"
REMOTE=/sdcard/Android/data/app.cosmos.editor.test/files/compat
"$adb" shell mkdir -p $REMOTE </dev/null
for f in $OUT/*; do "$adb" push "$f" "$REMOTE/" >/dev/null; done
