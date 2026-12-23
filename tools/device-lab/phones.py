"""Which phones to start: every one for "[lab]" in $MESSAGE, or those named, as in "[lab main small]"."""
import json
import os
import re

M32 = "720 1600 320"
PHONES = [
    dict(name="main", scenario="main", api=33, screen=M32),
    dict(name="denied", scenario="denied", api=33, screen=M32),
    dict(name="long", scenario="long", api=33, screen=M32, slow="1"),
    dict(name="small", scenario="small", api=33, screen="720 1280 320"),
    dict(name="main-api26", scenario="main", api=26, screen=M32),
    dict(name="main-api30", scenario="main", api=30, screen=M32),
]

said = re.search(r"\[lab([^\]]*)\]", os.environ.get("MESSAGE", ""))
wanted = said[1].split() if said else []
print(json.dumps([p for p in PHONES if not wanted or p["name"] in wanted]))
