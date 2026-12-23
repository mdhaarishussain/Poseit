#!/bin/bash
# source boot.sh <picture or video of the person>: starts the emulator with that picture as both cameras' view.
SCENE=$1
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
mkdir -p "$OUT"
case "$SCENE" in
  *.mp4) CAM="videofile:$SCENE"; [ -n "$FRONT" ] || FRONT=$CAM ;;
  *) python3 tools/device-lab/scene.py "$SCENE" /tmp/scene.png ${SCENE_ROTATE:-0}; CAM="imagefile:/tmp/scene.png" ;;
esac
nohup emulator -avd lab -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect \
  -camera-back "$CAM" -camera-front "${FRONT:-$CAM}" -cores 4 > "$OUT/emulator.log" 2>&1 &
adb wait-for-device
for i in $(seq 120); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 1.5; done
echo "booted after ${SECONDS}s, abis $(adb shell getprop ro.product.cpu.abilist)"
for s in window_animation_scale transition_animation_scale; do adb shell settings put global $s 0; done
adb shell settings put secure show_ime_with_hard_keyboard 0 2>/dev/null
adb shell svc power stayon true
