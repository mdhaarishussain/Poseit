"""What the app keeps in its private folder, read as root (the emulator's images without the Play Store allow that)."""
import json
import os
import struct

from phone import PACKAGE

HOME = f"/data/data/{PACKAGE}"
FILES = ["files/custom_poses.json", "files/datastore/settings.preferences_pb", "files/datastore/library.preferences_pb"]


class Stored:
    """A copy of the app's own files, put into <folder>, and what they say."""

    def __init__(self, phone, folder):
        os.makedirs(folder, exist_ok=True)
        raw = {}
        for path in FILES:
            raw[path] = phone.adb("exec-out", f"su 0 cat {HOME}/{path} 2>/dev/null", binary=True)
            open(f"{folder}/{os.path.basename(path)}", "wb").write(raw[path])
        self.pictures = phone.shell(f"su 0 ls -l {HOME}/files/refs 2>/dev/null")
        poses, settings, library = (raw[p] for p in FILES)
        self.poses = {p["id"]: p for p in json.loads(poses)["poses"]} if poses else {}
        self.settings = preferences(settings)
        library = preferences(library)
        self.favorites = set(library.get("favorites", []))
        self.recent = library.get("recent", "")


def preferences(data):
    """A Preferences DataStore file as a dict: a protobuf map from a name to a value of one of eight kinds."""
    out = {}
    for _, entry in fields(data):
        entry = dict(fields(entry))
        kind, value = next(fields(entry[2]))
        out[entry[1].decode()] = {
            1: lambda: bool(value),
            2: lambda: round(struct.unpack("<f", value)[0], 3),
            3: lambda: value,
            4: lambda: value,
            5: lambda: value.decode(),
            6: lambda: sorted(v.decode() for _, v in fields(value)),
        }.get(kind, lambda: value)()
    return out


def fields(data):
    """(number, value) of every field of a protobuf message."""
    at = 0

    def varint():
        nonlocal at
        value = shift = 0
        while True:
            byte = data[at]
            at += 1
            value |= (byte & 127) << shift
            shift += 7
            if byte < 128:
                return value

    while at < len(data):
        key = varint()
        kind = key & 7
        if kind == 0:
            yield key >> 3, varint()
        else:
            size = {1: 8, 5: 4}.get(kind) or varint()
            yield key >> 3, data[at:at + size]
            at += size
