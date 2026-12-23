"""Contact sheet of rendered poses.  python sheet.py OUT.jpg --dir work/out --ids a,b,c --cols 6 --cell 300 [--stick]"""
import argparse, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import templates
BONES = [("LEFT_SHOULDER", "RIGHT_SHOULDER"), ("LEFT_HIP", "RIGHT_HIP"), ("LEFT_SHOULDER", "LEFT_HIP"), ("RIGHT_SHOULDER", "RIGHT_HIP")] + [(s + a, s + b) for s in ("LEFT_", "RIGHT_") for a, b in (("SHOULDER", "ELBOW"), ("ELBOW", "WRIST"), ("WRIST", "HAND"), ("HIP", "KNEE"), ("KNEE", "ANKLE"), ("ANKLE", "FOOT"))]


def stick(im, tpl, w=2):
    d = ImageDraw.Draw(im); W, H = im.size
    for f in tpl["figures"]:
        p = {k: (v[0] * W, v[1] * H) for k, v in f["points"].items()}
        for a, b in BONES: d.line([p[a], p[b]], fill=(30, 140, 255) if "LEFT" in a and "LEFT" in b else (255, 60, 60) if "RIGHT" in a and "RIGHT" in b else (40, 40, 40), width=w)
        r = f["unit"] * .23 * H; x, y = [(p["LEFT_EAR"][i] + p["RIGHT_EAR"][i]) / 2 for i in (0, 1)]; d.ellipse([x - r, y - r, x + r, y + r], outline=(40, 40, 40), width=w)
        d.ellipse([p["NOSE"][0] - 3, p["NOSE"][1] - 3, p["NOSE"][0] + 3, p["NOSE"][1] + 3], fill=(40, 40, 40))
    return im


def sheet(out, ids, d, cols, cell, with_stick=False, T=None, labels=None):
    T = T or templates.load(); font = ImageFont.load_default(max(11, cell // 20)); rows = []; h = int(cell / .75); lab = cell // 12 + 6
    n = -(-len(ids) // cols); im = Image.new("RGB", (cols * cell, n * (h + lab)), (250, 248, 245)); dr = ImageDraw.Draw(im)
    for k, i in enumerate(ids):
        f = Path(d) / f"{i}.webp"; x, y = k % cols * cell, k // cols * (h + lab)
        if f.exists():
            m = Image.open(f).convert("RGB")
            if with_stick: stick(m, T[i], max(2, m.width // 160))
            k_ = min((cell - 6) / m.width, (h - 4) / m.height); m = m.resize((round(m.width * k_), round(m.height * k_)), Image.LANCZOS); im.paste(m, (x + (cell - m.width) // 2, y + (h - m.height) // 2))
        dr.text((x + cell // 2, y + h + lab // 2 - 2), (labels or {}).get(i, i), fill=(60, 55, 50), font=font, anchor="mm")
    im.save(out, quality=88); return im


if __name__ == "__main__":
    a = argparse.ArgumentParser(); a.add_argument("out"); a.add_argument("--dir"); a.add_argument("--ids", default=""); a.add_argument("--cols", type=int, default=6); a.add_argument("--cell", type=int, default=300); a.add_argument("--stick", action="store_true"); a = a.parse_args()
    T = templates.load(); sheet(a.out, [i for i in a.ids.split(",") if i] or list(T), a.dir, a.cols, a.cell, a.stick, T)
