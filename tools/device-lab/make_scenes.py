"""Makes the camera scenes: a person who first just stands there and then takes up a pose, in a plain room.

    python make_scenes.py <out folder> <neutral cut-out> <pose cut-out> <name> [--selfie]

The cut-outs are 720 x 960 pictures on transparency, as tools/pose-people renders them. The result is an upright
720 x 960 H.264 video; boot.sh turns it the way the emulated sensor needs it. The person sways, breathes and is
filmed with a little noise, because a frozen picture would hide faults that only show when frames differ.
"""
import argparse
import math
import subprocess

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H, FPS = 720, 960, 15


def room(floor_y=None):
    """A wall with a window's light on it, a skirting board, a wooden floor and a plant: enough to look like a home."""
    y = np.linspace(0, 1, H)[:, None, None]
    x = np.linspace(0, 1, W)[None, :, None]
    wall = np.array([206, 198, 186.0]) * (1.05 - 0.12 * y - 0.10 * np.abs(x - 0.35))
    img = Image.fromarray(np.clip(np.broadcast_to(wall, (H, W, 3)), 0, 255).astype("uint8"))
    d = ImageDraw.Draw(img)
    light = Image.new("L", (W, H), 0)
    ImageDraw.Draw(light).polygon([(60, 120), (250, 90), (290, 470), (110, 520)], fill=70)
    img.paste((255, 246, 226), (0, 0), light.filter(ImageFilter.GaussianBlur(14)))
    d.rectangle([520, 130, 660, 300], fill=(92, 84, 78))
    d.rectangle([530, 140, 650, 290], fill=(188, 205, 208))
    d.polygon([(530, 290), (580, 215), (610, 250), (650, 200), (650, 290)], fill=(120, 146, 128))
    if floor_y is None:  # a selfie: the floor is out of the picture
        return img.filter(ImageFilter.GaussianBlur(3))
    d.rectangle([0, floor_y, W, H], fill=(156, 122, 92))
    for i, top in enumerate(range(floor_y, H, 34)):
        d.line([(0, top), (W, top)], fill=(136, 104, 77), width=2)
        for k in range(3):
            px = (k * 260 + i * 97) % W
            d.line([(px, top), (px, top + 34)], fill=(136, 104, 77), width=2)
    d.rectangle([0, floor_y - 26, W, floor_y], fill=(232, 228, 220))
    d.polygon([(52, floor_y + 34), (120, floor_y + 34), (130, floor_y - 40), (42, floor_y - 40)], fill=(184, 116, 88))
    for a in range(-60, 61, 20):
        tip = (86 + 95 * math.sin(math.radians(a)), floor_y - 40 - 150 * math.cos(math.radians(a)))
        d.line([(86, floor_y - 36), tip], fill=(78, 112, 72), width=13)
    return img.filter(ImageFilter.GaussianBlur(1.6))


def place(bg, cut, scale, cx, foot_y, t, shadow=True):
    """The person with their feet at (cx, foot_y), swaying a little around them."""
    x0, y0, x1, y1 = cut.getbbox()
    feet = ((x0 + x1) / 2, y1)
    angle = 0.5 * math.sin(2 * math.pi * t / 3.7) + 0.25 * math.sin(2 * math.pi * t / 1.3)
    s = scale * (1 + 0.004 * math.sin(2 * math.pi * t / 3.1))
    a = math.radians(angle)
    c, si = math.cos(a) / s, math.sin(a) / s
    if not shadow:
        cx = feet[0] * s - 8
    dx, dy = cx + 3 * math.sin(2 * math.pi * t / 2.9), foot_y
    m = (c, si, feet[0] - c * dx - si * dy, -si, c, feet[1] + si * dx - c * dy)
    person = cut.transform((W, H), Image.AFFINE, m, Image.BICUBIC)
    out = bg.copy()
    if shadow:
        sh = Image.new("L", (W, H), 0)
        half = (x1 - x0) * scale * 0.45
        ImageDraw.Draw(sh).ellipse([dx - half, foot_y - 16, dx + half, foot_y + 14], fill=120)
        out.paste((60, 44, 34), (0, 0), sh.filter(ImageFilter.GaussianBlur(9)))
    out.paste(person, (0, 0), person)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out"), ap.add_argument("neutral"), ap.add_argument("pose"), ap.add_argument("name")
    ap.add_argument("--selfie", action="store_true", help="head and shoulders, cut off by the bottom edge")
    ap.add_argument("--before", type=float, default=12.0)
    ap.add_argument("--hold", type=float, default=25.0)
    ap.add_argument("--kbit", type=int, default=480)
    a = ap.parse_args()
    neutral, pose = (Image.open(p).convert("RGBA") for p in (a.neutral, a.pose))
    bg = room(None if a.selfie else 760)
    # (scale, centre, feet): small and to the side first, then nearer and closer to the middle. In a selfie the arm that
    # holds the phone leaves the picture on the left, so the cut-out stays at that edge and only comes nearer.
    start, end = ((1.18, 0, H + 70), (1.02, 0, H + 60)) if a.selfie else ((0.62, 455, 838), (0.80, 392, 896))
    rng = np.random.default_rng(1)
    enc = subprocess.Popen(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS),
         "-i", "-", "-c:v", "libx264", "-preset", "slow", "-b:v", f"{a.kbit}k", "-maxrate", "900k", "-bufsize", "1800k",
         "-g", "30", "-pix_fmt", "yuv420p", "-movflags", "+faststart", f"{a.out}/{a.name}.mp4"], stdin=subprocess.PIPE)
    walk = 1.6
    for i in range(int((a.before + a.hold) * FPS)):
        t = i / FPS
        k = min(1.0, max(0.0, (t - a.before + walk) / walk))
        k = k * k * (3 - 2 * k)
        where = [p + (q - p) * k for p, q in zip(start, end)]
        frame = place(bg, neutral if t < a.before else pose, *where, t, shadow=not a.selfie)
        noisy = np.asarray(frame).astype("float32") + rng.normal(0, 2.2, (H, W, 1))
        enc.stdin.write(np.clip(noisy, 0, 255).astype("uint8").tobytes())
    enc.stdin.close()
    enc.wait()


main()
