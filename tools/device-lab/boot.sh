#!/bin/bash
# boot.sh <back camera scene> [front camera scene]: starts the emulator with those pictures or videos as what its
# cameras see. CORES=2 gives it two processor cores. Gives up after four minutes, or at once if the emulator ends.
. "$(dirname "$0")/env.sh"
OUT=${OUT:-$PWD/lab-out}; mkdir -p "$OUT" /tmp/scenes
# The scenes are upright. A phone's sensor lies on its side, so each is turned the way that sensor expects.
turned() { # turned <file> <transpose value for ffmpeg>
  local to; to=/tmp/scenes/$2-$(basename "$1")
  case "$1" in
    *.mp4) ffmpeg -y -loglevel error -i "$1" -vf "transpose=$2" -an -c:v libx264 -preset veryfast -crf 18 -g 15 -pix_fmt yuv420p "$to"; echo "videofile:$to" ;;
    *) ffmpeg -y -loglevel error -i "$1" -vf "transpose=$2" "$to"; echo "imagefile:$to" ;;
  esac
}
BACK=$(turned "$1" "${BACK_TURN:-2}"); FRONT=$(turned "${2:-$1}" "${FRONT_TURN:-1}")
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
a shell settings put secure show_ime_with_hard_keyboard 0
a shell svc power stayon true
a shell wm dismiss-keyguard
exit 0
