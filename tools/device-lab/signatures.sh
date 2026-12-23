#!/bin/bash
# signatures.sh <old apk> <new apk>: name, version, processors and certificate of both; the last line says "same" when
# Android will accept the new one over the old one.
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
for apk in "$1" "$2"; do
  echo "$(basename "$apk"), $(stat -c %s "$apk") bytes"
  "$BT/aapt2" dump badging "$apk" | grep -E "^(package|native-code|(min|target)?[sS]dkVersion)" | sed 's/^/  /'
  "$BT/apksigner" verify --verbose --print-certs "$apk" | grep -E "^(Verifi|Signer.*(DN|SHA-256))" | sed 's/^/  /'
done
of() { echo "$("$BT/aapt2" dump badging "$1" | sed -nE "s/^package: name='([^']*)'.*/\1/p") $("$BT/apksigner" verify --print-certs "$1" | sed -nE 's/.*certificate SHA-256 digest: //p')"; }
number() { "$BT/aapt2" dump badging "$1" | sed -nE "s/^package:.*versionCode='([0-9]+)'.*/\1/p"; }
if [ "$(of "$1")" = "$(of "$2")" ] && [ "$(number "$2")" -ge "$(number "$1")" ]; then echo "same name and certificate, and not an older version"
else echo "DIFFERENT: $(of "$1") $(number "$1") / $(of "$2") $(number "$2")"; fi
