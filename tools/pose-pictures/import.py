"""Looks at the generated pictures in out/, says which ones fit, and puts the good ones into the app.

    python import.py                   look only: review/sheet-*.jpg, review/report.json; the app is not touched
    python import.py --apply           put every picture marked "pass" into the app
    python import.py --apply --accept a,b    also these, which you have looked at yourself
    python import.py --unmirror        turn pictures that came out mirrored round again before judging them
    python import.py --undo a,b        put the rendered pictures of these poses back ("--undo all": every one)

Each picture is measured with the pose model the app uses and compared with the pose and with the rendered picture:
number of people, direction of every arm and leg, head, framing, left and right. "pass" fits, "look" needs your eyes,
"redo" is wrong. Needs `pip install mediapipe pillow` (numpy and OpenCV come with it)."""
import argparse
import io
import itertools
import json
import math
import os
import urllib.request
from pathlib import Path

import cv2
import mediapipe as mp
import numpy as np
from mediapipe.tasks.python import BaseOptions, vision
from PIL import Image, ImageDraw, ImageFont, ImageOps

import common

# joint -> its number in MediaPipe's pose model
LM = dict(NOSE=0, LEFT_EAR=7, RIGHT_EAR=8, LEFT_SHOULDER=11, RIGHT_SHOULDER=12, LEFT_ELBOW=13, RIGHT_ELBOW=14, LEFT_WRIST=15, RIGHT_WRIST=16,
          LEFT_HIP=23, RIGHT_HIP=24, LEFT_KNEE=25, RIGHT_KNEE=26, LEFT_ANKLE=27, RIGHT_ANKLE=28)
BODY = [n for n in LM if "EAR" not in n]
LIMBS = {f"{s} {name}": (f"{s.upper()}_{a}", f"{s.upper()}_{b}") for s in ("left", "right")
         for name, a, b in (("upper arm", "SHOULDER", "ELBOW"), ("forearm", "ELBOW", "WRIST"), ("thigh", "HIP", "KNEE"), ("lower leg", "KNEE", "ANKLE"))}
OTHER = lambda n: n.replace("LEFT", "*").replace("RIGHT", "LEFT").replace("*", "RIGHT")

# limits, set with the rendered pictures (all pass) and with wrong, mirrored and badly cropped ones (see README)
LIMB_LOOK, LIMB_REDO = 30, 60        # degrees one arm or leg may be off
MEAN_LOOK, MEAN_REDO = 14, 24        # degrees on average
JOINT_LOOK, JOINT_REDO = 5.0, 9.0    # average distance of the joints in percent of the picture height, after cropping
HEAD_LOOK = .22                      # sideways turn of the head: nose to ears in body units
SHORT, QUALITY, MAX_KB = 720, 82, 90
MODEL_URL = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_full/float16/latest/pose_landmarker_full.task"
COLOURS = dict(redo=(196, 43, 28), look=(214, 140, 0), **{"pass": (32, 140, 70)})


def model():
    """The app's own pose model: from the last build, from POSE_MODELS, or downloaded once."""
    name = "pose_landmarker_full.task"; kept = common.REVIEW / name
    for d in (common.REPO / "app/src/main/assets/models", Path(os.environ.get("POSE_MODELS", common.REVIEW)), common.REVIEW):
        if (d / name).exists(): return str(d / name)
    print("Downloading the pose model (9 MB) ..."); common.REVIEW.mkdir(exist_ok=True); urllib.request.urlretrieve(MODEL_URL, kept); return str(kept)


class Detector:
    def __init__(self): self.path, self.made = model(), {}

    def look(self, rgb, people):
        if people not in self.made:
            self.made[people] = vision.PoseLandmarker.create_from_options(vision.PoseLandmarkerOptions(base_options=BaseOptions(model_asset_path=self.path), num_poses=people, min_pose_detection_confidence=.4, output_segmentation_masks=True))
        r = self.made[people].detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.ascontiguousarray(rgb)))
        return [(lms, mask.numpy_view().squeeze()) for lms, mask in zip(r.pose_landmarks, r.segmentation_masks or [])]

    def __call__(self, rgb, figs, aspect):
        """Everybody in the picture: [(joints in units of the picture height, how visible each is, mask)]. People who hold
        each other are easily missed in the whole picture, so missing ones are looked for again where they should be."""
        H, W = rgb.shape[:2]; found = []

        def add(part, x, y):
            h, w = part.shape[:2]
            for lms, mask in self.look(part, len(figs) + 2 if part is rgb else 2):
                p = {n: ((lms[i].x * w + x) / H, (lms[i].y * h + y) / H) for n, i in LM.items()}
                if any(np.mean([math.dist(p[n], q[n]) for n in BODY]) < (.02 if part is rgb else .05) for q, _, _ in found): continue      # the same person twice
                if part is not rgb: whole = np.zeros((H, W), np.float32); whole[y:y + h, x:x + w] = cv2.resize(mask.astype(np.float32), (w, h)); mask = whole
                found.append((p, {n: lms[i].visibility for n, i in LM.items()}, mask))

        add(rgb, 0, 0)
        for f in figs if 0 < len(found) < len(figs) else []:
            q = np.clip([f["points"][n] for n in f["inside"]] / np.array([aspect, 1]), 0, 1); m = .6 * f["unit"]
            x0, y0, x1, y1 = np.clip([*(q.min(0) - m), *(q.max(0) + m)], 0, 1) * [W, H, W, H]
            if len(found) < len(figs): add(rgb[int(y0):int(y1), int(x0):int(x1)], int(x0), int(y0))
        return found


def target(tpl):
    a = tpl["frameAspect"]
    return [dict(points={n: (v[0] * a, v[1]) for n, v in f["joints"].items()}, unit=f["unit"], inside={n for n, v in f["joints"].items() if 0 <= v[0] <= 1 and 0 <= v[1] <= 1}) for f in tpl["figures"]]


def mirrored(people, aspect):
    return [({n: (aspect - p[OTHER(n)][0], p[OTHER(n)][1]) for n in p}, {n: v[OTHER(n)] for n in v}, m[:, ::-1]) for p, v, m in people]


def assign(people, figs):
    """The people in the order of the pose's figures (None where nobody was found), by the smallest distance after centring and scaling."""
    best = None; k = min(len(people), len(figs))
    if not k: return [None] * len(figs)
    for who in itertools.permutations(range(len(people)), k):
        for where in itertools.combinations(range(len(figs)), k):
            pairs = [(people[w][0], figs[f]) for w, f in zip(who, where)]; P = np.array([p[n] for p, f in pairs for n in BODY if n in f["inside"]]); T = np.array([f["points"][n] for p, f in pairs for n in BODY if n in f["inside"]])
            h, o = fit(P, T); e = np.linalg.norm((P - o) / h - T, axis=1).mean()
            if best is None or e < best[0]: best = (e, who, where)
    out = [None] * len(figs)
    if best:
        for w, f in zip(best[1], best[2]): out[f] = people[w]
    return out


def fit(P, T, tallest=None, size=None, aspect=None):
    """The crop window (height h, corner o) that lays the joints P of the picture onto the joints T of the frame; stays inside the picture."""
    p, t = P - P.mean(0), T - T.mean(0); h = float((p * t).sum() / max((t * t).sum(), 1e-6)); h = max(h, .05)
    if tallest: h = tallest if h > .94 * tallest else max(h, .6 * tallest)
    o = P.mean(0) - h * T.mean(0)
    if size: o = np.clip(o, 0, np.maximum(0, np.array(size) - h * np.array([aspect, 1])))
    return h, o


def angle(p, a, b):
    return math.degrees(math.atan2(p[b][0] - p[a][0], p[b][1] - p[a][1]))


def apart(x, y):
    d = abs(x - y) % 360; return min(d, 360 - d)


def measure(people, figs, ref, aspect, size):
    """Best crop, and how far the picture is from the pose. ref: what the model sees in the rendered picture; a limb only
    counts as wrong when it differs from the pose AND from that, so the model's own habits do not count."""
    who = assign(people, figs); have = [(p, f, r) for p, f, r in zip(who, figs, ref) if p]
    if not have: return None
    P = np.array([p[0][n] for p, f, r in have for n in BODY if n in f["inside"]]); T = np.array([(r[0] if r else f["points"])[n] for p, f, r in have for n in BODY if n in f["inside"]])
    h, o = fit(P, T, min(size[1], size[0] / aspect), size, aspect)
    if len(have) < len(figs): h = min(size[1], size[0] / aspect); o = (np.array(size) - h * np.array([aspect, 1])) / 2      # somebody was missed: keep the whole picture
    off, dist, head = {}, [], []
    for k, (p, f, r) in enumerate(have):
        q = {n: (np.array(v) - o) / h for n, v in p[0].items()}; tag = f"person {who.index(p) + 1}, " if len(figs) > 1 else ""
        dist += [min(math.dist(q[n], f["points"][n]), math.dist(q[n], r[0][n]) if r else 9) for n in BODY if n in f["inside"]]
        for name, (a, b) in LIMBS.items():
            if a in f["inside"] and b in f["inside"] and math.dist(f["points"][a], f["points"][b]) > .25 * f["unit"]:
                d = apart(angle(q, a, b), angle(f["points"], a, b)); d = min(d, apart(angle(q, a, b), angle(r[0], a, b))) if r else d
                sure = min(p[1][a], p[1][b]) > .6 and (not r or min(r[1][a], r[1][b]) > .6); off[tag + name] = (d, sure)
        turn = lambda j: (j["NOSE"][0] - (j["LEFT_EAR"][0] + j["RIGHT_EAR"][0]) / 2) / f["unit"]
        if r: head.append((abs(turn(q) - turn(r[0])), tag))
    d = [x[0] for x in off.values()]
    return dict(h=h, o=o, who=who, off=off, mean=float(np.mean(d)) if d else 0.0, joint=100 * float(np.mean(dist)), head=[t for v, t in head if v > HEAD_LOOK])


def people_mask(rgb, people):
    """The people cut out: the pose model's soft mask, sharpened along the edges in the picture."""
    if not people: return np.zeros(rgb.shape[:2], bool)
    m = np.max([cv2.resize(p[2].astype(np.float32), rgb.shape[1::-1]) for p in people], 0); w = rgb.shape[1]; k = np.ones((max(3, w // 60),) * 2, np.uint8)
    sure, may = cv2.erode((m > .9).astype(np.uint8), k), cv2.dilate((m > .15).astype(np.uint8), k, iterations=2)
    g = np.where(may == 0, cv2.GC_BGD, np.where(sure == 1, cv2.GC_FGD, np.where(m > .5, cv2.GC_PR_FGD, cv2.GC_PR_BGD))).astype(np.uint8)
    if not sure.any() or may.all(): return m > .5
    cv2.grabCut(cv2.cvtColor(rgb, cv2.COLOR_RGB2BGR), g, None, np.zeros((1, 65)), np.zeros((1, 65)), 5, cv2.GC_INIT_WITH_MASK)
    n, lab, stat, _ = cv2.connectedComponentsWithStats(((g == 1) | (g == 3)).astype(np.uint8))
    return np.isin(lab, [i for i in range(1, n) if stat[i, 4] > .01 * stat[1:, 4].sum()])      # no crumbs


def cut_picture(rgb, mask):
    """RGBA with a soft edge that starts one pixel inside, so that no background shines through."""
    a = cv2.GaussianBlur(cv2.erode(mask.astype(np.float32), np.ones((3, 3), np.uint8)), (0, 0), 1.0); rgb = rgb.copy(); rgb[a == 0] = 0
    return Image.fromarray(np.dstack([rgb, (a * 255).round().astype(np.uint8)]), "RGBA")


def judge(pose, tpl, rgb, see, unmirror):
    """Returns the report entry and, for pictures that could be measured, the cropped picture and its people."""
    n = pose["people"]; aspect = tpl["frameAspect"]; H, W = rgb.shape[:2]; redo, look, note = [], [], []; e = dict(size=[W, H]); figs = target(tpl)
    if (W > H) != (aspect > 1) and W != H: return dict(e, verdict="redo", why=[f"{'landscape' if W > H else 'portrait'} instead of {pose['orientation']}"]), rgb, []
    render = np.asarray(Image.open(io.BytesIO(common.rendered(pose["id"]))).convert("RGB")); ref = assign(see(render, figs, aspect), figs); people = see(rgb, figs, aspect); size = (W / H, 1.0)
    e.update(people=len(people), expected=n)
    if len(people) > n: redo.append(f"{len(people)} people instead of {n}")
    elif not people: redo.append("nobody recognised")
    elif len(people) < n: look.append(f"only {len(people)} of {n} people recognised: check that everybody is there")
    wrong = redo if len(people) >= n else look      # with somebody missing, the measurements below may mix people up
    m = measure(people, figs, ref, aspect, size)
    if not m: return dict(e, verdict="redo", why=redo), rgb, []
    f = measure(mirrored(people, size[0]), figs, ref, aspect, size); bad = lambda x: x["mean"] / MEAN_LOOK + x["joint"] / JOINT_LOOK
    swapped = bad(m) > 1.2 and bad(f) < .6 * bad(m); perhaps = bad(m) > .4 and bad(f) < .55 * bad(m)      # the second: poses that are almost the same both ways
    if swapped or (perhaps and unmirror):
        if unmirror:
            rgb = np.ascontiguousarray(rgb[:, ::-1]); again = see(rgb, figs, aspect); people, m = (again, measure(again, figs, ref, aspect, size)) if len(again) >= len(people) else (mirrored(people, size[0]), f)
            note.append("was mirrored, turned round")
        else: wrong.append("mirrored: left and right are swapped (--unmirror turns it round)")
    elif perhaps: look.append("perhaps mirrored: compare left and right (--unmirror turns it round)")
    for name, (d, sure) in sorted(m["off"].items(), key=lambda x: -x[1][0]):
        if d > LIMB_LOOK: (wrong if d > LIMB_REDO and sure else look).append(f"{name} {d:.0f} degrees off")
    if m["mean"] > MEAN_LOOK: (wrong if m["mean"] > MEAN_REDO else look).append(f"arms and legs {m['mean']:.0f} degrees off on average")
    if m["joint"] > JOINT_LOOK: (wrong if m["joint"] > JOINT_REDO else look).append(f"body sits {m['joint']:.0f}% off its place in the frame")
    look += [f"{t}head turned differently" for t in m["head"]]
    x, y = (m["o"] * H).round().astype(int); h = min(int(m["h"] * H), H - y); w = min(round(h * aspect), W - x); crop = rgb[y:y + h, x:x + w]
    if min(w, h) < SHORT: look.append(f"small: {w} x {h} after cropping")
    fitted = np.asarray(Image.fromarray(crop).resize((SHORT, round(SHORT / aspect)) if aspect < 1 else (round(SHORT * aspect), SHORT), Image.LANCZOS)); again = see(fitted, figs, aspect) or people
    mask = people_mask(fitted, again); alpha = np.asarray(Image.open(io.BytesIO(common.rendered(pose["id"], cut=True))).convert("RGBA").resize(fitted.shape[1::-1]))[..., 3] > 128
    rows = np.where(alpha.any(1))[0]; tall, wide = mask.shape
    if rows[0] > .03 * tall and mask[:3].any(0).sum() > .05 * wide: redo.append("head or hands cut off at the top")
    if rows[-1] < .97 * tall and mask[-3:].any(0).sum() > .05 * wide: redo.append("feet cut off at the bottom")
    same = (mask & alpha).sum() / max(1, (mask | alpha).sum())
    e.update(crop=[int(x), int(y), int(w), int(h)], limb_degrees=round(m["mean"], 1), joint_percent=round(m["joint"], 1), outline_match=round(float(same), 2), cut_out="rendered" if pose["objects"] or same < .7 else "generated")
    return dict(e, verdict="redo" if redo else "look" if look else "pass", why=redo + look + note), fitted, mask


def webp(im, limit, **k):
    for q in range(QUALITY, 49, -4):
        b = io.BytesIO(); im.save(b, "WEBP", quality=q, method=6, **k)
        if b.tell() <= limit * 1024: break
    return b.getvalue()


def sheet(rows, file, cols=4, w=400):
    """Contact sheet: rendered picture on the left, generated one on the right, the verdict below."""
    half = w // 2; h = round(half / .75); text = 62; big, small = ImageFont.load_default(15), ImageFont.load_default(12); S = Image.new("RGB", (cols * (w + 12) + 12, -(-len(rows) // cols) * (h + text + 12) + 12), (246, 244, 240)); d = ImageDraw.Draw(S)
    for k, (pid, entry, picture) in enumerate(rows):
        x, y = 12 + k % cols * (w + 12), 12 + k // cols * (h + text + 12)
        for j, im in enumerate((Image.open(io.BytesIO(common.rendered(pid))).convert("RGB"), Image.fromarray(picture))):
            im = ImageOps.contain(im, (half - 2, h)); S.paste(im, (x + j * half + (half - im.width) // 2, y + (h - im.height) // 2))
        c = COLOURS[entry["verdict"]]; d.rectangle([x - 3, y - 3, x + w + 2, y + h + text], outline=c, width=3); d.text((x + 4, y + h + 3), f"{entry['verdict'].upper()}  {pid}", fill=c, font=big)
        for r, line in enumerate(entry["why"][:3]): d.text((x + 4, y + h + 21 + 13 * r), line[:66], fill=(60, 55, 50), font=small)
    S.save(file, quality=88)


def apply(good, made):
    src = dict(note="Pictures listed here were made with an image generator and show people who do not exist. All others are rendered, see tools/pose-renders.", pictures=common.sources()["pictures"])
    for pid, (entry, picture, mask) in good.items():
        (common.SAMPLES / f"{pid}.webp").write_bytes(webp(Image.fromarray(picture), MAX_KB))
        cut = webp(cut_picture(picture, mask), MAX_KB, exact=False) if entry["cut_out"] == "generated" else common.rendered(pid, cut=True); (common.SAMPLES / "cut" / f"{pid}.webp").write_bytes(cut)
        src["pictures"][pid] = dict(made.get(pid) or dict(date=None, generator="image generator", promptVersion=None), cutOut=entry["cut_out"])
    src["pictures"] = {i: src["pictures"][i] for i in common.templates() if i in src["pictures"]}; common.SOURCES.write_text(json.dumps(src, indent=1) + "\n", encoding="utf8")


def undo(ids):
    src = common.sources(); ids = list(src["pictures"]) if ids == ["all"] else [i for i in ids if i in src["pictures"]]
    for i in ids:
        old, cut = common.rendered(i), common.rendered(i, cut=True); (common.SAMPLES / f"{i}.webp").write_bytes(old); (common.SAMPLES / "cut" / f"{i}.webp").write_bytes(cut)
    for i in ids: del src["pictures"][i]
    if src["pictures"]: common.SOURCES.write_text(json.dumps(src, indent=1) + "\n", encoding="utf8")
    elif common.SOURCES.exists(): common.SOURCES.unlink()
    print(f"{len(ids)} rendered pictures are back in the app.")


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--apply", action="store_true"); a.add_argument("--accept", nargs="+", default=[], metavar="ID"); a.add_argument("--unmirror", action="store_true"); a.add_argument("--ids", nargs="+", default=[], metavar="ID"); a.add_argument("--undo", nargs="+", default=[], metavar="ID"); a.add_argument("--dir", type=Path, default=common.OUT, help="where the generated pictures are"); a = a.parse_args()
    split = lambda words: [i for w in words for i in w.split(",") if i]      # "a,b" and "a b": PowerShell turns one into the other
    if a.undo: return undo(split(a.undo))
    poses = {p["id"]: p for p in common.prompts()["poses"]}; tpls = common.templates(); file = lambda i: next((f for f in (a.dir / f"{i}{x}" for x in (".png", ".webp", ".jpg")) if f.exists()), None); ids = [i for i in split(a.ids) or poses if i in poses and file(i)]
    if not ids: return print(f"No pictures in {a.dir}. Make some with generate.py first.")
    see, report, rows, good = Detector(), {}, [], {}; made = json.loads((a.dir / "made.json").read_text(encoding="utf8")) if (a.dir / "made.json").exists() else {}; accept = split(a.accept)
    for i in ids:
        rgb = np.asarray(ImageOps.exif_transpose(Image.open(file(i))).convert("RGB")); entry, picture, mask = judge(poses[i], tpls[i], rgb, see, a.unmirror); report[i] = entry; rows.append((i, entry, picture))
        if len(mask) and (entry["verdict"] == "pass" or i in accept): good[i] = (entry, picture, mask)
        print(f"{entry['verdict']:5s} {i:26s} {'; '.join(entry['why'])}", flush=True)
    common.REVIEW.mkdir(exist_ok=True); [f.unlink() for f in common.REVIEW.glob("sheet-*.jpg")]; rows.sort(key=lambda r: ["redo", "look", "pass"].index(r[1]["verdict"]))
    for k in range(0, len(rows), 20): sheet(rows[k:k + 20], common.REVIEW / f"sheet-{k // 20 + 1}.jpg")
    count = {v: sum(e["verdict"] == v for e in report.values()) for v in ("pass", "look", "redo")}; (common.REVIEW / "report.json").write_text(json.dumps(dict(summary=count, pictures=report), indent=1) + "\n", encoding="utf8")
    print(f"\n{count['pass']} pass, {count['look']} to look at, {count['redo']} to make again. Pictures side by side: {common.REVIEW / 'sheet-1.jpg'}")
    if a.apply: apply(good, made); print(f"{len(good)} pictures are now in the app ({common.SAMPLES}). Build it and look; `python import.py --undo all` takes them out again.")
    elif good: print(f"Nothing was changed. `python import.py --apply` puts the {len(good)} good ones into the app.")


if __name__ == "__main__": main()
