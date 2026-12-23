"""Lifts the app's 2D pose templates to 3D: finds joint angles, a camera height and body placement so that the
projected joints land on the template, limbs bend the right way, feet stand on the floor and hands touch what
the pose text says. Small batched Levenberg-Marquardt in numpy, no Blender needed."""
import numpy as np
from body import BONES, BI, PARENT, SIDES, FINGERS, skin
import body as body_mod

SOLE = 0.022
NB = 6 + 12 + 10            # bones up to and including the toes
BODY_BONES = BONES[:NB]
# parameter layout of one person
PN = ["tx", "ty", "tz", "rx", "ry", "rz", "sx", "sy", "sz", "hx", "hy", "hz"]
for s in SIDES: PN += [f"cl{s}_up", f"cl{s}_fwd"]
for s in SIDES: PN += [f"sh{s}_x", f"sh{s}_y", f"sh{s}_t", f"el{s}", f"pr{s}", f"wf{s}", f"wd{s}"]
for s in SIDES: PN += [f"hp{s}_x", f"hp{s}_y", f"hp{s}_t", f"kn{s}", f"an{s}", f"ai{s}", f"to{s}"]
PN += ["scale"]
PI = {n: i for i, n in enumerate(PN)}
NP = len(PN)
D2R = np.pi / 180

# mean, sigma, low, high  (degrees)
PRIOR = {"rx": (0, 7), "ry": (0, 7), "rz": (0, 9), "sx": (3, 12), "sy": (0, 10), "sz": (0, 12), "hx": (0, 11), "hy": (0, 14), "hz": (0, 30)}
LIMIT = {"sx": (-30, 75), "sy": (-35, 35), "sz": (-40, 40), "hx": (-55, 45), "hy": (-40, 40), "hz": (-88, 88)}
for s in SIDES:
    m = 1 if s == "L" else -1
    PRIOR.update({f"cl{s}_up": (-2, 6), f"cl{s}_fwd": (0, 9), f"sh{s}_x": (-5, 60), f"sh{s}_y": (6, 60), f"sh{s}_t": (8, 28), f"el{s}": (18, 60),
                  f"pr{s}": (0, 35), f"wf{s}": (0, 16), f"wd{s}": (0, 9),
                  f"hp{s}_x": (-3, 45), f"hp{s}_y": (2, 22), f"hp{s}_t": (-4, 14), f"kn{s}": (6, 60), f"an{s}": (0, 14), f"ai{s}": (0, 8), f"to{s}": (0, 14)})
    LIMIT.update({f"cl{s}_up": (-10, 32), f"cl{s}_fwd": (-22, 28), f"sh{s}_x": (-178, 58), f"sh{s}_y": (-60, 178), f"sh{s}_t": (-80, 95), f"el{s}": (3, 148), f"pr{s}": (-80, 85),
                  f"wf{s}": (-62, 68), f"wd{s}": (-22, 30), f"hp{s}_x": (-128, 28), f"hp{s}_y": (-28, 62), f"hp{s}_t": (-40, 45), f"kn{s}": (1, 152),
                  f"an{s}": (-28, 48), f"ai{s}": (-24, 24), f"to{s}": (-45, 12)})


def expm(v):
    """Batched rotation vectors -> matrices."""
    th = np.linalg.norm(v, axis=-1)[..., None, None]
    x, y, z = v[..., 0], v[..., 1], v[..., 2]; o = np.zeros_like(x)
    K = np.stack([o, -z, y, z, o, -x, -y, x, o], -1).reshape(v.shape[:-1] + (3, 3))
    a = np.where(th > 1e-6, np.sin(th) / np.maximum(th, 1e-9), 1.0)
    b = np.where(th > 1e-6, (1 - np.cos(th)) / np.maximum(th, 1e-9) ** 2, 0.5)
    return np.eye(3) + a * K + b * (K @ K)


def rotax(ax, a):
    v = np.zeros(a.shape + (3,)); v[..., ax] = a
    return expm(v)


class Fig:
    """One person in the solve: body, spec and derived marker/collision data."""

    def __init__(self, who, yaw, base_rot=None):
        self.b = body_mod.get(who); b = self.b
        self.who = who
        self.yaw = yaw
        R = body_mod.rot_axis([0, 0, 1], yaw * D2R)
        self.base = R if base_rot is None else base_rot @ R if False else (R if base_rot is None else np.asarray(base_rot))
        self.J = b.J[:NB]
        self.par = [-1 if PARENT[x] is None else BI[PARENT[x]] for x in BODY_BONES]
        self.off = np.array([self.J[i] - (self.J[p] if p >= 0 else 0) for i, p in enumerate(self.par)])
        self.off[0] = 0
        self.root_rest = self.J[0]
        self.mark = Markers(b)
        self.spheres()

    def fk(self, q):
        """q: (B, NP) angles in radians / metres -> G (B,NB,3,3), P (B,NB,3), scale (B)"""
        B = len(q); p = lambda n: q[:, PI[n]]
        L = np.broadcast_to(np.eye(3), (B, NB, 3, 3)).copy()
        L[:, 0] = self.base @ expm(q[:, 3:6])
        sp = expm(q[:, 6:9] / 3)
        for b_ in ("spine1", "spine2", "chest"): L[:, BI[b_]] = sp
        L[:, BI["neck"]] = expm(q[:, 9:12] * 0.45); L[:, BI["head"]] = expm(q[:, 9:12] * 0.55)
        for s in SIDES:
            m = 1 if s == "L" else -1
            v = np.zeros((B, 3)); v[:, 1] = -m * p(f"cl{s}_up"); v[:, 2] = -m * p(f"cl{s}_fwd")
            L[:, BI[f"clav{s}"]] = expm(v)
            sw = np.zeros((B, 3)); sw[:, 0] = p(f"sh{s}_x"); sw[:, 1] = -m * p(f"sh{s}_y")
            tw = -m * p(f"sh{s}_t")     # positive = inward (elbow crease turns to the belly)
            L[:, BI[f"uarm{s}"]] = expm(sw) @ rotax(2, tw * 0.35)
            L[:, BI[f"uarmT{s}"]] = rotax(2, tw * 0.65)
            L[:, BI[f"farm{s}"]] = rotax(0, -p(f"el{s}"))
            pr = -m * p(f"pr{s}")       # positive = palm turns toward the back / down
            L[:, BI[f"farmT{s}"]] = rotax(2, pr * 0.55)
            # flexion bends the palm toward the forearm
            L[:, BI[f"hand{s}"]] = rotax(2, pr * 0.45) @ rotax(1, m * p(f"wf{s}")) @ rotax(0, -p(f"wd{s}"))
            sw = np.zeros((B, 3)); sw[:, 0] = p(f"hp{s}_x"); sw[:, 1] = -m * p(f"hp{s}_y")
            tw = -m * p(f"hp{s}_t")     # positive = knee turns inward
            L[:, BI[f"thigh{s}"]] = expm(sw) @ rotax(2, tw * 0.4)
            L[:, BI[f"thighT{s}"]] = rotax(2, tw * 0.6)
            L[:, BI[f"shin{s}"]] = rotax(0, p(f"kn{s}"))
            L[:, BI[f"foot{s}"]] = rotax(0, p(f"an{s}")) @ rotax(1, m * p(f"ai{s}"))   # positive an = toes down
            L[:, BI[f"toe{s}"]] = rotax(0, p(f"to{s}"))
        sc = p("scale")
        G = np.empty((B, NB, 3, 3)); P = np.empty((B, NB, 3))
        for i, pa in enumerate(self.par):
            if pa < 0:
                G[:, i] = L[:, i]; P[:, i] = q[:, 0:3]
            else:
                G[:, i] = G[:, pa] @ L[:, i]
                P[:, i] = P[:, pa] + np.einsum("bij,j->bi", G[:, pa], self.off[i]) * sc[:, None]
        return G, P, sc

    def points(self, fk, bones, loc):
        """rigid points: bones (N,), loc rest-space offset from the pivot (N,3) -> (B,N,3)"""
        G, P, sc = fk
        return P[:, bones] + np.einsum("bnij,nj->bni", G[:, bones], loc) * sc[:, None, None]

    def spheres(self):
        b = self.b; u = b.unit; v = b.rest[:13380]; W = b.W[:13380]
        C, R, B, grp = [], [], [], []
        def add(p, r, bone, g):
            C.append(np.asarray(p, float) - b.J[BI[bone]]); R.append(r); B.append(BI[bone]); grp.append(g)
        core = W[:, [BI[x] for x in ("pelvis", "spine1", "spine2", "chest")]].sum(1) > 0.75
        zh = b.J[BI["thighL"]][2]; zs = b.J[BI["uarmL"]][2]
        for t in (-0.08, 0.10, 0.28, 0.46, 0.64, 0.80, 0.93):
            z = zh + t * (zs - zh)
            sel = v[core & (abs(v[:, 2] - z) < 0.022)]
            a = np.percentile(abs(sel[:, 0]), 97); y0, y1 = np.percentile(sel[:, 1], [2, 98])
            r = (y1 - y0) / 2 * 0.96; cy = (y0 + y1) / 2
            bone = "pelvis" if t < 0.2 else "spine1" if t < 0.4 else "spine2" if t < 0.62 else "chest"
            xs = [0] if a - r < 0.015 else [-(a - r), 0, (a - r)]
            for x in xs: add([x, cy, z], r, bone, "torso")
        head = W[:, BI["head"]] > 0.9
        hv = v[head]; top = hv[:, 2].max(); ey = (b.eyes["L"] + b.eyes["R"]) / 2
        add([0, ey[1] + 0.075, ey[2] + 0.02], 0.088, "head", "head")
        add([0, ey[1] + 0.045, ey[2] - 0.055], 0.062, "head", "head")
        nk = b.J[BI["neck"]]; add([0, nk[1] + 0.0, nk[2] + 0.05], 0.055, "neck", "head")
        def limb(b0, b1, ts, g, bone_for=None, shrink=0.95):
            p0, p1 = b.J[BI[b0]], b.J[BI[b1]]; ax = (p1 - p0); L = np.linalg.norm(ax); ax = ax / L
            near = W[:, [BI[x] for x in BODY_BONES if x[:-1] in (b0[:-1], b0[:-1] + "T") and x[-1] == b0[-1]]].sum(1) > 0.5
            vv = v[near]; t_ = (vv - p0) @ ax / L
            for t in ts:
                sel = vv[abs(t_ - t) < 0.06]; c = p0 + ax * t * L
                if len(sel) > 3:
                    dd = sel - p0 - np.outer((sel - p0) @ ax, ax); c = c + dd.mean(0) * 0.7
                    r = np.linalg.norm(sel - c - np.outer((sel - c) @ ax, ax), axis=1).mean() * shrink
                else: r = 0.035
                add(c, r, b0 if bone_for is None else bone_for(t), g)
        for s in SIDES:
            limb(f"uarm{s}", f"farm{s}", (0.35, 0.65, 0.95), f"uarm{s}")
            limb(f"farm{s}", f"hand{s}", (0.15, 0.4, 0.65, 0.9), f"farm{s}")
            h, k = b.J[BI[f"hand{s}"]], (b.J[BI[f"f21{s}"]] + b.J[BI[f"f51{s}"]]) / 2
            add(h + (k - h) * 0.55, 0.026, f"hand{s}", f"hand{s}"); add(k, 0.024, f"hand{s}", f"hand{s}")
            limb(f"thigh{s}", f"shin{s}", (0.2, 0.45, 0.7, 0.93), f"thigh{s}")
            limb(f"shin{s}", f"foot{s}", (0.1, 0.35, 0.6, 0.85), f"shin{s}")
            a, t = b.J[BI[f"foot{s}"]], b.J[BI[f"toe{s}"]]
            add(a + [0, 0.02, -0.03], 0.042, f"foot{s}", f"foot{s}"); add(a * .4 + t * .6 + [0, 0, 0.01], 0.04, f"foot{s}", f"foot{s}")
            add(t + [0, -0.03, 0.005], 0.033, f"toe{s}", f"foot{s}")
        self.sC, self.sR, self.sB, self.sG = np.array(C), np.array(R), np.array(B), np.array(grp)


class Markers:
    """Named surface points on a body: 'hipL', 'cheekR', 'palmL', 'kneeR', ... -> (bone, local offset, normal)."""

    def __init__(self, b):
        self.b = b; self.cache = {}
        v = b.rest[:13380]
        self.v = v; self.W = b.W[:13380]
        self.kin = np.argmax(self.W, 1)

    def surf(self, bones, origin, direction, keep=None):
        """vertex of the given bones that lies furthest along the ray origin->direction (closest to the ray)."""
        d = np.asarray(direction, float); d = d / np.linalg.norm(d)
        sel = np.isin(self.kin, [BI[x] for x in bones])
        vv = self.v[sel] - origin
        t = vv @ d; perp = np.linalg.norm(vv - np.outer(t, d), axis=1)
        ok = (t > 0)
        score = perp - 0.05 * t; score[~ok] = 9
        i = np.argmin(np.where(perp < 0.012, -t, perp + 1) + np.where(ok, 0, 9))
        return self.v[sel][i], d

    def get(self, name):
        if name in self.cache: return self.cache[name]
        b = self.b; u = b.unit; J = lambda n: b.J[BI[n]]
        zh = J("thighL")[2]; zs = J("uarmL")[2]
        s = name[-1] if name[-1] in "LR" else None; k = name[:-1] if s else name
        m = 1 if s == "L" else -1
        torso = ["pelvis", "spine1", "spine2", "chest", "thighL", "thighR", "thighTL", "thighTR"]
        def tz(t): return np.array([0, -0.02, zh + t * (zs - zh)])
        if k == "hip":      r = self.surf(torso, tz(0.30), [m, -0.10, 0]), "pelvis"
        elif k == "hipf":   r = self.surf(torso, tz(0.24), [m, -0.55, 0]), "pelvis"
        elif k == "waist":  r = self.surf(torso, tz(0.42), [m, -0.15, 0]), "spine1"
        elif k == "side":   r = self.surf(torso, tz(0.62), [m, -0.2, 0]), "spine2"
        elif k == "pocket": r = self.surf(torso, tz(-0.10), [m, -0.50, 0]), "pelvis"
        elif k == "back":   r = self.surf(torso, tz(0.75), [0.15 * m, 1, 0]), "chest"
        elif k == "lowback":r = self.surf(torso, tz(0.4), [0.2 * m, 1, 0]), "spine1"
        elif k == "buttock":r = self.surf(torso, tz(-0.08), [0.6 * m, 1, 0]), "pelvis"
        elif k == "belly":  r = self.surf(torso, tz(0.40), [0, -1, 0]), "spine1"
        elif k == "bellyside": r = self.surf(torso, tz(0.42), [0.6 * m, -1, 0]), "spine1"
        elif k == "chest":  r = self.surf(torso, tz(0.80), [0, -1, 0]), "chest"
        elif k == "chestside": r = self.surf(torso, tz(0.76), [0.6 * m, -1, 0]), "chest"
        elif k == "collar": r = self.surf(torso, tz(0.97), [0.35 * m, -1, 0.1]), "chest"
        elif k == "collartip": r = self.surf(torso + ["neck"], tz(1.0), [0.30 * m, -1, 0.42]), "chest"
        elif k == "shoulder": r = self.surf([f"uarm{s}", f"clav{s}", f"uarmT{s}"], J(f"uarm{s}"), [0.6 * m, -0.25, 0.8]), f"clav{s}"
        elif k == "shoulderside": r = self.surf([f"uarm{s}", f"clav{s}", f"uarmT{s}"], J(f"uarm{s}"), [m, -0.1, 0.1]), f"uarm{s}"
        elif k == "upperarm": r = self.surf([f"uarmT{s}", f"uarm{s}"], J(f"uarm{s}") * .45 + J(f"farm{s}") * .55, [m, -0.3, 0]), f"uarmT{s}"
        elif k == "upperarmin": r = self.surf([f"uarmT{s}", f"uarm{s}"], J(f"uarm{s}") * .45 + J(f"farm{s}") * .55, [m * .3, -1, 0]), f"uarmT{s}"
        elif k == "elbow":  r = self.surf([f"uarmT{s}", f"farm{s}"], J(f"farm{s}"), [0, 1, -0.4]), f"farm{s}"
        elif k == "elbowtip": r = self.surf([f"uarmT{s}", f"farm{s}"], J(f"farm{s}"), [0, .5, -1]), f"farm{s}"
        elif k == "forearm": r = (J(f"farm{s}") * .5 + J(f"hand{s}") * .5 + np.array([0, 0.0, 0]), np.array([0, 1.0, 0])), f"farm{s}"
        elif k == "forearmtop": r = self.surf([f"farmT{s}", f"farm{s}"], J(f"farm{s}") * .45 + J(f"hand{s}") * .55, [0.3*m, -1, 0]), f"farm{s}"
        elif k == "forearmin": r = self.surf([f"farmT{s}", f"farm{s}"], J(f"farm{s}") * .35 + J(f"hand{s}") * .65, [-m, 0, 0]), f"farmT{s}"
        elif k == "wrist":  r = (J(f"hand{s}"), np.array([0, -1.0, 0])), f"hand{s}"
        elif k == "knee":   r = self.surf([f"thighT{s}", f"shin{s}"], J(f"shin{s}") + [0, 0, 0.03], [0, -1, 0]), f"thighT{s}"
        elif k == "kneeside": r = self.surf([f"thighT{s}", f"shin{s}"], J(f"shin{s}") + [0, 0, 0.03], [m, -0.5, 0]), f"thighT{s}"
        elif k == "kneetop": r = self.surf([f"thighT{s}"], J(f"shin{s}") + [0, 0, 0.10], [0, -1, 0]), f"thighT{s}"
        elif k == "kneeback": r = self.surf([f"thighT{s}", f"shin{s}"], J(f"shin{s}") + [0, 0, 0.02], [0, 1, 0]), f"thighT{s}"
        elif k == "thigh":  r = self.surf([f"thighT{s}", f"thigh{s}"], J(f"thigh{s}") * .45 + J(f"shin{s}") * .55, [0, -1, 0]), f"thighT{s}"
        elif k == "thighback":  r = self.surf([f"thighT{s}", f"thigh{s}"], J(f"thigh{s}") * .5 + J(f"shin{s}") * .5, [0, 1, 0]), f"thighT{s}"
        elif k == "thighside":  r = self.surf([f"thighT{s}", f"thigh{s}"], J(f"thigh{s}") * .7 + J(f"shin{s}") * .3, [m, -.3, 0]), f"thighT{s}"
        elif k == "shin":   r = self.surf([f"shin{s}"], J(f"shin{s}") * .6 + J(f"foot{s}") * .4, [0, -1, 0]), f"shin{s}"
        elif k == "shintop": r = self.surf([f"shin{s}"], J(f"shin{s}") + [0, 0, -0.045], [0, -1, 0]), f"shin{s}"
        elif k == "shinlow": r = self.surf([f"shin{s}"], J(f"shin{s}") * .25 + J(f"foot{s}") * .75, [0, -1, 0]), f"shin{s}"
        elif k == "shinout": r = self.surf([f"shin{s}"], J(f"shin{s}") * .3 + J(f"foot{s}") * .7, [m, 0.2, 0]), f"shin{s}"
        elif k == "calf":   r = self.surf([f"shin{s}"], J(f"shin{s}") * .65 + J(f"foot{s}") * .35, [0, 1, 0]), f"shin{s}"
        elif k == "ankle":  r = (J(f"foot{s}"), np.array([0, -1.0, 0])), f"foot{s}"
        elif k == "heel":   r = (np.array([J(f"foot{s}")[0], J(f"foot{s}")[1] + 0.045, -SOLE]), np.array([0, 0, -1.0])), f"foot{s}"
        elif k == "ball":   r = (np.array([J(f"toe{s}")[0], J(f"toe{s}")[1], -SOLE]), np.array([0, 0, -1.0])), f"foot{s}"
        elif k == "toe":    r = (np.array([b.tips[f"toe{s}"][0], b.tips[f"toe{s}"][1] - 0.01, -SOLE * .6]), np.array([0, 0, -1.0])), f"toe{s}"
        elif k in ("palm", "handback", "knuckles", "fingers", "indextip", "fingertips", "pinch", "handside", "web"):
            h = J(f"hand{s}"); k2, k5 = J(f"f21{s}"), J(f"f51{s}"); mid = (k2 + k5) / 2
            pn = np.cross(mid - h, k2 - k5); pn = pn / np.linalg.norm(pn)
            if pn @ np.array([-m, 0, 0]) < 0: pn = -pn       # rest palm faces the thigh
            fd = (mid - h) / np.linalg.norm(mid - h)
            pos = {"palm": h * .3 + mid * .7 + pn * 0.020, "handback": h * .4 + mid * .6 - pn * 0.016,
                   "knuckles": mid + fd * 0.008 - pn * 0.010, "fingers": mid + fd * 0.035 + pn * 0.018,
                   "indextip": b.tips[f"f2{s}"], "fingertips": (b.tips[f"f2{s}"] + b.tips[f"f3{s}"]) / 2,
                   "pinch": k2 + fd * 0.045 + pn * 0.035 + (k2 - k5) * 0.12, "handside": k2 + (k2 - k5) * 0.15,
                   "web": h * .35 + k2 * .65 + pn * 0.012 + (k2 - k5) * 0.1}[k]
            nn = {"handback": -pn, "knuckles": -pn, "handside": (k2 - k5) / np.linalg.norm(k2 - k5)}.get(k, pn)
            r = (pos, nn), f"hand{s}"
        elif k == "handdir":
            h = J(f"hand{s}"); mid = (J(f"f21{s}") + J(f"f51{s}")) / 2
            r = (mid, (mid - h) / np.linalg.norm(mid - h)), f"hand{s}"
        else:
            e = (b.eyes["L"] + b.eyes["R"]) / 2; c = np.array([0, e[1] + 0.075, e[2]])
            q = {"chin": ([0, -1, -1.22], None), "underchin": ([0, -.95, -1.14], None), "jaw": ([m * .75, -.55, -.95], None), "cheek": ([m * .85, -.75, -.5], None), "cheekside": ([m * .98, -.52, -.42], None), "jawside": ([m * .95, -.42, -.86], None),
                 "temple": ([m, -.45, .15], None), "ear": ([m, 0.05, -.1], None), "hairside": ([m, 0.1, .5], None), "crown": ([m * .35, -.1, 1], None),
                 "top": ([0, -.15, 1], None), "backhead": ([0.0, 1, .1], None), "mouth": ([0, -1, -.56], None), "forehead": ([0, -1, .45], None),
                 "hairback": ([m * .5, 1, .35], None), "brow": ([m * .55, -1, .12], None), "cheekbone": ([m * .8, -.85, -.22], None)}[k][0]
            r = self.surf(["head"], c, q), "head"
        (pos, nrm), bone = r
        out = (BI[bone], np.asarray(pos) - b.J[BI[bone]], np.asarray(nrm, float) / np.linalg.norm(nrm))
        self.cache[name] = out
        return out


class Cam:
    def __init__(self, pitch, H, aspect, D=None):
        t = pitch * D2R
        self.pitch, self.H, self.aspect = pitch, H, aspect
        self.D = D or max(5.2 * H, 5.0)
        self.right = np.array([1.0, 0, 0]); self.up = np.array([0, np.sin(t), np.cos(t)]); self.fwd = np.array([0, np.cos(t), -np.sin(t)])

    def project(self, p, camh):
        """world -> frame coordinates in frame HEIGHTS (x from the left edge, y down)."""
        o = np.zeros(3); q = p - np.stack([0 * camh, 0 * camh, camh], -1)[..., None, :]
        z = self.D + q @ self.fwd
        return np.stack([self.aspect / 2 + (q @ self.right) * self.D / z / self.H, 0.5 - (q @ self.up) * self.D / z / self.H], -1), z


LM = ["LEFT_SHOULDER", "RIGHT_SHOULDER", "LEFT_HIP", "RIGHT_HIP", "NOSE", "LEFT_EYE", "RIGHT_EYE", "LEFT_EAR", "RIGHT_EAR",
      "LEFT_ELBOW", "LEFT_WRIST", "LEFT_HAND", "RIGHT_ELBOW", "RIGHT_WRIST", "RIGHT_HAND", "LEFT_KNEE", "LEFT_ANKLE", "LEFT_FOOT",
      "RIGHT_KNEE", "RIGHT_ANKLE", "RIGHT_FOOT"]
LMW = dict(NOSE=.7, LEFT_EYE=.4, RIGHT_EYE=.4, LEFT_EAR=.35, RIGHT_EAR=.35, LEFT_HAND=.35, RIGHT_HAND=.35, LEFT_FOOT=.3, RIGHT_FOOT=.3,
           LEFT_SHOULDER=.9, RIGHT_SHOULDER=.9, LEFT_HIP=.8, RIGHT_HIP=.8, LEFT_WRIST=.9, RIGHT_WRIST=.9)


def landmark_defs(b):
    """3D stand-ins for the 21 app landmarks -> bones, local offsets."""
    J = lambda n: b.J[BI[n]]; u = b.unit
    e = (b.eyes["L"] + b.eyes["R"]) / 2
    pos = {}
    for S, s in (("LEFT", "L"), ("RIGHT", "R")):
        m = 1 if s == "L" else -1
        pos[S + "_SHOULDER"] = (f"clav{s}", J(f"uarm{s}") + [0, 0, 0.035 * u]); pos[S + "_HIP"] = ("pelvis", J(f"thigh{s}"))
        pos[S + "_ELBOW"] = (f"farm{s}", J(f"farm{s}")); pos[S + "_WRIST"] = (f"hand{s}", J(f"hand{s}"))
        pos[S + "_HAND"] = (f"hand{s}", (J(f"f21{s}") + J(f"f51{s}")) / 2)
        pos[S + "_KNEE"] = (f"shin{s}", J(f"shin{s}")); pos[S + "_ANKLE"] = (f"foot{s}", J(f"foot{s}"))
        pos[S + "_FOOT"] = (f"foot{s}", J(f"toe{s}") * .75 + b.tips[f"toe{s}"] * .25)
        pos[S + "_EYE"] = ("head", b.eyes[s] + [m * 0.004, -0.012, 0]); pos[S + "_EAR"] = ("head", np.array([m * 0.074, e[1] + 0.088, e[2] - 0.012]))
    pos["NOSE"] = ("head", np.array([0, e[1] - 0.030, e[2] - 0.042]))
    bones = np.array([BI[pos[n][0]] for n in LM]); loc = np.array([pos[n][1] - b.J[BI[pos[n][0]]] for n in LM])
    return bones, loc


def rotv(R):
    """log map, (...,3,3) -> (...,3)"""
    c = np.clip((np.trace(R, axis1=-2, axis2=-1) - 1) / 2, -1, 1); th = np.arccos(c)
    w = np.stack([R[..., 2, 1] - R[..., 1, 2], R[..., 0, 2] - R[..., 2, 0], R[..., 1, 0] - R[..., 0, 1]], -1)
    s = np.sin(th); f = np.where(s > 1e-4, th / np.maximum(2 * s, 1e-6), 0.5)
    return w * f[..., None]


def Ry(a): return body_mod.rot_axis([0, 1, 0], a * D2R)
def Rx(a): return body_mod.rot_axis([1, 0, 0], a * D2R)
def Rz(a): return body_mod.rot_axis([0, 0, 1], a * D2R)


FOOT_MODES = {"ball": ("ball", "toe"), "flat": ("heel", "ball", "toe"), "toes": ("ball", "toe"), "tip": ("toe",), "heel": ("heel",), "free": (), "air": None}


class Scene:
    def __init__(self, pid, tpl, dsl, spec):
        self.pid, self.tpl, self.spec = pid, tpl, spec
        self.figs = []
        aspect = tpl["aspect"]; self.aspect = aspect
        fs = spec["figs"]
        # frame height in metres from the first person's real torso length
        f0 = body_mod.get(fs[0]["who"])
        self.H = f0.unit / tpl["figures"][0]["unit"] * spec.get("H", 1.0)
        self.cam = Cam(spec.get("pitch", 6), self.H, aspect, spec.get("D"))
        for i, fspec in enumerate(fs):
            d = dict(dsl[i]); d.update(fspec.get("dsl", {}))
            yaw = d.get("facing", 0.0); lean = d.get("torsoLean", 0.0)
            kr = fspec.get("lean_root", 0.65)
            base = fspec["root"] if "root" in fspec else Ry(lean * kr) @ Rz(yaw)
            f = Fig(fspec["who"], yaw, base); f.d = d; f.spec = fspec
            t = tpl["figures"][i]
            f.target = np.array([[t["points"][n][0] * aspect, t["points"][n][1]] for n in LM])
            f.unit = t["unit"]; f.target0 = f.target.copy()
            # the template mannequin has a shorter neck than a person: aim the head a little higher, or it would tuck its chin
            tl = (lean + d.get("headTilt", 0.0)) * D2R
            for n in ("NOSE", "LEFT_EYE", "RIGHT_EYE", "LEFT_EAR", "RIGHT_EAR"): f.target[LM.index(n)] += np.array([np.sin(tl), -np.cos(tl)]) * (.045 if f.unit < .45 else .034) * f.unit
            f.nominal = f.unit * self.H / f.b.unit * (.98 if f.unit < .45 else .945)        # size relative to the character's own size
            w = np.array([LMW.get(n, 1.0) for n in LM])
            for k, v in fspec.get("w", {}).items(): w[LM.index(k)] = v
            f.w = w
            hy = d.get("headYaw", yaw) + fspec.get("head_yaw_add", 0); hp = d.get("headPitch", 0.0) * .8 + 3 + fspec.get("head_pitch_add", 0)
            f.Rhead = fspec["head"] if "head" in fspec else Ry(lean + d.get("headTilt", 0.0)) @ Rz(hy) @ Rx(-hp)
            f.lb, f.ll = landmark_defs(f.b)
            pr = dict(PRIOR); pr.update(fspec.get("prior", {}))
            li = dict(LIMIT); li.update(fspec.get("limit", {}))
            names = [n for n in PN if n in pr]
            f.pi = np.array([PI[n] for n in names]); f.pm = np.array([pr[n][0] for n in names]) * D2R; f.ps = np.array([pr[n][1] for n in names]) * D2R
            names = [n for n in PN if n in li]
            f.li = np.array([PI[n] for n in names]); f.lo = np.array([li[n][0] for n in names]) * D2R; f.hi = np.array([li[n][1] for n in names]) * D2R
            f.feet = fspec.get("feet", {"L": "flat", "R": "flat"})
            f.depth = self._depth_hints(f)
            self.figs.append(f)
        self.F = len(self.figs)
        for i, f in enumerate(self.figs): f.pockets = [q for q in SIDES if any(c[0] == "touch" and c[1] == f"{i}:fingers{q}" and c[2] == f"{i}:pocket{q}" for c in spec.get("contacts", []))]
        for f in self.figs:
            for q in f.pockets: o = {"L": "LEFT", "R": "RIGHT"}[q]; f.w[LM.index(o + "_HAND")] = .05; f.w[LM.index(o + "_WRIST")] = .55
        self.contacts = [c if len(c) > 1 else c for c in spec.get("contacts", [])]
        self._pairs()

    def _depth_hints(self, f):
        """(child landmark bone, parent bone, wanted depth fraction, weight) from the DSL's foreshortening."""
        out = []; c = np.cos(f.yaw * D2R)
        hints = f.spec.get("depth", {})
        for side, s in (("left", "L"), ("right", "R")):
            for limb, (ka, kb), (b0, b1, b2), sg in (("Arm", ("upperLen", "foreLen"), ("uarm", "farm", "hand"), (-1, -1)),
                                                     ("Leg", ("thighLen", "shinLen"), ("thigh", "shin", "foot"), (-1, 1))):
                dl = f.d.get(side + limb, {})
                for k, a, b_, g in ((ka, b0, b1, sg[0]), (kb, b1, b2, sg[1])):
                    name = {"uarm": "uarm", "farm": "farm", "thigh": "thigh", "shin": "shin"}[a] + s
                    ln = min(dl.get(k, 1.0), 1.0)
                    if name in hints:
                        h = hints[name]
                        val, w = h if isinstance(h, tuple) else (h, 1.0)
                    elif ln < 0.97:
                        val, w = g * np.sign(c if abs(c) > 1e-6 else 1) * np.sqrt(1 - ln * ln), 0.6
                    else:
                        continue
                    out.append((BI[b_ + s], BI[a + s], val, w))
        return out

    def _pairs(self):
        A_, B_, R_ = [], [], []      # (fig, sphere) index pairs
        off = np.cumsum([0] + [len(f.sR) for f in self.figs])
        skip = set(tuple(x) for x in self.spec.get("nocollide", []))
        for i, f in enumerate(self.figs):
            g = f.sG; n = len(g)
            for a in range(n):
                for b in range(a + 1, n):
                    ga, gb = g[a], g[b]
                    if ga == gb: continue
                    arm = lambda x: x[:4] in ("uarm", "farm", "hand"); leg = lambda x: x[:5] in ("thigh",) or x[:4] in ("shin", "foot")
                    if (ga, gb) in skip or (gb, ga) in skip: continue
                    if arm(ga) and arm(gb) and ga[-1] == gb[-1]: continue
                    if leg(ga) and leg(gb) and ga[-1] == gb[-1]: continue
                    if "torso" in (ga, gb) and "head" in (ga, gb): continue
                    slack = 0.0
                    if "torso" in (ga, gb) and (leg(ga) or leg(gb)):
                        if "thigh" in ga + gb: continue
                    if (ga[:4] == "uarm" or gb[:4] == "uarm") and "torso" in (ga, gb): slack = 0.035
                    if (ga[:4] == "uarm" or gb[:4] == "uarm") and "head" in (ga, gb): slack = 0.03
                    if ga[:4] == "hand" or gb[:4] == "hand": slack = max(slack, 0.012)
                    if ga[:4] == "farm" and gb[:4] == "farm": slack = 0.008
                    if ga[:5] == "thigh" and gb[:5] == "thigh": slack = 0.03
                    A_.append(off[i] + a); B_.append(off[i] + b); R_.append(f.sR[a] + f.sR[b] - slack)
            for j in range(i + 1, self.F):
                h = self.figs[j]
                sl = self.spec.get("press", 0.012)
                for a in range(n):
                    for b in range(len(h.sG)):
                        if (f"{i}{g[a]}", f"{j}{h.sG[b]}") in skip: continue
                        A_.append(off[i] + a); B_.append(off[j] + b); R_.append(f.sR[a] + h.sR[b] - sl)
        self.pa, self.pb, self.pr = np.array(A_, int), np.array(B_, int), np.array(R_)

    def unpack(self, X):
        return X[:, :-1].reshape(len(X), self.F, NP), X[:, -1]

    def marker(self, fks, name):
        """'palmL' = person 0, '1:palmL' = person 1 -> world pos, normal (B,3)"""
        i, n = (0, name) if ":" not in name else (int(name.split(":")[0]), name.split(":")[1])
        b, loc, nrm = self.figs[i].mark.get(n); G, P, sc = fks[i]
        return P[:, b] + np.einsum("bij,j->bi", G[:, b], loc) * sc[:, None], np.einsum("bij,j->bi", G[:, b], nrm)

    def residuals(self, X, active=None, stage="full"):
        Q, ch = self.unpack(X); B = len(X); out = []; fks = []
        for i, f in enumerate(self.figs):
            fks.append(f.fk(Q[:, i]))
        for i, f in enumerate(self.figs):
            G, P, sc = fks[i]; q = Q[:, i]
            lm = f.points(fks[i], f.lb, f.ll)
            uv, _ = self.cam.project(lm, ch)
            r = (uv - f.target) / f.unit / 0.030 * f.w[None, :, None]
            r = r / np.sqrt(1 + (r * r).sum(-1, keepdims=True) / 60)     # soft outliers
            out.append(r.reshape(B, -1))
            out.append(rotv(np.swapaxes(G[:, BI["head"]], -1, -2) @ f.Rhead) / (9 * D2R) * f.spec.get("head_w", 1.15))
            out.append((q[:, f.pi] - f.pm) / f.ps * 0.40)
            x = q[:, f.li]
            out.append(np.maximum(0, x - f.hi) / (3 * D2R) - np.maximum(0, f.lo - x) / (3 * D2R))
            out.append((q[:, PI["scale"]] / f.nominal - 1)[:, None] / 0.05)
            for a, b_, val, w in f.depth:
                d = P[:, a] - P[:, b_]
                out.append(((d @ self.cam.fwd) / np.linalg.norm(d, axis=-1) - val)[:, None] / 0.12 * w)
            for s in SIDES:
                mode = FOOT_MODES[f.feet[s] if isinstance(f.feet, dict) else f.feet]
                lift = f.spec.get("ground", {}).get(s, 0.0)
                if mode is None: continue
                zs = np.stack([self.marker(fks, f"{i}:{m}{s}")[0][:, 2] - lift for m in ("heel", "ball", "toe")], 1)
                pl = np.array([m in mode for m in ("heel", "ball", "toe")])
                out.append(np.where(pl, zs, np.minimum(zs, 0)) / 0.0045)
                if mode: out.append(G[:, BI[f"foot{s}"], 2, 0:1] / 0.06)      # no rolling onto the edge of the shoe
            for m in f.spec.get("above", ()):    # body parts that must not sink into the floor
                out.append(np.minimum(self.marker(fks, f"{i}:{m}")[0][:, 2:3], 0) / 0.008)
        for c in self.contacts:
            k = c[0]
            if k == "touch":            # ("touch", a, b, gap, weight)
                a, b_ = c[1], c[2]; gap = c[3] if len(c) > 3 else 0.012; w = c[4] if len(c) > 4 else 1.0
                pa, na = self.marker(fks, a); pb, nb = self.marker(fks, b_)
                out.append((pa - pb - nb * gap) / 0.014 * w)
            elif k == "face":           # surfaces face each other
                w = c[3] if len(c) > 3 else 1.0
                _, na = self.marker(fks, c[1]); _, nb = self.marker(fks, c[2]); out.append((na + nb) / 0.45 * w)
            elif k == "dir":            # ("dir", marker, (x,y,z), weight): normal points that way
                _, na = self.marker(fks, c[1]); d = np.asarray(c[2], float); d /= np.linalg.norm(d); out.append((na - d) / 0.35 * (c[3] if len(c) > 3 else 1.0))
            elif k == "bdir":           # ("bdir", marker, (left, forward, up) in the person's pelvis frame, weight)
                i_ = 0 if ":" not in c[1] else int(c[1].split(":")[0]); d = np.asarray(c[2], float); d = np.array([d[0], -d[1], d[2]]) / np.linalg.norm(d)
                _, na = self.marker(fks, c[1]); out.append((na - np.einsum("bij,j->bi", fks[i_][0][:, 0], d)) / 0.35 * (c[3] if len(c) > 3 else 1.0))
            elif k == "ydir":           # ("ydir", a, b, (left, forward, up) in the person's yaw frame, delta, weight): (a-b).dir = delta
                i_ = 0 if ":" not in c[1] else int(c[1].split(":")[0]); d = np.asarray(c[3], float); d = Rz(self.figs[i_].yaw) @ (np.array([d[0], -d[1], d[2]]) / np.linalg.norm(d))
                pa, _ = self.marker(fks, c[1]); pb, _ = self.marker(fks, c[2]); out.append(((pa - pb) @ d - c[4])[:, None] / 0.012 * (c[5] if len(c) > 5 else 1))
            elif k == "ge":             # ("ge", a, b, (left, forward, up) in the yaw frame of person 0 of a, delta): (a-b).dir >= delta
                i_ = 0 if ":" not in c[1] else int(c[1].split(":")[0]); d = np.asarray(c[3], float); d = Rz(self.figs[i_].yaw) @ np.array([d[0], -d[1], d[2]]) if len(c) < 6 else d
                pa, _ = self.marker(fks, c[1]); pb, _ = self.marker(fks, c[2]); out.append(np.minimum(0, (pa - pb) @ d - c[4])[:, None] / 0.010)
            elif k == "sameaxis":       # ("sameaxis", a, b, axis, delta, weight): a-b along a world axis
                pa, _ = self.marker(fks, c[1]); pb, _ = self.marker(fks, c[2]); out.append(((pa - pb)[:, c[3]] - c[4])[:, None] / 0.012 * (c[5] if len(c) > 5 else 1))
            elif k == "at":             # ("at", marker, axis, value, weight)
                pa, _ = self.marker(fks, c[1]); out.append((pa[:, c[2]] - c[3])[:, None] / 0.012 * (c[4] if len(c) > 4 else 1))
            elif k == "front":          # a must be nearer to the camera than b by delta
                pa, _ = self.marker(fks, c[1]); pb, _ = self.marker(fks, c[2]); out.append(np.maximum(0, (pa - pb) @ self.cam.fwd + c[3])[:, None] / 0.012)
        S = np.concatenate([f.points(fks[i], f.sB, f.sC) for i, f in enumerate(self.figs)], 1)
        if active is not None:
            pa, pb, pr = self.pa[active], self.pb[active], self.pr[active]
        else:
            pa, pb, pr = self.pa, self.pb, self.pr
        d = np.linalg.norm(S[:, pa] - S[:, pb], axis=-1)
        out.append(np.maximum(0, pr - d) / 0.012)
        out.append((ch[:, None] - self.camh0) / 0.4)
        # keep every person near the same depth plane (their feet, or the wanted offset)
        dep = np.stack([Q[:, i, 1] for i in range(self.F)], 1) - self.dep0
        out.append(dep / self.spec.get("dep_sigma", 0.25))
        return np.concatenate(out, 1)

    def active(self, X):
        Q, ch = self.unpack(X)
        S = np.concatenate([f.points(f.fk(Q[:, i]), f.sB, f.sC) for i, f in enumerate(self.figs)], 1)
        d = np.linalg.norm(S[:, self.pa] - S[:, self.pb], axis=-1).min(0)
        return np.where(d < self.pr + 0.03)[0]

    def lm(self, x, free, iters=40, tol=1e-4):
        """Levenberg-Marquardt over the parameters in `free`."""
        lam = 1e-2; free = np.asarray(free); n = len(free)
        act = self.active(x[None]); r = self.residuals(x[None], act)[0]; c = r @ r
        h = 1e-5
        for it in range(iters):
            X = np.repeat(x[None], n, 0); X[np.arange(n), free] += h
            J = (self.residuals(X, act) - r).T / h
            A_ = J.T @ J; g = J.T @ r; ok = False
            for _ in range(6):
                dx = np.linalg.solve(A_ + lam * np.diag(np.diag(A_) + 1e-3), -g)
                m = np.abs(dx).max(); dx = dx * min(1, 0.6 / m)
                y = x.copy(); y[free] += dx
                r2 = self.residuals(y[None], act)[0]; c2 = r2 @ r2
                if c2 < c:
                    ok = True; break
                lam *= 4
            if not ok: break
            done = (c - c2) < tol * c
            x = y; lam = max(lam / 5, 1e-6)
            act = self.active(x[None]); r = self.residuals(x[None], act)[0]; c = r @ r
            if done: break
        return x, c

    def init(self):
        X = np.zeros(self.F * NP + 1)
        ys = [f.target[[LM.index("LEFT_ANKLE"), LM.index("RIGHT_ANKLE")], 1].max() for f in self.figs]
        self.camh0 = self.spec.get("camh", (max(ys) - 0.5 + 0.03) * self.H)
        self.dep0 = np.array(self.spec.get("dep", [0.0] * self.F), float)
        X[-1] = self.camh0
        t = self.cam
        for i, f in enumerate(self.figs):
            o = i * NP; X[o + PI["scale"]] = f.nominal
            mh = f.target[[LM.index("LEFT_HIP"), LM.index("RIGHT_HIP")]].mean(0)
            up = (0.5 - mh[1]) * self.H
            X[o] = (mh[0] - self.aspect / 2) * self.H; X[o + 1] = self.dep0[i]
            X[o + 2] = up / np.cos(t.pitch * D2R) - self.dep0[i] * np.tan(t.pitch * D2R) * -1 * -1 + self.camh0
            for n, (m, s) in PRIOR.items(): X[o + PI[n]] = f.spec.get("prior", {}).get(n, (m, s))[0] * D2R
        return X

    def init_only(self): self.init()

    def solve(self, seed=0, samples=1600, verbose=False):
        rng = np.random.default_rng(seed); X = self.init()
        core = ["tx", "ty", "tz", "rx", "ry", "rz", "sx", "sy", "sz", "hx", "hy", "hz", "scale"]
        limb = {}
        for s in SIDES:
            limb["arm" + s] = [f"cl{s}_up", f"cl{s}_fwd", f"sh{s}_x", f"sh{s}_y", f"sh{s}_t", f"el{s}", f"pr{s}", f"wf{s}", f"wd{s}"]
            limb["leg" + s] = [f"hp{s}_x", f"hp{s}_y", f"hp{s}_t", f"kn{s}", f"an{s}", f"ai{s}", f"to{s}"]
        ids = lambda i, ns: [i * NP + PI[n] for n in ns]
        # torso and head first: only their own landmarks count
        keep = [f.w.copy() for f in self.figs]; cont, self.contacts = self.contacts, []; pr = self.pr; self.pr = pr * 0 - 1
        dh = [f.depth for f in self.figs]; ft = [f.feet for f in self.figs]
        tor = np.array([n.split("_")[-1] in ("SHOULDER", "HIP", "NOSE", "EYE", "EAR") for n in LM])
        for f in self.figs: f.w = f.w * tor; f.depth = []; f.feet = "air"
        X, _ = self.lm(X, sum([ids(i, core) for i in range(self.F)], []), 30)
        for f, k, d, z in zip(self.figs, keep, dh, ft): f.w = k; f.depth = d; f.feet = z
        self.pr = pr
        # limbs: random search, then refine the best few
        for rnd in range(2):
            self.contacts = cont if rnd else [c for c in cont if not any(":" in str(a) and not str(a).startswith("0:") for a in c[1:3])] if self.F == 1 else cont
            for i, f in enumerate(self.figs):
                for name in ("legL", "legR", "armL", "armR"):
                    if name in f.spec.get("fixed", ()): continue
                    idx = np.array(ids(i, limb[name])); lo, hi = [], []
                    lim = dict(LIMIT); lim.update(f.spec.get("limit", {}))
                    for n in limb[name]: lo.append(lim[n][0]); hi.append(lim[n][1])
                    lo, hi = np.array(lo) * D2R, np.array(hi) * D2R
                    N = samples
                    S = rng.uniform(lo, hi, (N, len(idx)))
                    S[:, [j for j, n in enumerate(limb[name]) if n[:2] in ("cl", "wf", "wd", "ai", "to", "an")]] *= 0.3
                    XX = np.repeat(X[None], N, 0); XX[:, idx] = S; XX[0] = X
                    act = None
                    c = np.concatenate([(self.residuals(XX[k:k + 400]) ** 2).sum(1) for k in range(0, N, 400)])
                    best = None
                    for k in np.argsort(c)[:7 if rnd == 0 else 5]:
                        y, cy = self.lm(XX[k].copy(), idx, 14)
                        if best is None or cy < best[1]: best = (y, cy)
                    X = best[0]
                    if verbose: print(rnd, i, name, round(best[1], 1))
            self.contacts = cont
            allp = list(range(self.F * NP + 1))
            X, c = self.lm(X, allp, 45)
            if verbose: print("full", rnd, round(c, 1))
        self.X, self.cost = X, c
        return X, c

    def errors(self, X=None):
        """per person: mean and max joint error in % of frame height (inside landmarks)."""
        X = self.X if X is None else X
        Q, ch = self.unpack(X[None]); res = []
        for i, f in enumerate(self.figs):
            uv, _ = self.cam.project(f.points(f.fk(Q[:, i]), f.lb, f.ll), ch)
            e = np.linalg.norm(uv[0] - f.target0, axis=1)
            res.append((uv[0], e))
        return res
