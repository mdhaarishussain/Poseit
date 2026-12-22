#!/usr/bin/env python3
"""Feeds pictures into a v4l2loopback device, so an emulator's camera sees a person.

    feeder.py /dev/video10 /tmp/feed.txt

/tmp/feed.txt holds the path of the picture to show; the feeder re-reads it whenever it changes. A path may also be a
folder of numbered JPEGs, which then play in order at FPS, looping. Every picture is letterboxed onto a 640x480
canvas (see `prepare` for the rotation the emulator's sensor needs) and sent as YUYV.
"""
import fcntl
import os
import struct
import sys
import time

import numpy as np
from PIL import Image

W, H, FPS = 640, 480, 15
VIDIOC_S_FMT = 0xC0D05605
V4L2_BUF_TYPE_VIDEO_OUTPUT = 2
YUYV = struct.unpack("<I", b"YUYV")[0]


def set_format(fd):
    # struct v4l2_format: type (u32), padding, then v4l2_pix_format inside a 200-byte union.
    pix = struct.pack("<IIIIIIIIIIII", W, H, YUYV, 1, W * 2, W * H * 2, 8, 0, 0, 0, 0, 0)
    fmt = struct.pack("<II", V4L2_BUF_TYPE_VIDEO_OUTPUT, 0) + pix.ljust(200, b"\0")
    fcntl.ioctl(fd, VIDIOC_S_FMT, fmt)


def to_yuyv(img):
    a = np.asarray(img.convert("RGB"), dtype=np.float32)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    y = 16 + 0.257 * r + 0.504 * g + 0.098 * b
    u = 128 - 0.148 * r - 0.291 * g + 0.439 * b
    v = 128 + 0.439 * r - 0.368 * g - 0.071 * b
    out = np.empty((H, W, 2), dtype=np.uint8)
    out[..., 0] = np.clip(y, 0, 255)
    out[:, 0::2, 1] = np.clip((u[:, 0::2] + u[:, 1::2]) / 2, 0, 255)
    out[:, 1::2, 1] = np.clip((v[:, 0::2] + v[:, 1::2]) / 2, 0, 255)
    return out.tobytes()


def prepare(path, rotate):
    """Picture -> 640x480 frame. With rotate=90/270 the upright portrait picture lies on its side, as a phone's sensor
    delivers it."""
    img = Image.open(path).convert("RGB")
    if rotate:
        img = img.rotate(rotate, expand=True)
    scale = min(W / img.width, H / img.height)
    size = (max(1, round(img.width * scale)), max(1, round(img.height * scale)))
    canvas = Image.new("RGB", (W, H), (96, 96, 96))
    canvas.paste(img.resize(size, Image.LANCZOS), ((W - size[0]) // 2, (H - size[1]) // 2))
    return to_yuyv(canvas)


def main():
    device, control = sys.argv[1], sys.argv[2]
    rotate = int(sys.argv[3]) if len(sys.argv) > 3 else 0
    fd = os.open(device, os.O_RDWR)
    set_format(fd)
    current, frames, i = None, [to_yuyv(Image.new("RGB", (W, H), (60, 120, 180)))], 0
    while True:
        try:
            wanted = open(control).read().strip()
        except OSError:
            wanted = current or ""
        if wanted and wanted != current:
            try:
                if os.path.isdir(wanted):
                    names = sorted(n for n in os.listdir(wanted) if n.lower().endswith((".jpg", ".png", ".webp")))
                    frames = [prepare(os.path.join(wanted, n), rotate) for n in names]
                else:
                    frames = [prepare(wanted, rotate)]
                i = 0
                print("showing", wanted, len(frames), "frame(s)", flush=True)
            except Exception as e:  # keep the camera alive whatever the control file says
                print("could not show", wanted, e, flush=True)
            current = wanted
        os.write(fd, frames[i % len(frames)])
        i += 1
        time.sleep(1 / FPS)


if __name__ == "__main__":
    main()
