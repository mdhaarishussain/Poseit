#!/bin/bash
# First look: install an APK, walk to the camera, keep pictures and logs.
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH
APK=$1
OUT=$PWD/lab-out; mkdir -p "$OUT"
. tools/device-lab/boot.sh "$PWD/app/src/main/assets/pose_photos/stand_hand_on_hip.webp"
adb install -g "$APK" 2>&1 | tee "$OUT/install.txt"
adb logcat -c
adb shell am start -W -n com.poseit.app/.MainActivity | tee "$OUT/start.txt"
sleep 6
python3 tools/device-lab/walk.py "$OUT" || true
adb logcat -d > "$OUT/logcat.txt"
adb shell dumpsys media.camera > "$OUT/camera.txt"
PID=$(adb shell pidof com.poseit.app | tr -d '\r'); echo "app pid $PID"
grep -E "PoseDetector|FATAL|AndroidRuntime|flogger|CameraViewModel|PoseCamera|DEBUG   :" "$OUT/logcat.txt" | cut -c1-240 | head -60
