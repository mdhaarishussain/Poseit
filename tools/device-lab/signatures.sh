#!/bin/bash
# signatures.sh <old apk> <new apk>: name, version, processors and certificate of both; the last line says "same" when
# Android will accept the new one over the old one.
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
badge() { "$BT/aapt2" dump badging "$1"; }
name() { badge "$1" | sed -nE "s/^package: name='([^']*)'.*/\1/p"; }
number() { badge "$1" | sed -nE "s/^package:.*versionCode='([0-9]+)'.*/\1/p"; }
certificate() { "$BT/apksigner" verify --print-certs "$1" | sed -nE 's/.*certificate SHA-256 digest: *([0-9a-f]{64}).*/\1/p' | sort -u; }
for apk in "$1" "$2"; do
  echo "$(basename "$apk"), $(stat -c %s "$apk") bytes"
  badge "$apk" | grep -E "^(package|native-code|minSdk|targetSdk)" | sed 's/^/  /'
  "$BT/apksigner" verify --verbose "$apk" | grep -E "^Verifi.*(es|true)$" | sed 's/^/  /'
  echo "  certificate SHA-256: $(certificate "$apk")"
done
OLD=$(certificate "$1"); NEW=$(certificate "$2")
if [ -n "$OLD" ] && [ "$OLD" = "$NEW" ] && [ "$(name "$1")" = "$(name "$2")" ] && [ "$(number "$2")" -ge "$(number "$1")" ]; then
  echo "same name and certificate, and not an older version"
else
  echo "DIFFERENT: Android won't install the second over the first"
fi
