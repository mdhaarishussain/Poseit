#!/bin/bash
# slow.sh on|off [per cent]: lets each of the emulated phone's processor cores run only part of the time, in slices of
# 10 ms, so that one core is about as fast as a big core of a Galaxy M32 5G. GitHub's machines differ, so the share is
# worked out from a fixed piece of work: it takes about 1.05 s on an EPYC 7763 (Geekbench 6, one core: about 1300), so a
# core that scores 599 like the phone's would need about 2.3 s.
# All four cores stay, because the emulated camera and screen use processor time that a phone's camera and graphics
# chips save: with two of them (tried) 1.2.0 drew two pictures a second, far worse than any phone. Drawing is done by the
# computer outside these cores. So the numbers compare two versions of the app; they don't predict a real phone's.
. "$(dirname "$0")/env.sh"
TARGET=2.3; CG=/sys/fs/cgroup/lab
work() { # the best of three, in seconds
  for k in 1 2 3; do a shell 'time (i=0; while [ $i -lt 400000 ]; do i=$((i+1)); done)' 2>&1; done |
    grep real | awk -F'[ms]' '{print $1 * 60 + $2}' | sort -n | head -1
}
settled() { # the same once the phone has finished its chores after starting
  local last=99 now
  for k in $(seq 10); do
    now=$(work); awk "BEGIN {exit !($now > $last * 0.93)}" && break
    last=$now; sleep 5
  done
  echo "$now"
}
limit() { for c in $CG/core*; do echo "$1 10000" | sudo tee "$c/cpu.max" > /dev/null; done; }
if [ "$1" = off ]; then limit max; echo "full speed: $(work) s"; exit; fi
QEMU=$(pgrep -f 'qemu-system.*-avd lab' | head -1); [ -n "$QEMU" ] || exit 1
if [ ! -d $CG ]; then
  grep -m1 "model name" /proc/cpuinfo
  NOW=$(settled); echo "before: $NOW s"
  SHARE=${2:-$(awk -v n="$NOW" -v t=$TARGET 'BEGIN {s = int(100 * n / t); print (s < 20 ? 20 : (s > 100 ? 100 : s))}')}
  # The threads that are the phone's processor cores are those that get busy when the phone does.
  ticks() { for t in /proc/$QEMU/task/*; do awk -v t="${t##*/}" '{sub(/.*\) /,""); print t, $12+$13}' "$t/stat"; done 2>/dev/null; }
  ticks > /tmp/t0
  N=$(a shell nproc | tr -d '\r')
  a shell "for k in $(seq -s' ' "$N"); do (timeout 3 sh -c 'while :; do :; done') & done; wait"
  ticks > /tmp/t1
  sudo mkdir -p $CG && echo $QEMU | sudo tee $CG/cgroup.procs > /dev/null
  for t in $(join <(sort /tmp/t0) <(sort /tmp/t1) | awk '{print $3-$2, $1}' | sort -rn | head -"$N" | cut -d' ' -f2); do
    sudo mkdir -p "$CG/core$t" && echo threaded | sudo tee "$CG/core$t/cgroup.type" > /dev/null
  done
  echo +cpu | sudo tee $CG/cgroup.subtree_control > /dev/null
  for c in $CG/core*; do echo "${c##*core}" | sudo tee "$c/cgroup.threads" > /dev/null; done
  echo "$SHARE" > /tmp/slow-share
fi
limit $(($(cat /tmp/slow-share) * 100))
echo "each core slowed to $(cat /tmp/slow-share) %: $(work) s"
