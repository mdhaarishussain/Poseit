#!/bin/bash
# run.sh <scenario> <apk>: boots the phone if it isn't running, installs the app, walks through a scenario of walk.py
# and collects pictures, logs and errors in $OUT (default lab-out). Returns 1 when a step failed.
#
#   main      everything once: intro, search, pose page, camera, automatic photo, photos, own poses, settings
#   screens   main without the camera, for an Android whose emulated camera ends the emulator
#   denied    camera permission refused twice, then allowed in the phone's settings
#   long      three minutes in the camera on a slowed-down phone: memory, processor, frame times
#   small     720 x 1280, text at 130 %, dark
#   shipped   the APK as people get it (ARM code, translated): starts, camera, body tracking created, a photo
#   released  version 1.2.0 through its own screens, for comparison
#   upgrade   $BEFORE_APK (version 1.2.0) first: intro, favourites, own poses, settings, photos; then <apk> installed over
#             it: is all of that still there?
#   upgrade-photo   the same for a pose made from a photo, which takes a 1.2.0 whose body tracking works (upgrade.py)
#
# TRANSLATED=1 gives body tracking more time, for the ARM APK on a phone that translates it.
# SLOW=1 slows the phone's processor down to about a Galaxy M32 5G (slow.sh). STAY is how many seconds `long` and
# `released` measure in the camera. GitHub's machines differ a lot, so compare two versions in one run on one machine. BACK_SCENE and FRONT_SCENE choose
# what the cameras see. By hand on a Linux machine with KVM: setup.sh 33 && run.sh main app-release.apk
SCENARIO=$1; APK=$2
. "$(dirname "$0")/env.sh"
export OUT=${OUT:-$PWD/lab-out}; mkdir -p "$OUT"
if [ "$(T=5 a shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != 1 ]; then
  bash "$LAB/boot.sh" "${BACK_SCENE:-$LAB/scenes/hand_on_hip.mp4}" "${FRONT_SCENE:-$LAB/scenes/selfie_peace.mp4}" || exit 2
fi
a uninstall $PACKAGE > /dev/null 2>&1
export NEW_APK=$APK  # upgrade.py installs it over the one before
[ -f "$(dirname "$APK")/signatures.txt" ] && cp "$(dirname "$APK")/signatures.txt" "$OUT/"
T=180 a install "${BEFORE_APK:-$APK}" 2>&1 | tail -3 | tee "$OUT/install.txt"
grep -q Success "$OUT/install.txt" || { echo "::error::The app could not be installed"; exit 2; }
a logcat -G 8M; a logcat -c
adb logcat -v threadtime > "$OUT/logcat.txt" 2>/dev/null &
LOG=$!
[ "$SLOW" = 1 ] && { bash "$LAB/slow.sh" on || echo "The processor could not be slowed down"; }
timeout "${LIMIT:-900}" python3 "$LAB/walk.py" "$SCENARIO" "$OUT"; RESULT=$?
[ $RESULT = 124 ] && echo "::error::$SCENARIO took longer than ${LIMIT:-900} s"
T=20 a shell dumpsys media.camera > "$OUT/camera.txt"
kill $LOG 2>/dev/null
python3 "$LAB/errors.py" "$OUT" | tee "$OUT/errors.txt"
[ -s "$OUT/errors.txt" ] && { printf '\nErrors in the log:\n\n```\n'; head -c 6000 "$OUT/errors.txt"; printf '```\n'; } >> "$OUT/summary.md"
cat "$OUT/summary.md" >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
exit $RESULT
