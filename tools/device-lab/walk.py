"""Walks the app from first launch to a photo and keeps a picture of every step."""
import subprocess
import sys
import time

import uiautomator2 as u2

out = sys.argv[1]
d = u2.connect()
d.settings["wait_timeout"] = 8
d.jsonrpc.setConfigurator({"waitForIdleTimeout": 200, "waitForSelectorTimeout": 0})
n = [1]


def shot(name):
    n[0] += 1
    d.screenshot(f"{out}/{n[0]:02d}-{name}.png")
    open(f"{out}/{n[0]:02d}-{name}.xml", "w").write(d.dump_hierarchy())
    print("shot", name, flush=True)


def tap(text, timeout=6):
    end = time.time() + timeout
    while time.time() < end:
        for sel in (d(text=text), d(description=text), d(textMatches=f"(?i){text}"), d(descriptionMatches=f"(?i){text}")):
            if sel.exists:
                sel.click()
                print("tapped", text, flush=True)
                return True
        time.sleep(0.3)
    print("NOT FOUND", text, flush=True)
    return False


shot("start")
for i in range(5):
    if not (tap("Get started", 1) or tap("Next", 1) or tap("Skip", 1)):
        break
    time.sleep(1)
    shot(f"onboarding-{i}")
time.sleep(1)
shot("home")
tap("Try this pose")
time.sleep(3)
shot("after-try")
if tap("Try this pose", 2):
    time.sleep(2)
for text in ("Allow camera", "While using the app", "Allow"):
    tap(text, 1)
time.sleep(4)
shot("camera-4s")
time.sleep(8)
shot("camera-12s")
time.sleep(8)
shot("camera-20s")
