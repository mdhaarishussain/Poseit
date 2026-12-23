"""Builds one person: morphed mesh, a small skeleton (27 body bones + 30 finger bones), skin weights, markers."""
import pickle
import numpy as np
from scipy.spatial import cKDTree
import assets as A
from people import CAST

SIDES = ("L", "R")
FINGERS = [f"f{i}{j}" for i in range(1, 6) for j in range(1, 4)]
BONES = ["pelvis", "spine1", "spine2", "chest", "neck", "head"]
for s in SIDES:
    BONES += [f"clav{s}", f"uarm{s}", f"uarmT{s}", f"farm{s}", f"farmT{s}", f"hand{s}"]
for s in SIDES:
    BONES += [f"thigh{s}", f"thighT{s}", f"shin{s}", f"foot{s}", f"toe{s}"]
for s in SIDES:
    BONES += [f"{f}{s}" for f in FINGERS]
BI = {b: i for i, b in enumerate(BONES)}
PARENT = {"pelvis": None, "spine1": "pelvis", "spine2": "spine1", "chest": "spine2", "neck": "chest", "head": "neck"}
for s in SIDES:
    PARENT.update({f"clav{s}": "chest", f"uarm{s}": f"clav{s}", f"uarmT{s}": f"uarm{s}", f"farm{s}": f"uarmT{s}",
                   f"farmT{s}": f"farm{s}", f"hand{s}": f"farmT{s}", f"thigh{s}": "pelvis", f"thighT{s}": f"thigh{s}",
                   f"shin{s}": f"thighT{s}", f"foot{s}": f"shin{s}", f"toe{s}": f"foot{s}"})
    for i in range(1, 6):
        for j in range(1, 4):
            PARENT[f"f{i}{j}{s}"] = f"hand{s}" if j == 1 else f"f{i}{j-1}{s}"

# rig joint that each bone pivots on
HEADS = {"pelvis": "root____tail", "spine1": "spine04____head", "spine2": "spine02____head", "chest": "spine01____head",
         "neck": "neck01____head", "head": "neck03____tail"}
for s in SIDES:
    HEADS.update({f"clav{s}": f"clavicle.{s}____head", f"uarm{s}": f"upperarm01.{s}____head", f"uarmT{s}": f"upperarm02.{s}____head",
                  f"farm{s}": f"lowerarm01.{s}____head", f"farmT{s}": f"lowerarm02.{s}____head", f"hand{s}": f"wrist.{s}____head",
                  f"thigh{s}": f"upperleg01.{s}____head", f"thighT{s}": f"upperleg02.{s}____head", f"shin{s}": f"lowerleg01.{s}____head",
                  f"foot{s}": f"foot.{s}____head", f"toe{s}": f"toe3-1.{s}____head"})
    for i in range(1, 6):
        for j in range(1, 4):
            HEADS[f"f{i}{j}{s}"] = f"finger{i}-{j}.{s}____head"


def bone_of(rigbone):
    """Which of our bones takes the weights of a MakeHuman rig bone."""
    n, _, s = rigbone.partition(".")
    if n in ("root", "pelvis", "spine05"): return "pelvis"
    if n == "spine04": return "spine1"
    if n == "spine03": return "spine1"
    if n == "spine02": return "spine2"
    if n in ("spine01", "breast"): return "chest"
    if n in ("neck01", "neck02"): return "neck"
    if n == "neck03": return "neck"
    if n in ("clavicle", "shoulder01"): return "clav" + s
    if n == "upperarm01": return "uarm" + s
    if n == "upperarm02": return "uarmT" + s
    if n == "lowerarm01": return "farm" + s
    if n == "lowerarm02": return "farmT" + s
    if n.startswith("wrist") or n.startswith("metacarpal"): return "hand" + s
    if n.startswith("finger"): return "f" + n[6] + n[8] + s
    if n == "upperleg01": return "thigh" + s
    if n == "upperleg02": return "thighT" + s
    if n in ("lowerleg01", "lowerleg02"): return "shin" + s
    if n == "foot": return "foot" + s
    if n.startswith("toe"): return "toe" + s
    return "head"


def rot_axis(axis, ang):
    axis = np.asarray(axis, float); axis = axis / np.linalg.norm(axis)
    K = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
    return np.eye(3) + np.sin(ang) * K + (1 - np.cos(ang)) * K @ K


def rot_between(a, b):
    a = a / np.linalg.norm(a); b = b / np.linalg.norm(b)
    v = np.cross(a, b); c = a @ b
    if np.linalg.norm(v) < 1e-9:
        return np.eye(3)
    return rot_axis(v, np.arctan2(np.linalg.norm(v), c))


class Body:
    """rest: vertices in a NEUTRAL standing rest pose (arms hanging, legs straight, palms to the thighs)."""

    def __init__(self, name):
        spec = CAST[name]
        self.name, self.spec = name, spec
        b = A.base()
        raw = A.morph(spec["morph"])
        v = A.mh_to_world(raw)
        r = A.rig()
        J = {k: v[ix].mean(0) for k, ix in r["joints"].items()}
        # weights
        n = len(v)
        W = np.zeros((n, len(BONES)))
        for rb, pairs in A.rig_weights().items():
            if not pairs:
                continue
            p = np.array(pairs)
            np.add.at(W, (p[:, 0].astype(int), BI[bone_of(rb)]), p[:, 1])
        s = W.sum(1, keepdims=True)
        W = np.where(s > 1e-6, W / np.maximum(s, 1e-9), 0)
        W[s[:, 0] <= 1e-6, BI["head"]] = 1
        # scale to the wanted height
        body_ids = np.arange(13380)
        zmin, zmax = v[body_ids, 2].min(), v[body_ids, 2].max()
        k = spec["height_m"] / (zmax - zmin)
        off = np.array([0, 0, -zmin])
        v = (v + off) * k
        J = {a: (p + off) * k for a, p in J.items()}
        self.W = W
        self.joints0 = np.array([J[HEADS[b_]] for b_ in BONES])
        # end points that are not pivots
        self.tips0 = {}
        for s_ in SIDES:
            self.tips0[f"toe{s_}"] = J[f"toe3-3.{s_}____tail"] if f"toe3-3.{s_}____tail" in J else J[f"toe3-1.{s_}____tail"]
            for i in range(1, 6):
                self.tips0[f"f{i}{s_}"] = J[f"finger{i}-3.{s_}____tail"]
        self.eye0 = {s_: J[f"eye.{s_}____head"] for s_ in SIDES}
        self.v0 = v
        self._to_neutral()

    # -- change the bind pose from the MakeHuman A-pose to arms-down / legs-straight --------------------------
    def _to_neutral(self):
        P = {b: self.joints0[BI[b]].copy() for b in BONES}
        R = {b: np.eye(3) for b in BONES}
        for s in SIDES:
            sx = 1 if s == "L" else -1
            ua, fa, ha = P[f"uarm{s}"], P[f"farm{s}"], P[f"hand{s}"]
            # upper arm straight down (slightly out), forearm in line with a small forward bend, palm to the thigh
            du = ua + np.array([0.10 * sx, 0.0, -1.0]) - ua
            Ru = rot_between(fa - ua, du)
            fdir = Ru @ (ha - fa)
            # twist about the upper arm so the elbow bends straight forward
            u = du / np.linalg.norm(du)
            fp = fdir - (fdir @ u) * u
            want = np.array([0.0, -1.0, 0.0]); want = want - (want @ u) * u
            ang = np.arctan2(np.cross(fp, want) @ u, fp @ want)
            Ru = rot_axis(u, ang) @ Ru
            fdir = Ru @ (ha - fa)
            Rf = rot_between(fdir, u + np.array([0, -0.10, 0])) @ Ru
            # palm normal: from knuckle layout (index 2 -> little 5, and finger direction)
            mid = P[f"f31{s}"]; idx = P[f"f21{s}"]; lit = P[f"f51{s}"]
            fd = Rf @ (mid - ha); fd /= np.linalg.norm(fd)
            across = Rf @ (idx - lit)
            across = across - (across @ fd) * fd
            # index finger in front (-Y): palm faces the thigh
            f_ax = (Rf @ (ha - fa)); f_ax /= np.linalg.norm(f_ax)
            wantA = np.array([0.18 * sx * -1, -1.0, 0]); wantA = wantA - (wantA @ f_ax) * f_ax
            a2 = across - (across @ f_ax) * f_ax
            tw = np.arctan2(np.cross(a2, wantA) @ f_ax, a2 @ wantA)
            Rh = rot_axis(f_ax, tw) @ Rf
            Rft = rot_axis(f_ax, tw * 0.6) @ Rf
            fd = Rh @ (mid - ha)
            Rh = rot_between(fd, f_ax * 1.0 + np.array([0, -0.02, 0])) @ Rh
            R[f"clav{s}"] = rot_axis([0, 1, 0], np.radians(9 if self.spec["gender"] == "f" else 11) * sx)   # relaxed shoulders sit lower than in the A-pose
            R[f"uarm{s}"] = R[f"uarmT{s}"] = Ru
            R[f"farm{s}"] = Rf; R[f"farmT{s}"] = Rft
            for b in [f"hand{s}"] + [f"{f}{s}" for f in FINGERS]:
                R[b] = Rh
            th, sh, ft = P[f"thigh{s}"], P[f"shin{s}"], P[f"foot{s}"]
            Rt = rot_between(sh - th, np.array([0.015 * sx, -0.012, -1.0]))
            # knee axis stays lateral
            Rs = rot_between(Rt @ (ft - sh), np.array([0.008 * sx, 0.018, -1.0])) @ Rt
            R[f"thigh{s}"] = R[f"thighT{s}"] = Rt
            R[f"shin{s}"] = Rs
            toe = self.tips0[f"toe{s}"] - ft
            fdir = np.array([toe[0], toe[1], 0]); wantd = np.array([0.12 * sx, -1.0, 0])
            Rfo = rot_axis([0, 0, 1], np.arctan2(np.cross(fdir, wantd)[2], fdir @ wantd))
            R[f"foot{s}"] = R[f"toe{s}"] = Rfo
        newJ = {}
        for b in BONES:
            p = PARENT[b]
            newJ[b] = P[b].copy() if p is None else newJ[p] + R[p] @ (P[b] - P[p])
        G = np.array([R[b] for b in BONES]); T = np.array([newJ[b] for b in BONES]) - np.einsum("bij,bj->bi", G, self.joints0)
        self.A = G.copy(); self.At = T.copy()
        M = np.einsum("vb,bij->vij", self.W, G); t = self.W @ T
        self.rest = np.einsum("vij,vj->vi", M, self.v0) + t
        tips = {}
        for k, p in self.tips0.items():
            b = BI[k] if k in BI else BI[f"{k[:2]}3{k[2]}"]
            tips[k] = G[b] @ p + T[b]
        self.eyes = {s: G[BI["head"]] @ p + T[BI["head"]] for s, p in self.eye0.items()}
        self.J = np.array([newJ[b] for b in BONES])
        self.tips = tips
        z = min(self.rest[A_FEET, 2].min() for A_FEET in [np.where(self.W[:13380, [BI["footL"], BI["footR"], BI["toeL"], BI["toeR"]]].sum(1) > .5)[0]])
        for arr in (self.rest, self.J):
            arr[..., 2] -= z
        for d in (self.tips, self.eyes):
            for k in d: d[k] = d[k] - np.array([0, 0, z])
        self.At = self.At - np.array([0, 0, z])
        self._match_template()

    # -- nudge limb and torso lengths toward the proportions of the app's pose templates -------------------------
    def _match_template(self):
        r = self.report(); male = self.spec["gender"] == "m"
        want = dict(uarm=.585, farm=.53, thigh=.885, shin=.865)
        torso_k = 1.06
        stretch = {}
        for s in SIDES:
            stretch[f"uarm{s}"] = stretch[f"uarmT{s}"] = want["uarm"] * torso_k / r["uarm"]
            stretch[f"farm{s}"] = stretch[f"farmT{s}"] = want["farm"] * torso_k / r["farm"]
            stretch[f"thigh{s}"] = stretch[f"thighT{s}"] = want["thigh"] * torso_k / r["thigh"]
            stretch[f"shin{s}"] = want["shin"] * torso_k / r["shin"]
        for b in ("pelvis", "spine1", "spine2", "chest"):
            stretch[b] = torso_k
        uniform = {}
        if male:   # template hands are small; keep them natural but not huge
            for s in SIDES:
                for b in [f"hand{s}"] + [f"{f}{s}" for f in FINGERS]: uniform[b] = 0.92
        width = {}
        for s in SIDES:
            width[f"clav{s}"] = 0.85 if male else 0.95
        newJ = {}
        S = {}
        for b in BONES:
            k = stretch.get(b, 1.0)
            S[b] = np.diag([width.get(b, 1.0), 1, k]) if b not in uniform else np.eye(3) * uniform[b]
            p = PARENT[b]
            newJ[b] = self.J[BI[b]].copy() if p is None else newJ[p] + S[p] @ (self.J[BI[b]] - self.J[BI[p]])
        G = np.array([S[b] for b in BONES]); J2 = np.array([newJ[b] for b in BONES])
        T = J2 - np.einsum("bij,bj->bi", G, self.J)
        f = lambda x, b: G[BI[b]] @ x + T[BI[b]]
        self.rest = np.einsum("vij,vj->vi", np.einsum("vb,bij->vij", self.W, G), self.rest) + self.W @ T
        self.tips = {k: f(p, k if k in BI else f"{k[:2]}3{k[2]}") for k, p in self.tips.items()}
        self.eyes = {k: f(p, "head") for k, p in self.eyes.items()}
        self.J = J2
        self.At = np.einsum("bij,bj->bi", G, self.At) + T; self.A = np.einsum("bij,bjk->bik", G, self.A)
        z = self.rest[:13380, 2].min()
        k = self.spec["height_m"] / (self.rest[:13380, 2].max() - z)
        o = np.array([0, 0, z])
        self.rest = (self.rest - o) * k; self.J = (self.J - o) * k
        self.tips = {a: (p - o) * k for a, p in self.tips.items()}
        self.eyes = {a: (p - o) * k for a, p in self.eyes.items()}
        self.A = self.A * k; self.At = (self.At - o) * k; self.k0 = k
        self.rest = self.to_rest(self.v0, self.W)
        r = self.report(); self.unit = r["torso"]

    def to_rest(self, pts, weights):
        """points given in the A-pose build space (v0) -> neutral rest pose"""
        return np.einsum("vij,vj->vi", np.einsum("vb,bij->vij", weights, self.A), pts) + weights @ self.At

    # -- measures in the app's landmark language ---------------------------------------------------------------
    def report(self):
        j = lambda b: self.J[BI[b]]
        d = lambda a, b: np.linalg.norm(j(a) - j(b))
        ms = (j("uarmL") + j("uarmR")) / 2; mh = (j("thighL") + j("thighR")) / 2
        torso = np.linalg.norm(ms - mh)
        return dict(torso=torso, sh=d("uarmL", "uarmR") / 2 / torso, hip=d("thighL", "thighR") / 2 / torso,
                    uarm=d("uarmL", "farmL") / torso, farm=d("farmL", "handL") / torso,
                    hand=np.linalg.norm(self.tips["f3L"] - j("handL")) / torso,
                    thigh=d("thighL", "shinL") / torso, shin=d("shinL", "footL") / torso,
                    height=self.rest[:13380, 2].max() / torso, eyeh=(self.eyes["L"][2] - ms[2]) / torso)


def skin(verts, weights, G, J, P):
    """Linear blend skinning. G: bone world rotations, J: rest pivots, P: posed pivots."""
    T = P - np.einsum("bij,bj->bi", G, J)
    M = np.einsum("vb,bij->vij", weights, G)
    return np.einsum("vij,vj->vi", M, verts) + weights @ T


class Mush:
    """Delta mush: blend skinning, smoothed, with the original surface detail put back. Cures collapsed or bulging
    shoulders, elbows and hips. v0 is the mesh in the A-pose build space."""

    def __init__(self, v0, F, W, it=10):
        import scipy.sparse as sp
        n = len(v0); e = np.array([(f[i], f[(i + 1) % len(f)]) for f in F for i in range(len(f))]); e = np.concatenate([e, e[:, ::-1]])
        M = sp.csr_matrix((np.ones(len(e)), (e[:, 0], e[:, 1])), (n, n)); M.data[:] = 1
        d = np.maximum(np.asarray(M.sum(1)).ravel(), 1); self.M = sp.diags(1 / d) @ M; self.lone = np.asarray(M.sum(1)).ravel() == 0
        self.v0, self.W, self.F, self.it = v0, W, F, it
        self.nb = np.array([M.indices[M.indptr[i]] if M.indptr[i + 1] > M.indptr[i] else i for i in range(n)])
        s = self.smooth(v0); self.delta = np.einsum("vij,vi->vj", self.frames(s), v0 - s)

    def smooth(self, v):
        for _ in range(self.it): v = np.where(self.lone[:, None], v, v * .5 + (self.M @ v) * .5)
        return v

    def frames(self, v):
        from dress import normals
        n = normals(v, self.F); t = v[self.nb] - v; t = t - (t * n).sum(1, keepdims=True) * n
        t /= np.maximum(np.linalg.norm(t, axis=1, keepdims=True), 1e-9)
        return np.stack([t, np.cross(n, t), n], 2)

    def pose(self, A, At, scale):
        """A, At: per-bone affine from the build space to the posed world (rotation parts already scaled)."""
        v = np.einsum("vij,vj->vi", np.einsum("vb,bij->vij", self.W, A), self.v0) + self.W @ At
        s = self.smooth(v)
        return s + np.einsum("vij,vj->vi", self.frames(s), self.delta) * scale


_CACHE = {}


def get(name):
    if name not in _CACHE:
        _CACHE[name] = Body(name)
    return _CACHE[name]
