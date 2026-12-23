#!/usr/bin/env python3
"""Makes the pictures of the README and of GitHub's link preview, in docs/images/.

    python3 scripts/repo_assets.py                            banner, icon and social preview
    python3 scripts/repo_assets.py poses=A.png camera-hint=B.jpg    these screenshots, framed, as screens/<name>.webp
    python3 scripts/repo_assets.py from-a-photo=C.png:40            the same, cut 40dp from the top instead of 28

Banner and icon are made of the app's own parts: its sample pictures, typeface, colours and launcher icon.

Screenshots come from the tests (app/build/screenshots, or a lab-results/shots-* branch of the device lab) and, where
the camera has to see somebody, from the device lab's walk through the app (lab-results/phone-*); docs/ARCHITECTURE.md
says how to run both. They are 360 x 800 dp. Don't use one with a real person in it.

The QR code (qr-latest-release.png) only holds the address of the latest release, so it never changes.

Needs pip install pillow cairosvg.
"""

from __future__ import annotations

import io
import math
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "images"
RES = ROOT / "app" / "src" / "main" / "res"
POSES = ROOT / "app" / "src" / "main" / "assets" / "pose_samples"

# Colour roles of ui/theme/Color.kt: surfaceContainer, onSurface, onSurfaceVariant.
LIGHT = {"card": "#F9ECE2", "text": "#201A15", "soft": "#5C4D42"}
DARK = {"card": "#251E19", "text": "#F3E6DD", "soft": "#D7C3B4"}
CORAL = "#DB340D"
SUCCESS, ON_SUCCESS = "#78DC87", "#00390F"
# A thin edge round a screenshot, so that light ones show on white and dark ones on black.
EDGE = "#A08D80"

HEADLINE = "Copy a pose.\nGet the shot."
SCREEN_WIDTH = 600


def font(weight: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(RES / "font" / f"google_sans_flex_{weight}.ttf"), size)


def shape_mask(size: tuple[int, int], shape: str, radius: int = 0) -> Image.Image:
    """Anti-aliased mask of a Material shape: "round" (rounded rectangle), "arch" or "cookie"."""
    k = 4
    w, h = size[0] * k, size[1] * k
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    if shape == "cookie":
        r, bumps = min(w, h) / 2, 9
        points = []
        for i in range(720):
            a = math.tau * i / 720
            reach = r * (0.94 + 0.06 * math.cos(bumps * a))
            points.append((w / 2 + reach * math.sin(a), h / 2 - reach * math.cos(a)))
        d.polygon(points, fill=255)
    elif shape == "arch":
        d.rounded_rectangle((0, 0, w - 1, h + w), radius=w / 2, fill=255)
    else:
        d.rounded_rectangle((0, 0, w - 1, h - 1), radius=radius * k, fill=255)
    return mask.resize(size, Image.Resampling.LANCZOS)


def cropped(im: Image.Image, size: tuple[int, int], x: float, y: float, zoom: float) -> Image.Image:
    """[im] filling [size], [zoom] times larger than needed, around the point ([x], [y]) of the picture, 0..1."""
    scale = max(size[0] / im.width, size[1] / im.height) * zoom
    w, h = size[0] / scale, size[1] / scale
    left = min(max(x * im.width - w / 2, 0), im.width - w)
    top = min(max(y * im.height - h / 2, 0), im.height - h)
    return im.resize(size, Image.Resampling.LANCZOS, box=(left, top, left + w, top + h))


def spread(mask: Image.Image, reach: float) -> Image.Image:
    """[mask] grown by about [reach] px with round corners."""
    edge = mask.filter(ImageFilter.GaussianBlur(reach))
    return ImageChops.lighter(mask, edge.point(lambda a: 255 if a > 20 else 0))


def tile(pose: str, size: tuple[int, int], shape: str, radius: int = 0, x=0.5, y=0.5, zoom=1.0, matched=False) -> Image.Image:
    """The sample picture of [pose] cut to a shape; [matched] with the green outline the camera draws round a match."""
    picture = cropped(Image.open(POSES / f"{pose}.webp").convert("RGB"), size, x, y, zoom).convert("RGBA")
    if matched:
        # Drawn four times as large, so that the line is smooth.
        big = (size[0] * 4, size[1] * 4)
        person = cropped(Image.open(POSES / "cut" / f"{pose}.webp").convert("RGBA").getchannel("A"), big, x, y, zoom)
        person = person.filter(ImageFilter.GaussianBlur(5)).point(lambda a: 255 if a > 127 else 0)
        for reach, colour in ((5.5, "#0B2611"), (4, SUCCESS)):
            line = ImageChops.subtract(spread(person, reach * 4), spread(person, 2))
            picture.paste(colour, mask=line.resize(size, Image.Resampling.LANCZOS))
    picture.putalpha(shape_mask(size, shape, radius))
    return picture


def pill(text: str, size: int) -> Image.Image:
    """The camera's "Hold still": a tick and large words on green."""
    k = 4
    f = font("display_bold", size * k)
    tick = size * k * 0.6
    w, h = round(f.getlength(text) + tick + size * k * 1.75), round(size * k * 1.75)
    im = Image.new("RGBA", (w, h), SUCCESS)
    d = ImageDraw.Draw(im)
    x, y = size * k * 0.7, h * 0.5
    d.line([(x, y), (x + tick * 0.36, y + tick * 0.36), (x + tick, y - tick * 0.36)], fill=ON_SUCCESS, width=round(size * k * 0.1), joint="curve")
    d.text((x + tick + size * k * 0.35, h / 2), text, font=f, fill=ON_SUCCESS, anchor="lm")
    im = im.resize((w // k, h // k), Image.Resampling.LANCZOS)
    im.putalpha(shape_mask(im.size, "round", im.height // 2))
    return im


def icon(size: int) -> Image.Image:
    """The launcher icon, drawn from the app's own vector: the 72dp a launcher shows of it, on its disc."""
    import cairosvg

    a = "{http://schemas.android.com/apk/res/android}"
    paths = []
    for p in ET.parse(RES / "drawable" / "ic_launcher_foreground.xml").getroot().iter("path"):
        fill, stroke = p.get(a + "fillColor"), p.get(a + "strokeColor")
        paths.append(
            f'<path d="{p.get(a + "pathData")}" fill="{"#" + fill[3:] if fill else "none"}" stroke="{"#" + stroke[3:] if stroke else "none"}"'
            f' stroke-width="{p.get(a + "strokeWidth", "0")}" stroke-linecap="round" stroke-linejoin="round"/>'
        )
    disc = f'<circle cx="54" cy="54" r="36" fill="{CORAL}"/>'
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72">{disc}{"".join(paths)}</svg>'
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=size, output_height=size)
    return Image.open(io.BytesIO(png)).convert("RGBA")


def poster(size: tuple[int, int], colours: dict[str, str], left: int, headline: int, text: str, middle: bool) -> Image.Image:
    """Name and promise on the left, people posing on the right, running off the bottom edge.
    [middle]: with the middle one of the three columns of pictures."""
    w, h = size
    im = Image.new("RGBA", size, colours["card"])
    d = ImageDraw.Draw(im)

    name, small = round(headline * 0.62), round(headline * 0.335)
    mark, lines = round(name * 1.25), text.count("\n") + 1
    y = (h - mark - headline * 2.7 - small * 1.32 * lines) / 2
    im.alpha_composite(icon(mark), (left, round(y)))
    d.text((left + mark + name * 0.32, y + mark / 2), "Poseit", font=font("display_bold", name), fill=colours["text"], anchor="lm")
    y += mark + headline * 0.3
    d.multiline_text((left - headline * 0.04, y), HEADLINE, font=font("display_bold", headline), fill=colours["text"], spacing=headline * 0.02)
    y += headline * 2.4
    d.multiline_text((left, y), text, font=font("text_regular", small), fill=colours["soft"], spacing=small * 0.35)

    def at(v: float) -> int:  # laid out for a height of 560
        return round(v * h / 560)

    column, gap = at(236), at(20)
    right = w - at(48) - column
    second = right - column - gap
    first = second - column - gap if middle else second
    im.alpha_composite(tile("walk_hat_hold", (column, h - at(72)), "arch", y=0.45, zoom=1.02), (first, at(72)))
    if middle:
        im.alpha_composite(tile("selfie_peace", (column, column), "cookie", x=0.52, y=0.3, zoom=1.12), (second, at(40)))
        below = tile("port_arms_crossed_smile", (column, round(column * 4 / 3)), "round", at(32))
        im.alpha_composite(below.crop((0, 0, column, h - at(296))), (second, at(296)))
    im.alpha_composite(tile("fun_victory", (column, at(420)), "round", at(32), matched=True), (right, at(70)))
    words = pill("Hold still", at(27))
    im.alpha_composite(words, (right + (column - words.width) // 2, at(70 + 420 - 24)))
    return im


def framed(path: Path, top: int) -> Image.Image:
    """A screenshot with round corners and a thin edge. 52dp are cut off, the phone's own bars: [top] of them at the top."""
    im = Image.open(path).convert("RGB")
    dp = im.width / 360
    im = im.crop((0, round(top * dp), im.width, im.height - round((52 - top) * dp)))
    im = im.resize((SCREEN_WIDTH, round(im.height * SCREEN_WIDTH / im.width)), Image.Resampling.LANCZOS)
    radius, edge = 48, 2
    inside = Image.new("L", im.size, 0)
    inside.paste(shape_mask((im.width - 2 * edge, im.height - 2 * edge), "round", radius - edge), (edge, edge))
    out = Image.composite(im, Image.new("RGB", im.size, EDGE), inside)
    out.putalpha(shape_mask(im.size, "round", radius))
    return out


def save(im: Image.Image, name: str) -> None:
    path = OUT / name
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path, **({"quality": 88, "method": 6} if path.suffix == ".webp" else {"optimize": True}))
    print(f"{path.relative_to(ROOT)}  {im.width}x{im.height}  {path.stat().st_size / 1024:.0f} KB")


def main(screens: list[str]) -> None:
    for screen in screens:
        name, _, path = screen.partition("=")
        path, _, top = path.partition(":")
        save(framed(Path(path), int(top or 28)), f"screens/{name}.webp")
    if screens:
        return
    for name, colours in (("banner-light", LIGHT), ("banner-dark", DARK)):
        text = "A free Android camera that shows you 99 poses,\nfollows you and takes the photo when you match."
        im = poster((1600, 560), colours, left=72, headline=92, text=text, middle=True)
        im.putalpha(shape_mask(im.size, "round", 56))
        save(im, f"{name}.webp")
    text = "A free Android camera that shows you\n99 poses, follows you and takes the\nphoto when you match."
    save(poster((1280, 640), LIGHT, left=72, headline=88, text=text, middle=False).convert("RGB"), "social-preview.png")
    save(icon(256), "icon.png")


if __name__ == "__main__":
    main(sys.argv[1:])
