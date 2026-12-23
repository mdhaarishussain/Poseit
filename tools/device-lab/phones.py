"""Which phones to start: every one for "[lab]" in $MESSAGE, or those named, as in "[lab main small]"."""
import json
import os
import re

# x86.apk is the release build with x86_64 code: body tracking at the processor's own speed. shipped.apk is the APK people
# get, with ARM code only; Android 11, 12, 14 and 15 images translate it, too slowly for body tracking, but it shows
# that everything starts. Android 14 is the main phone because the emulated camera of older images has faults of its
# own (it drops the first photo after every start, on 12 it dies). On Android 8 only the screens can be tested.
M32 = "720 1600 320"
PHONES = [
    dict(name="main", scenario="main", api=34, screen=M32, apk="x86.apk"),
    dict(name="denied", scenario="denied", api=34, screen=M32, apk="x86.apk"),
    dict(name="long", scenario="long", api=34, screen=M32, apk="x86.apk", slow="1"),
    dict(name="small", scenario="small", api=34, screen="720 1280 320", apk="x86.apk"),
    dict(name="shipped", scenario="shipped", api=34, screen=M32, apk="shipped.apk"),
    dict(name="main-api26", scenario="main", api=26, screen=M32, apk="x86.apk"),
    dict(name="main-api30", scenario="main", api=30, screen=M32, apk="x86.apk"),
]

said = re.search(r"\[lab([^\]]*)\]", os.environ.get("MESSAGE", ""))
wanted = said[1].split() if said else []
print(json.dumps([p for p in PHONES if not wanted or p["name"] in wanted]))
