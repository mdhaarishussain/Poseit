#!/bin/bash
# publish.sh <name> [folder]: puts the folder (lab-out) on the branch lab-results/<name>, replacing what was there.
set -e
NAME=$1; TOP=$PWD
cd "${2:-lab-out}"
find . -name logcat.txt -exec gzip -f9 {} +
rm -rf .git; git init -q; git checkout -q -b "lab-results/$NAME"
git config user.name "github-actions[bot]"; git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git add -A; git commit -qm "Device lab results: $NAME (${GITHUB_SHA::8})"
AUTH=$(git -C "$TOP" config --get http.https://github.com/.extraheader || true)
[ -z "$AUTH" ] && AUTH=$(git -C "$TOP" config --includes --get-regexp 'http\..*extraheader' | head -1 | cut -d' ' -f2-)
git -c http.extraheader="$AUTH" push -qf "https://github.com/$GITHUB_REPOSITORY" "lab-results/$NAME"
