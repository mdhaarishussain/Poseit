#!/bin/bash
# First look: install an APK, walk to the camera by blind taps, keep pictures and logs.
set -x
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
APK=$1
OUT=$PWD/lab-out; mkdir -p "$OUT"
PHOTOS=$PWD/app/src/main/assets/pose_photos
echo "$PHOTOS/stand_hand_on_hip.webp" > /tmp/feed.txt
if [ -e /dev/video10 ]; then
  python3 tools/device-lab/feeder.py /dev/video10 /tmp/feed.txt > "$OUT/feeder.log" 2>&1 &
  sleep 2; v4l2-ctl --list-devices > "$OUT/v4l2.txt" 2>&1; v4l2-ctl -d /dev/video10 --all >> "$OUT/v4l2.txt" 2>&1
fi
emulator -avd lab -webcam-list > "$OUT/webcams.txt" 2>&1
CAM=$(grep -o "webcam[0-9]*" "$OUT/webcams.txt" | head -1); CAM=${CAM:-virtualscene}
nohup emulator -avd lab -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -camera-back $CAM -camera-front emulated -memory 4096 -cores 4 > "$OUT/emulator.log" 2>&1 &
adb wait-for-device; for i in $(seq 90); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
adb shell getprop ro.product.cpu.abilist
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0
adb install -g "$APK" 2>&1 | tee "$OUT/install.txt"
adb logcat -c
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
adb shell am start -W -n com.poseit.app/.MainActivity | tee "$OUT/start.txt"
sleep 8; shot 01-launch
python3 tools/device-lab/walk.py "$OUT" || true
adb logcat -d > "$OUT/logcat.txt"
adb shell dumpsys media.camera > "$OUT/camera.txt"
grep -E "poseit|PoseDetector|mediapipe|AndroidRuntime|CameraX" "$OUT/logcat.txt" | tail -80
