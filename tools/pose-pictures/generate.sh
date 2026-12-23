#!/bin/sh
# Makes the pose pictures with Codex CLI (macOS, Linux). Options: see generate.py.  ./generate.sh --sample
cd "$(dirname "$0")" && exec python3 generate.py "$@"
