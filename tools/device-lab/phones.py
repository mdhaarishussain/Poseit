"""Which phones to start: for "[lab]" in $MESSAGE all but those marked `asked`, or those named, as in "[lab main small]"."""
import json
import os
import re

# x86.apk is the release build with x86_64 code: body tracking at the processor's own speed. shipped.apk is the APK people
# get, with ARM code only; the images of Android 11, 12 and from 14 on translate it. It follows a person that way too, only
# late, and the automatic photo doesn't come (an answer older than 0.6 s doesn't count for it; see CameraViewModel).
# Android 14 is the main phone because the emulated camera of older images has faults of its own (it drops the first photo
# after every start, on 12 it dies). On Android 8 only the screens can be tested; on 9 the camera ends the emulator itself.
M32 = "720 1600 320"
PHONES = [
    dict(name="main", scenario="main", api=34, screen=M32, apk="x86.apk"),
    dict(name="denied", scenario="denied", api=34, screen=M32, apk="x86.apk"),
    dict(name="long", scenario="long", api=34, screen=M32, apk="x86.apk", slow="1"),
    dict(name="small", scenario="small", api=34, screen="720 1280 320", apk="x86.apk"),
    dict(name="shipped", scenario="shipped", api=34, screen=M32, apk="shipped.apk"),
    # Version 1.2.0 with everything someone may have made in it, then this branch's APK over it (upgrade.py).
    dict(name="upgrade", scenario="upgrade", api=34, screen=M32, before="released.apk", apk="shipped.apk", asked=True),
    dict(name="upgrade-photo", scenario="upgrade-photo", api=34, screen=M32, before="released-tracking.apk", apk="shipped.apk", asked=True),
    # Every screen with the APK people get, on the newest Android.
    dict(name="shipped-main", scenario="main", api="37.2", screen=M32, apk="shipped.apk", translated="1", asked=True),
    dict(name="main-api26", scenario="main", api=26, screen=M32, apk="x86.apk"),
    dict(name="screens-api28", scenario="screens", api=28, screen=M32, apk="x86.apk"),
    dict(name="main-api30", scenario="main", api=30, screen=M32, apk="x86.apk"),
    dict(name="main-api36", scenario="main", api=36, screen=M32, apk="x86.apk"),
]

said = re.search(r"\[lab([^\]]*)\]", os.environ.get("MESSAGE", ""))
wanted = said[1].split() if said else []
print(json.dumps([p for p in PHONES if (p["name"] in wanted if wanted else not p.get("asked"))]))
