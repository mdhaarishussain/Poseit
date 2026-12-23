"""manifest.py <AndroidManifest.xml>: what the finished app asks for and runs in the background, libraries included.

Fails when a library brings back a way to go online: Poseit promises that nothing leaves the phone.
"""
import sys
import xml.etree.ElementTree as ET

NAME = "{http://schemas.android.com/apk/res/android}name"
FORBIDDEN = ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "com.google.android.datatransport")

root = ET.parse(sys.argv[1]).getroot()
found = [(e.tag, e.get(NAME)) for kind in ("uses-permission", "uses-permission-sdk-23", "service", "receiver", "provider") for e in root.iter(kind)]
for tag, name in found:
    print(f"{tag:16s} {name}")
bad = [name for _, name in found if name.startswith(FORBIDDEN)]
if bad:
    sys.exit("::error::The release build can go online: " + ", ".join(bad))
print("No internet permission, no statistics service.")
