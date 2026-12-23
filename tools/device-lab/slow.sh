#!/bin/bash
# slow.sh on|off [per cent]: lets each of the emulated phone's processor cores run only part of the time, in slices of
# 10 ms, so that one core is about as fast as a big core of a Galaxy M32 5G (Geekbench 6, one core: 599 there, about
# 1300 on an EPYC 7763 like GitHub's). All four stay, because the emulated camera and screen use processor time that a
# phone's camera and graphics chips save: with two of them (tried) 1.2.0 drew two pictures a second, far worse than any
# phone. Drawing is done by the computer outside these cores. So the numbers are good for comparing two versions of the
# app, not for predicting a real phone's. Prints what the phone needs for a fixed piece of work.
. "$(dirname "$0")/env.sh"
SHARE=${2:-45}; CG=/sys/fs/cgroup/lab
work() { a shell 'time (i=0; while [ $i -lt 400000 ]; do i=$((i+1)); done)' 2>&1 | grep -oE '[0-9.]+(m[0-9.]+)?s real' | head -1; }
if [ "$1" = off ]; then echo max | sudo tee $CG/cpus/cpu.max > /dev/null; echo "full speed: $(work)"; exit; fi
QEMU=$(pgrep -f 'qemu-system.*-avd lab' | head -1); [ -n "$QEMU" ] || exit 1
echo "before: $(work)"
# The threads that are the phone's processor cores are those that get busy when the phone does.
ticks() { for t in /proc/$QEMU/task/*; do awk -v t="${t##*/}" '{sub(/.*\) /,""); print t, $12+$13}' "$t/stat"; done 2>/dev/null; }
ticks > /tmp/t0
N=$(a shell nproc | tr -d '\r')
a shell "for k in $(seq -s' ' "$N"); do (timeout 3 sh -c 'while :; do :; done') & done; wait"
ticks > /tmp/t1
CORES=$(join <(sort /tmp/t0) <(sort /tmp/t1) | awk '{print $3-$2, $1}' | sort -rn | head -"$N" | cut -d' ' -f2)
sudo mkdir -p $CG && echo $QEMU | sudo tee $CG/cgroup.procs > /dev/null
sudo mkdir -p $CG/cpus && echo threaded | sudo tee $CG/cpus/cgroup.type > /dev/null
echo +cpu | sudo tee $CG/cgroup.subtree_control > /dev/null
for t in $CORES; do echo "$t" | sudo tee $CG/cpus/cgroup.threads > /dev/null; echo "core thread $t $(cat /proc/$QEMU/task/$t/comm)"; done
echo "$((SHARE * N * 100)) 10000" | sudo tee $CG/cpus/cpu.max
echo "slowed to $SHARE %: $(work)"
