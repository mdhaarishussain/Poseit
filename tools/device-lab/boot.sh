#!/bin/bash
# boot.sh <back camera scene> [front camera scene]: starts the emulator with those pictures or videos as what its
# cameras see. CORES sets its processor cores (4). Gives up after four minutes, or at once if the emulator ends.
. "$(dirname "$0")/env.sh"
OUT=${OUT:-$PWD/lab-out}; mkdir -p "$OUT" /tmp/scenes
# A phone held upright sees the left 9/16 of a 4:3 landscape picture (measured with emulator 37), upright and, on the
# front, mirrored. So the 3:4 scene goes there and the rest is wall that nobody sees.
scene() { # scene <file, or a name the emulator knows such as "virtualscene">
  local to; [ -f "$1" ] || { echo "$1"; return; }
  to=/tmp/scenes/$(basename "$1")
  ffmpeg -y -loglevel error -i "$1" -vf "scale=720:960,pad=1280:960:0:0:color=0xC4BCB0" -crf 20 -preset veryfast "$to"
  case "$to" in *.mp4) echo "videofile:$to" ;; *) echo "imagefile:$to" ;; esac
}
BACK=$(scene "$1"); FRONT=$(scene "${2:-$1}")
echo "cameras: $BACK, $FRONT"
nohup emulator -avd lab -no-window -no-audio -no-boot-anim -no-snapshot -gpu "${GPU:-swiftshader_indirect}" \
  -camera-back "$BACK" -camera-front "$FRONT" -cores "${CORES:-4}" > "$OUT/emulator.log" 2>&1 &
EMU=$!
for i in $(seq 120); do
  kill -0 $EMU 2>/dev/null || { echo "The emulator ended:"; tail -20 "$OUT/emulator.log"; exit 1; }
  [ "$(T=5 a shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
  [ "$i" = 120 ] && { echo "No boot within four minutes:"; tail -20 "$OUT/emulator.log"; exit 1; }
  sleep 2
done
echo "booted after ${SECONDS} s, $(a shell getprop ro.product.cpu.abilist | tr -d '\r')"
for s in window_animation_scale transition_animation_scale; do a shell settings put global $s 0; done
a shell settings put secure show_ime_with_hard_keyboard 1
a shell svc power stayon true
a shell locksettings set-disabled true > /dev/null 2>&1  # its lock screen crashes Android 8's system bar
a shell wm dismiss-keyguard
exit 0
