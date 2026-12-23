"""The app's templates: 2D joints (promo/public/poses.json, the export of pose-core's BuiltInPoses) plus the authoring
angles parsed from the Kotlin DSL."""
import json, os, re
from pathlib import Path
from assets import HERE
REPO = HERE.parents[1]
POSES_JSON = Path(os.environ.get("POSES_JSON", REPO / "promo/public/poses.json"))
LIBRARY = Path(os.environ.get("POSE_LIBRARY", REPO / "pose-core/src/main/kotlin/com/poseit/app/pose/library"))


def load():
    figure = lambda f: dict(unit=f["unit"], points=f["joints"])
    poses = json.load(open(POSES_JSON, encoding="utf8"))["poses"]
    return {p["id"]: dict(id=p["id"], name=p["name"], category=p["category"], aspect=p["frameAspect"], figures=[figure(f) for f in p["figures"]]) for p in poses}


def _calls(block, name):
    m = re.search(name + r"\(([^)]*)\)", block)
    if not m: return None
    out, pos = {}, 0
    keys = {"leftArm": ("upper", "fore"), "rightArm": ("upper", "fore"), "leftLeg": ("thigh", "shin"), "rightLeg": ("thigh", "shin")}[name]
    for a in m.group(1).split(","):
        a = a.strip()
        if "=" in a:
            k, v = [x.strip() for x in a.split("=")]
        else:
            k, v = keys[pos], a; pos += 1
        out[k] = float(v.rstrip("f"))
    return out


def dsl():
    out = {}
    for f in sorted(LIBRARY.glob("*Poses.kt")):
        t = re.sub(r"//.*", "", f.read_text(encoding="utf8"))
        for part in re.split(r"(?=\bpose\(\")", t)[1:]:
            pid = re.match(r'pose\("([^"]+)"', part).group(1)
            figs = []
            for fb in re.split(r"(?=\bfigure\()", part)[1:]:
                d = {}
                for k in ("facing", "torsoLean", "torsoLength", "shoulderTilt", "hipTilt", "headTilt", "headYaw", "headPitch"):
                    m = re.search(r"\b" + k + r"\s*=\s*(-?[\d.]+)f", fb)
                    if m: d[k] = float(m.group(1))
                for k in ("leftArm", "rightArm", "leftLeg", "rightLeg"):
                    c = _calls(fb, k)
                    if c: d[k] = c
                figs.append(d)
            out[pid] = figs
    return out
