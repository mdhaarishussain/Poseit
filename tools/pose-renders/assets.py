"""Reads the CC0 MakeHuman base mesh, morph targets, rig and weights (file formats only, own loader).

Set MAKEHUMAN_DATA to the `makehuman/data` folder of a MakeHuman checkout.
World used everywhere in these scripts: metres, X = image right, Y = away from the camera, Z = up.
A person at rest looks at the camera (-Y); their LEFT side is +X.
"""
import gzip, json, os, pickle, hashlib
from pathlib import Path
import numpy as np

HERE = Path(__file__).resolve().parent
DATA = Path(os.environ.get("MAKEHUMAN_DATA", HERE / "makehuman-data"))
WORK = Path(os.environ.get("POSE_RENDER_WORK", HERE / "work"))
WORK.mkdir(parents=True, exist_ok=True)


def mh_to_world(v):
    """MakeHuman: decimetres, Y up, Z forward -> metres, Z up, facing -Y."""
    v = np.asarray(v, float) * 0.1
    return np.stack([v[..., 0], -v[..., 2], v[..., 1]], -1)


def load_obj(path):
    vs, vts, faces, ftex, groups = [], [], [], [], []
    group = "body"
    names = {}
    for line in open(path, encoding="utf8"):
        p = line.split()
        if not p:
            continue
        if p[0] == "v":
            vs.append([float(x) for x in p[1:4]])
        elif p[0] == "vt":
            vts.append([float(x) for x in p[1:3]])
        elif p[0] == "g":
            group = p[1]
        elif p[0] == "f":
            idx = [q.split("/") for q in p[1:]]
            faces.append([int(q[0]) - 1 for q in idx])
            ftex.append([int(q[1]) - 1 if len(q) > 1 and q[1] else 0 for q in idx])
            groups.append(names.setdefault(group, len(names)))
    return dict(v=np.array(vs), vt=np.array(vts) if vts else np.zeros((1, 2)), f=faces, ft=ftex,
                g=np.array(groups), names={v: k for k, v in names.items()})


_BASE = None


def base():
    global _BASE
    if _BASE is None:
        cache = WORK / "base.pkl"
        if cache.exists():
            _BASE = pickle.load(open(cache, "rb"))
        else:
            _BASE = load_obj(DATA / "3dobjs/base.obj")
            pickle.dump(_BASE, open(cache, "wb"))
    return _BASE


def target(name):
    path = DATA / "targets" / (name + ".target")
    idx, off = [], []
    for line in open(path, encoding="utf8"):
        if line.startswith("#"):
            continue
        p = line.split()
        if len(p) == 4:
            idx.append(int(p[0])); off.append([float(x) for x in p[1:]])
    return np.array(idx, int), np.array(off, float).reshape(-1, 3)


def morph(weights):
    v = base()["v"].copy()
    for name, w in weights.items():
        if abs(w) < 1e-6:
            continue
        i, d = target(name)
        v[i] += d * w
    return v


def rig():
    return json.load(open(DATA / "rigs/default.mhskel"))


def rig_weights():
    return json.load(open(DATA / "rigs/default_weights.mhw"))["weights"]
