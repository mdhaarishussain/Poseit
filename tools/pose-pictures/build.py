"""Writes poses.json: one finished prompt per pose, from texts.py (what the body does), cast.py (who), the pose library
(geometry, camera) and the rendered picture of the pose (framing). Checks the words against the geometry first.

    python build.py            check, then write poses.json
    python build.py --check    only check
    python build.py --cast     who is in the library, as a table

Needs Pillow and numpy. Raise PROMPT_VERSION whenever the wording changes, so that each picture's record in
sources.json says which words made it."""
import io
import json
import re
import sys
from collections import Counter

import numpy as np
from PIL import Image

import cast
import common
import texts

PROMPT_VERSION = 1
SIZE = {"portrait": (1152, 1536), "landscape": (1536, 1152)}
HEIGHT = dict(GROUND="just above the floor", KNEE="knee", WAIST="waist", CHEST="chest", EYE="eye", HIGH="directly overhead, looking straight down")
COUNT = {1: "one person", 2: "exactly two people", 3: "exactly three people", 4: "exactly four people"}
WORD = {2: "two", 3: "three", 4: "four"}

STYLE = (
    "A real-looking photograph, as if taken by a good portrait photographer: natural, soft daylight from the left, gentle "
    "shadows, true colours, sharp focus on the {people}, real skin with pores and small flaws, real fabric with folds, hair with single "
    "strands. Warm, friendly and unposed in feeling. Not a drawing, not a 3D render, no beauty filter, no heavy retouching.")
RULES = (
    "Everybody is an invented adult and resembles no real or famous person. Modest everyday clothes that cover shoulders, "
    "chest and stomach, without logos, prints or lettering. Natural hands with five fingers each, two arms and two legs per person, no "
    "extra limbs, no fused fingers. No text, no brands, no watermark, no border, no other people, nothing in the background that draws the eye.")


def cameras():
    """id -> camera height and, per person, the angles of body and head as the pose library states them."""
    def number(block, name):
        m = re.search(rf"\b{name}\s*=\s*(-?[\d.]+)f", block)
        return float(m.group(1)) if m else 0.0
    out = {}
    for f in sorted(common.LIBRARY.glob("*Poses.kt")):
        for part in re.split(r"(?=\bpose\(\")", f.read_text(encoding="utf8"))[1:]:
            figures = re.split(r"(?=\bfigure\()", part)[1:]
            out[re.match(r'pose\("([^"]+)"', part).group(1)] = dict(
                height=re.search(r"camera\(\s*CameraHeight\.(\w+)", part).group(1),
                facing=[number(b, "facing") for b in figures],
                head=[{k: number(b, k) for k in ("headYaw", "headTilt")} for b in figures])
    return out


def extent(pid):
    """What the people and the things they touch cover in the rendered picture: left, top, right, bottom in percent."""
    a = np.asarray(Image.open(io.BytesIO(common.rendered(pid, cut=True))).convert("RGBA"))[..., 3] > 128
    x, y = np.where(a.any(0))[0], np.where(a.any(1))[0]
    return [round(100 * v) for v in (x[0] / a.shape[1], y[0] / a.shape[0], (x[-1] + 1) / a.shape[1], (y[-1] + 1) / a.shape[0])]


def side(fig, left, aspect):
    """Where the left (or right) arm and leg are in the picture, or None when the person stands side-on."""
    j = fig["joints"]
    d = (j["LEFT_SHOULDER"][0] - j["RIGHT_SHOULDER"][0]) * aspect / fig["unit"]
    if abs(d) < .5: return None
    return "right" if (d > 0) == left else "left"


def limb(label, text, where):
    return f"- {label}{f' (on the {where} side of the picture)' if where else ''}: {text}."


def person_lines(p, fig, aspect, title):
    out = [f"{title}: {p['body']}."]
    for part in ("arm", "leg"):
        for s in ("left", "right"):
            t = p[f"{s}_{part}"]
            if not t: continue
            where = side(fig, s == "left", aspect)
            if p.get("sides"): out.append(f"- Own {s} {part} ({p['sides'][0 if s == 'left' else 1]}): {t}.")
            else: out.append(limb(f"Own {s} {part}", t, where))
    out.append(f"- Head and eyes: {p['head']}.")
    return out


def frame(pid, t, tpl, cam):
    l, top, r, b = extent(pid); n = len(tpl["figures"]); land = tpl["frameAspect"] > 1
    if t["cut"] and pid != "selfie_high_angle": top = max(top, 4)      # a rendered bun may touch the top edge, a head shouldn't
    heads = [f["joints"]["NOSE"] for f in tpl["figures"]]
    where = "; ".join(f"{'face' if n == 1 else p['tag'] + ', face'} {round(100 * h[0])}% across from the left edge and {round(100 * h[1])}% down from the top" for p, h in zip(t["people"], heads))
    fmt = "Landscape format 4:3, wider than tall" if land else "Portrait format 3:4, taller than wide"
    w, h = SIZE["landscape" if land else "portrait"]
    s = [f"{fmt}, {w} x {h} pixels."]
    if t["cut"]: s.append(f"The {'person is' if n == 1 else 'people are'} {t['cut']}." if t["cut"].startswith("cut off") else t["cut"][0].upper() + t["cut"][1:] + ".")
    else: s.append(f"Everybody is completely in the picture from the hair to the soles of the shoes, nothing is cut off." if n > 1 else "The whole person is in the picture from the hair to the soles of the shoes, nothing is cut off.")
    things = "The person with everything they touch" if n == 1 else "The group with everything they touch"
    s.append(f"{things} fills the area from {l}% to {r}% across and from {top}% to {b}% down. {where[0].upper() + where[1:]}.")
    k = HEIGHT[cam["height"]]
    if cam["height"] == "HIGH" and pid != "floor_overhead_lie": k = "a little above eye level, looking slightly down"
    elif cam["height"] in ("KNEE", "WAIST", "CHEST", "EYE"): k = f"about {k} height"
    s.append(f"Camera: {k}, exactly the height, distance and direction of the reference picture, normal lens without distortion.")
    return " ".join(s)


def prompt(pid, tpl, cam):
    t = texts.T[pid]; n = len(tpl["figures"]); who = "person" if n == 1 else "people"
    refs = "one plain, computer-drawn figure" if n == 1 else f"{WORD[n]} plain, computer-drawn figures"
    lines = [
        f"Make one photograph of {COUNT[n]} in the pose of the attached reference picture.", "",
        f"THE REFERENCE PICTURE shows {refs}. Match the reference picture's pose and framing exactly: the same position of the body, the same arm and the same leg doing the same thing, the same direction of the head, "
        "the same objects, the same camera height, distance and crop. Never mirror it. Take nothing else from it: not the face, hair, skin colour, clothes, colours or the smooth, drawn look.", "",
        "WHO"]
    for p in t["people"]: lines.append(f"- {p['tag'] + ': ' + cast.CAST[p['who']] if n > 1 else cast.CAST[p['who']][0].upper() + cast.CAST[p['who']][1:]}. Wears: {p['wear']}.")
    lines += ["", f"POSE. \"Own left\" and \"own right\" are the {'person' if n == 1 else 'people'}'s own sides; \"left edge\" and \"right edge\" are the edges of the picture as you look at it."]
    for p, f in zip(t["people"], tpl["figures"]): lines += person_lines(p, f, tpl["frameAspect"], p.get("tag", "Body"))
    if t["objects"]: lines.append(f"Objects: {t['objects']}. Same place and size as in the reference picture.")
    if t["note"]: lines.append(t["note"])
    lines += ["", "FRAME. " + frame(pid, t, tpl, cam), "", f"PLACE. {t['place'][0].upper() + t['place'][1:]}.", "", "STYLE. " + STYLE.format(people=who), "", "RULES. " + RULES]
    return "\n".join(lines)


# ---------------------------------------------------------------- checking the words against the geometry
def edges(text, skip="elbow|bag|jacket|shin"):
    """The picture edges a text names, without those that belong to a phrase about an elbow or an object."""
    found = set()
    for clause in re.split(r"[;,]", text):
        if re.search(skip, clause) and not re.search(r"\b(hand|foot|arm|reach|stretch|forearm)", clause): continue
        found |= set(re.findall(r"toward the (?:top |bottom )?(left|right) (?:edge|corner)", clause))
    return found


def check(tpls, cams):
    bad = []
    say = lambda pid, k, m: bad.append(f"{pid} [{k + 1}]: {m}")
    for pid in tpls:
        t = texts.T.get(pid)
        if not t: bad.append(f"{pid}: no text"); continue
        figs = tpls[pid]["figures"]; a = tpls[pid]["frameAspect"]
        if len(figs) != len(t["people"]): bad.append(f"{pid}: {len(t['people'])} people described, the pose has {len(figs)}"); continue
        for k, (p, f) in enumerate(zip(t["people"], figs)):
            J = {n: (v[0] * a / f["unit"], v[1] / f["unit"]) for n, v in f["joints"].items()}; face = cams[pid]["facing"][k]; head = cams[pid]["head"][k]
            inside = lambda n: 0 <= f["joints"][n][0] <= 1 and 0 <= f["joints"][n][1] <= 1
            shown = side(f, True, a)
            m = re.search(r"turned (?:only |slightly |just )*(?:about (\d+) degrees )?(?:so .*?)?toward the (left|right) edge", p["body"])
            if m and abs(face) < 100:
                if (m.group(2) == "right") != (face > 0): say(pid, k, f"body turned to the {m.group(2)}, the pose faces {face}")
                if m.group(1) and abs(int(m.group(1)) - abs(face)) > 12 and not p.get("sides"): say(pid, k, f"body turned {m.group(1)} degrees, the pose faces {face}")
            for s in ("LEFT", "RIGHT"):
                arm, leg = p[f"{s.lower()}_arm"], p[f"{s.lower()}_leg"]; S, E, W = (J[f"{s}_{n}"] for n in ("SHOULDER", "ELBOW", "WRIST")); H, K, A = (J[f"{s}_{n}"] for n in ("HIP", "KNEE", "ANKLE"))
                for t_ in (arm, leg):
                    if t_ and (m := re.match(r"the (near|far) (arm|leg)", t_)):
                        near = (s == "RIGHT") == (face > 0)
                        if near != (m.group(1) == "near"): say(pid, k, f"{s} {m.group(2)} is not the {m.group(1)} one")
                if shown is None and arm and not p.get("sides") and not re.match(r"the (near|far)", arm): say(pid, k, f"{s} arm: side-on, so say near or far")
                if arm and inside(f"{s}_WRIST"):
                    up = S[1] - W[1]
                    hand = re.sub(r"raised (?:near |far )?(?:knee|shin)|wider than the shoulder|from the shoulder|this shoulder[^,;]*", "", arm)
                    high = re.search(r"\b(raised|high|above|thrown|stretched up|up and out|upright|goalpost|cheek|jaw|chin|neck|collar|head|hair|shoulder|chest)\b", hand)
                    if up > .3 and not re.search(r"\b(raised|high|above|thrown|up)\b", arm): say(pid, k, f"{s} hand is {up:.1f} above the shoulder, the text does not lift it")
                    if up < -.75 and high and not re.search(r"shoulder and elbow|hidden|partner|elbow|shoulder of|front of the shoulder", arm): say(pid, k, f"{s} hand hangs at {up:.1f}, the text says '{high.group(0)}'")
                    dx = W[0] - S[0]; e = edges(arm)
                    if abs(dx) > .4 and len(e) == 1 and ("right" in e) != (dx > 0): say(pid, k, f"{s} hand goes {dx:+.1f} across, the text says {e}")
                if leg:
                    dx = max(A[0] - H[0], K[0] - H[0], key=abs); e = edges(leg, "elbow")
                    if abs(dx) > .3 and len(e) == 1 and ("right" in e) != (dx > 0): say(pid, k, f"{s} leg goes {dx:+.1f} across, the text says {e}")
                    if A[1] - H[1] > 1.6 and re.search(r"off the (floor|ground)|lifted (?:in front|to hip)", leg) and not re.search("jump|MID-AIR", p["body"]): say(pid, k, f"{s} foot is on the ground")
            for key, word in (("headYaw", "turned"), ("headTilt", "tilted")):
                v = head[key]; m = re.search(word + r"[^,;]*?toward the (left|right) edge", p["head"])
                if m and abs(v) >= 3 and abs(face) < 100 and (m.group(1) == "right") != (v > 0): say(pid, k, f"head {word} to the {m.group(1)}, the pose has {key} {v}")
        legs = [p["left_leg"] for p in t["people"]]
        if t["cut"] and "legs are not in" in t["cut"] and any(legs): bad.append(f"{pid}: legs described but cut off")
        if not t["cut"] and not all(legs): bad.append(f"{pid}: full body without legs")
    return bad


def table():
    c = Counter(p["who"] for t in texts.T.values() for p in t["people"]); n = sum(c.values()); show = lambda name, f: print(f"{name:22s}", ", ".join(f"{k} {v} ({100 * v // n}%)" for k, v in sorted(f.items(), key=lambda x: -x[1])))
    group = lambda f: Counter(f(w) for w in c.elements())
    print(n, "people in", len(texts.T), "pictures,", len(c), "different ones")
    show("gender", group(lambda w: "women" if w[0] == "w" else "men"))
    show("origin", group(lambda w: re.sub("Sikh", "South Asian", re.match(r"an? (.*?) (?:wo)?man", cast.CAST[w]).group(1))))
    show("age", group(lambda w: f"{int(re.search(r'about (\d+)', cast.CAST[w]).group(1)) // 10 * 10}s"))
    show("build", group(lambda w: "large" if re.search("plus-size|heavy|broad|soft belly|sturdy", cast.CAST[w]) else "slim" if re.search("slim|petite", cast.CAST[w]) else "average or athletic"))


def main():
    tpls, cams = common.templates(), cameras()
    if "--cast" in sys.argv: return table()
    bad = check(tpls, cams)
    print("\n".join(bad) or f"{len(tpls)} poses: words and geometry agree")
    if bad: sys.exit(1)
    if "--check" in sys.argv: return
    poses = []
    for pid, tpl in tpls.items():
        o = "landscape" if tpl["frameAspect"] > 1 else "portrait"
        poses.append(dict(id=pid, name=tpl["name"], people=len(tpl["figures"]), orientation=o, size=list(SIZE[o]), file=f"{pid}.png",
                          reference=f"app/src/main/assets/pose_samples/{pid}.webp", objects=bool(texts.T[pid]["objects"]), cast=[p["who"] for p in texts.T[pid]["people"]], prompt=prompt(pid, tpl, cams[pid])))
    common.PROMPTS.write_text(json.dumps(dict(promptVersion=PROMPT_VERSION, poses=poses), indent=1, ensure_ascii=False) + "\n", encoding="utf8")
    n = [len(p["prompt"].split()) for p in poses]
    print(f"wrote {common.PROMPTS.name}: {len(poses)} prompts, {min(n)} to {max(n)} words")


if __name__ == "__main__": main()
