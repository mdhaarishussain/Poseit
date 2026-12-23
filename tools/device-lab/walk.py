"""Makes a pose from photos on a real Android system: are people found, and cut out?"""
import subprocess, sys, time
from phone import Phone
OUT = sys.argv[2]
p = Phone(OUT)
n = [0]
def shot(name):
    n[0] += 1
    p.picture().save(f"{OUT}/{n[0]:02d}-{name}.png"); p.look()
    print(f"{n[0]:02d} {name}: {p.text()[:220]}", flush=True)
def step(name, f):
    try: print("ok  ", name, f() or "", flush=True)
    except Exception as e: print("FAIL", name, repr(e)[:300], flush=True)
for f in ("walk_toward_camera", "couple_walk_hands"):
    from PIL import Image
    Image.open(f"app/src/main/assets/pose_photos/{f}.webp").convert("RGB").save(f"/tmp/{f}.jpg", quality=92)
    path = f"/storage/emulated/0/DCIM/Camera/{f}.jpg"
    p.shell("mkdir -p /storage/emulated/0/DCIM/Camera")
    print("push", p.adb("push", f"/tmp/{f}.jpg", path))
    print("scan", p.shell(f"content call --uri content://media --method scan_file --arg {path}"))
    print("scan", p.shell(f"am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://{path}"))
print("scan", p.shell("content call --uri content://media --method scan_volume --arg external_primary", 60))
for _ in range(20):
    rows = p.shell("content query --uri content://media/external/images/media --projection _id:_data:date_added")
    print("rows", rows, flush=True)
    if rows.count("Row:") >= 2: break
    time.sleep(2)
p.launch(); time.sleep(3); shot("choose")
def pick(i):
    time.sleep(3); shot(f"picker{i}")
    tiles = [x for x in p.nodes if "Photo taken" in x.desc or "photo taken" in x.desc.lower()]
    print("tiles", [(t.desc, t.box) for t in tiles][:4], flush=True)
    p.d.click(*tiles[i].centre)
def found():
    t = time.time(); p.see("=Save pose", 60); return f"after {time.time() - t:.1f} s"
step("choose", lambda: p.tap("=Choose a photo"))
step("pick", lambda: pick(0))
step("found", found); time.sleep(1.2); shot("review")
step("change", lambda: p.tap("=Change photo"))
step("pick", lambda: pick(1))
step("found", found); time.sleep(1.2); shot("review2")
step("leave out", lambda: p.tap("Person 1 from the left", 2)); time.sleep(1.5); shot("left-out")
step("type", lambda: p.tap("=Name|=My pose 1")); time.sleep(2); shot("keyboard")
p.back(); p.back(); shot("asks")
step("stay", lambda: p.tap("=Stay")); time.sleep(0.6)
step("save", lambda: p.tap("=Save pose")); time.sleep(4); shot("saved")
print("memory", p.memory())
