#!/bin/bash
# publish.sh <name>: puts lab-out/ on the branch lab-results/<name>, replacing what was there.
set -e
NAME=$1
cd lab-out
[ -f logcat.txt ] && gzip -kf9 logcat.txt && rm logcat.txt || true
rm -rf .git; git init -q; git checkout -q -b "lab-results/$NAME"
git config user.name "github-actions[bot]"; git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git add -A; git commit -qm "Device lab results: $NAME (${GITHUB_SHA::8})"
AUTH=$(git -C .. config --get http.https://github.com/.extraheader || true)
[ -z "$AUTH" ] && AUTH=$(git -C .. config --includes --get-regexp 'http\..*extraheader' | head -1 | cut -d' ' -f2-)
git -c http.extraheader="$AUTH" push -qf "https://github.com/$GITHUB_REPOSITORY" "lab-results/$NAME"
