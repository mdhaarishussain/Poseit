"""errors.py <out folder>: crashes, hangs and errors of the app in logcat.txt, each once with how often it came."""
import re
import sys

PACKAGE = "com.poseit.app"
lines = open(f"{sys.argv[1]}/logcat.txt", errors="replace").read().splitlines()
pids = {m[1] for l in lines for m in re.finditer(rf"Start proc (\d+):{re.escape(PACKAGE)}/", l)}
pids |= {l.split()[2] for l in lines if f"Process: {PACKAGE}" in l and len(l.split()) > 2}
# After an update only the new version counts.
start = max((i for i, l in enumerate(lines) if "DeviceLab" in l and "the new version is installed" in l), default=0)
seen = {}
for i, l in enumerate(lines[start:]):
    p = l.split(None, 5)
    if len(p) < 6 or "jdwp agent" in l or "FrameTracker" in l:  # said by every app on an emulator
        continue
    mine = p[2] in pids and p[4] in "EF" or p[2] in pids and p[4] == "W" and re.match(r"(CameraViewModel|PoseDetector|Poseit|PoseCamera)", p[5])
    if mine or re.search(rf"(ANR in {PACKAGE}|Force finishing activity {PACKAGE}|lowmemorykiller.*{PACKAGE})", l):
        key = re.sub(r"0x[0-9a-f]+|\d+", "#", p[5])
        if key in seen:
            seen[key][1] += 1
        else:
            seen[key] = [f"{p[1]} {p[4]} {p[5]}"[:260], 1]
for text, n in list(seen.values())[:160]:
    print(text + (f"   (x{n})" if n > 1 else ""))
