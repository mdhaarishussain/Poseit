"""Turns one solved person into posed meshes: skin, clothes (with a quick cloth relaxation), shoes, eyes, brows, hair."""
import numpy as np
from scipy.spatial import cKDTree
from mathutils.bvhtree import BVHTree
from mathutils import Vector
import assets as A
import dress
from body import BI, BONES, FINGERS, PARENT, SIDES, Mush, rot_axis
from dress import normals, edges_of

D2R = np.pi / 180
# per finger (thumb, index, middle, ring, little): flexion of the three joints and spread, degrees
HANDS = {
    "relaxed": ([(4, 6, 8), (14, 20, 12), (18, 24, 14), (22, 27, 15), (26, 30, 16)], (0, 4, 0, -2, -5)),
    "flat":    ([(-4, 0, 0), (2, 3, 2), (2, 3, 2), (2, 3, 2), (3, 3, 2)], (6, 3, 0, -2, -4)),
    "open":    ([(-14, -6, -4), (-2, 6, 4), (0, 8, 5), (3, 10, 6), (6, 12, 6)], (14, 12, 0, -9, -20)),
    "hip":     ([(-6, 4, 6), (10, 18, 10), (12, 20, 10), (14, 22, 12), (16, 24, 12)], (6, 4, 0, -3, -7)),
    "soft":    ([(4, 6, 6), (22, 26, 14), (24, 28, 16), (26, 30, 18), (28, 32, 18)], (2, 2, 0, -2, -4)),
    "fist":    ([(26, 34, 40), (78, 92, 55), (82, 95, 58), (84, 96, 58), (86, 96, 58)], (0, 0, 0, 0, 0)),
    "loosefist": ([(18, 22, 26), (56, 70, 38), (60, 74, 40), (64, 76, 42), (66, 78, 42)], (0, 1, 0, 0, -1)),
    "point":   ([(24, 34, 34), (0, 3, 2), (76, 90, 55), (80, 92, 55), (82, 92, 55)], (0, 0, 0, 0, 0)),
    "peace":   ([(30, 38, 36), (-2, 2, 2), (-2, 2, 2), (78, 92, 55), (80, 92, 55)], (0, 13, -11, 0, 0)),
    "grip":    ([(18, 24, 24), (44, 54, 30), (46, 56, 32), (48, 58, 32), (50, 58, 32)], (0, 1, 0, 0, 0)),
    "cup":     ([(10, 18, 16), (32, 38, 22), (34, 40, 22), (36, 40, 22), (38, 42, 24)], (10, 4, 0, -3, -6)),
    "pinch":   ([(16, 26, 22), (44, 48, 22), (34, 44, 24), (30, 38, 22), (28, 34, 20)], (0, 0, 0, 0, 0)),
    "phone":   ([(8, 12, 8), (30, 40, 28), (32, 42, 30), (34, 42, 30), (36, 44, 30)], (12, 3, 0, -2, -4)),
}


def full_pose(fig, q, hands=None):
    """solver params -> rotations/positions for every bone including fingers. hands: {side: (flexion, spread)} overrides the spec."""
    G, P, sc = fig.fk(q[None]); G, P, sc = G[0], P[0], sc[0]
    b = fig.b; GG = np.empty((len(BONES), 3, 3)); PP = np.empty((len(BONES), 3)); n = len(P); GG[:n] = G; PP[:n] = P
    J = b.J
    for s in SIDES:
        spec = fig.spec.get("hands", {}).get(s, "relaxed")
        fl, sp = (hands or {}).get(s) or (HANDS[spec] if isinstance(spec, str) else spec)
        h = BI[f"hand{s}"]; k2, k5 = J[BI[f"f21{s}"]], J[BI[f"f51{s}"]]; mid = (k2 + k5) / 2; wr = J[h]
        pn = np.cross(mid - wr, k2 - k5); pn /= np.linalg.norm(pn); m = 1 if s == "L" else -1
        if pn @ np.array([-m, 0, 0]) < 0: pn = -pn
        for i in range(1, 6):
            chain = [BI[f"f{i}{j}{s}"] for j in (1, 2, 3)]; tip = b.tips[f"f{i}{s}"]
            d = tip - J[chain[0]]; d /= np.linalg.norm(d)
            if i == 1:
                tgt = (k5 * .5 + mid * .5 + pn * 0.03) - J[chain[1]]; ax = np.cross(d, tgt)
            else: ax = np.cross(d, pn)
            if i > 1:                       # spread is measured from the middle finger, so "relaxed" really closes the hand
                dm = b.tips[f"f3{s}"] - J[BI[f"f31{s}"]]; flat = lambda x: x - (x @ pn) * pn
                a_, c_ = flat(d), flat(dm); acr = k2 - k5
                rest_sp = np.degrees(np.arccos(np.clip(a_ @ c_ / np.linalg.norm(a_) / np.linalg.norm(c_), -1, 1))) * (1 if (a_ / np.linalg.norm(a_) - c_ / np.linalg.norm(c_)) @ acr > 0 else -1)
            else: rest_sp = 0
            ax /= np.linalg.norm(ax); side = (k2 - k5) / np.linalg.norm(k2 - k5); spax = np.cross(d, side); spax /= np.linalg.norm(spax)
            for j, c in enumerate(chain):
                pa = BI[PARENT[BONES[c]]]; L = rot_axis(ax, fl[i - 1][j] * D2R)
                if j == 0: L = rot_axis(spax, (sp[i - 1] - rest_sp) * D2R) @ L
                GG[c] = GG[pa] @ L; PP[c] = PP[pa] + GG[pa] @ (J[c] - J[pa]) * sc
    return GG, PP, sc


def lbs(rest, W, pose, J):
    G, P, sc = pose; S = G * sc; T = P - np.einsum("bij,bj->bi", S, J)
    return np.einsum("vij,vj->vi", np.einsum("vb,bij->vij", W, S), rest) + W @ T


def affine(pose, b):
    """per-bone affine from the build space to the posed world"""
    G, P, sc = pose; S = G * sc; T = P - np.einsum("bij,bj->bi", S, b.J)
    return np.einsum("bij,bjk->bik", S, b.A), np.einsum("bij,bj->bi", S, b.At) + T


def relax(start, v0, F, pose, b, body_v, body_n, it=60, ease=1.02, smooth=0.05, fold=0.006, stiff=0.5, anchor=0.05, gap=0.006, grav=0.0, seed=0):
    """Quasi-static cloth: start from the skinned garment, pull edges to their rest length (a little loose), keep the
    cloth outside the body and lightly tied to where skinning put it. Folds appear where the pose compresses cloth."""
    sc = pose[2]; v = start.copy(); e = edges_of(F)
    quads = np.array([f for f in F if len(f) == 4]); diag = np.concatenate([quads[:, [0, 2]], quads[:, [1, 3]]]) if len(quads) else np.zeros((0, 2), int)
    E = np.concatenate([e, diag]); kE = np.concatenate([np.ones(len(e)), np.full(len(diag), .35)])
    L = np.linalg.norm(v0[E[:, 0]] - v0[E[:, 1]], axis=1) * sc * ease
    n = len(v); deg = np.maximum(np.bincount(E.ravel(), minlength=n), 1)[:, None]
    # bending: a vertex wants to stay near the mean of its neighbours' neighbours (weak)
    t = cKDTree(body_v); rng = np.random.default_rng(seed)
    # seed soft folds: smooth random bumps, so spare cloth buckles into a few broad folds instead of crinkles
    N = normals(v, F); z = rng.normal(0, 1, (n, 1)); dn = np.bincount(e.ravel(), minlength=n).astype(float)[:, None]
    for _ in range(14):
        q = np.zeros_like(z); np.add.at(q, e[:, 0], z[e[:, 1]]); np.add.at(q, e[:, 1], z[e[:, 0]]); z = z * .4 + .6 * q / dn
    z = z / z.std(); v = v + N * np.clip(z, -.5, 2.5) * fold * sc
    dn = np.bincount(e.ravel(), minlength=n).astype(float)[:, None]
    idx = None
    for k in range(it):
        for _ in range(3):
            d = v[E[:, 1]] - v[E[:, 0]]; l = np.linalg.norm(d, axis=1); c = (l - L) / np.maximum(l, 1e-9) * kE
            c = np.where(c < 0, c * .85, c)
            m = d * (c * .5)[:, None]; dv = np.zeros_like(v); np.add.at(dv, E[:, 0], m); np.add.at(dv, E[:, 1], -m)
            v = v + dv / deg * 2.2 * .8
        s = np.zeros_like(v); np.add.at(s, e[:, 0], v[e[:, 1]]); np.add.at(s, e[:, 1], v[e[:, 0]])
        v = v + (s / dn - v) * (smooth if k < it - 4 else 0.25)
        v = v + (start - v) * anchor
        v[:, 2] -= grav * sc
        if k % 3 == 0 or idx is None: dist, idx = t.query(v, k=4)
        w = 1 / np.maximum(np.linalg.norm(v[:, None] - body_v[idx], axis=2), 1e-4); w /= w.sum(1, keepdims=True)
        p = np.einsum("vk,vkc->vc", w, body_v[idx]); nn = np.einsum("vk,vkc->vc", w, body_n[idx]); nn /= np.maximum(np.linalg.norm(nn, axis=1, keepdims=True), 1e-9)
        h = ((v - p) * nn).sum(1); v = v + nn * np.clip(gap * sc - h, 0, 0.02 * sc)[:, None]
    return v


def pocket(v, F, hands, sign, sc, zrest, zmax):
    """a hand inside the pocket: trousers go over it (sign 1), the shirt stays behind it (sign -1)"""
    n = len(v); e = edges_of(F); dn = np.bincount(e.ravel(), minlength=n).astype(float)[:, None]
    for pts, dr in hands:   # a hand inside the pocket: trousers go over it, the shirt stays behind it
        B = np.linalg.svd(dr[None])[2][1:]; T2 = cKDTree(pts @ B.T); dd, i = T2.query(v @ B.T, k=48, distance_upper_bound=.016 * sc); hp = np.append(pts @ dr, -9.0 if sign > 0 else 9.0)[i]
        top_ = hp.max(1) if sign > 0 else hp.min(1); al = v @ dr; ok = np.isfinite(dd[:, 0]) & (np.abs(al - top_) < .075 * sc) & (zrest < zmax if sign > 0 else True)
        need = np.where(ok, np.clip((top_ + .004 * sc - al) if sign > 0 else (al - top_ + .003 * sc), 0, .06), 0)
        need = np.minimum(need, (.045 if sign > 0 else .022) * sc); hold = need > 0
        for _ in range(7):
            q = np.zeros(n); np.add.at(q, e[:, 0], need[e[:, 1]]); np.add.at(q, e[:, 1], need[e[:, 0]]); need = np.maximum(need, .90 * q / dn[:, 0] * (zrest < zmax if sign > 0 else 1))
        v = v + sign * dr * need[:, None]
        if hold.any():
            m_ = np.clip(need / (.004 * sc), 0, 1)[:, None]
            for _ in range(5): s = np.zeros_like(v); np.add.at(s, e[:, 0], v[e[:, 1]]); np.add.at(s, e[:, 1], v[e[:, 0]]); v = v + (s / dn - v) * .5 * m_
            if sign > 0:      # smoothing pulls the cloth back onto the fingers: lift it off them once more
                al = v @ dr; v = v + dr * (np.where(ok, np.clip(top_ + .006 * sc - al, 0, .012 * sc), 0))[:, None]
    return v


def tuck(v, over, F, sel, sc):
    """keeps the selected trouser vertices behind the shirt, also where a pocketed hand has pushed the shirt in"""
    n = normals(over, F); d, i = cKDTree(over).query(v, k=4); w = 1 / np.maximum(d, 1e-4); w /= w.sum(1, keepdims=True)
    p = np.einsum("vk,vkc->vc", w, over[i]); q = np.einsum("vk,vkc->vc", w, n[i]); q /= np.maximum(np.linalg.norm(q, axis=1, keepdims=True), 1e-9)
    h = ((v - p) * q).sum(1) + .006 * sc; near = sel & (d[:, 0] < .06 * sc) & (h > 0)
    return v - q * (h * near)[:, None]


def fit_fingers(people, steps=(1, .85, .7, .55, .4, .25, .1, -.05, -.2)):
    """Opens curled fingers until they lie on what the hand touches (clothes, a face, another person) instead of in it."""
    for i, p in enumerate(people):
        b = p.b; W = b.W[:13380]; hands = {}
        for s in SIDES:
            if s in getattr(p.fig, "pockets", ()): continue
            V, FF, n = [], [], 0
            for j, q in enumerate(people):
                own = [BI[f"{x}{s}"] for x in ("uarmT", "farm", "farmT", "hand") + tuple(FINGERS)] if i == j else []
                for v, F, w in ((q.cloth["top"], q.d["top"]["F"], q.d["top"]["W"]), (q.cloth["bottom"], q.d["bottom"]["F"], None), (q.skin, q.d["skinF"], q.b.W[:13380])):
                    arm = w[:, own].sum(1) > .3 if own and w is not None else np.zeros(len(v), bool)
                    V.append(v); FF += [[int(k) + n for k in f] for f in F if not any(arm[k] for k in f)]; n += len(v)
            tree = BVHTree.FromPolygons([Vector(x) for x in np.concatenate(V)], FF)
            spec = p.fig.spec.get("hands", {}).get(s, "relaxed"); fl, sp = HANDS[spec] if isinstance(spec, str) else spec
            idx = [np.where(W[:, [BI[f"f{k}{j}{s}"] for j in (1, 2, 3)]].sum(1) > .7)[0][::3] for k in range(1, 6)]
            bend = lambda k: [tuple(x * k for x in f) for f in fl]; best = [None] * 5
            for k in steps:
                pose = full_pose(p.fig, p.q, {s: (bend(k), sp)})
                for f in range(5):
                    if best[f] and best[f][0] < .0025: continue
                    deep = 0
                    for x in lbs(b.rest[idx[f]], W[idx[f]], pose, b.J):
                        co, nn, _, dist = tree.find_nearest(Vector(x), .05)
                        if co is not None: h = (Vector(x) - co).dot(nn); deep = max(deep, -h if h < -.3 * dist else 0)
                    if best[f] is None or deep < best[f][0] - .0005: best[f] = (deep, k)
            lost = [f for f in range(1, 5) if best[f][0] > .012]; k_ = [x[1] for x in best]      # fingers with nowhere to go, around a leg, say
            if len(lost) > 1: k_[1:] = [1.0] * 4      # leave the hand hidden there
            elif lost: k_[lost[0]] = k_[lost[0] - 1 if lost[0] > 1 else 2]
            if best[0][0] > .012: k_[0] = 1.0
            for f in (2, 3, 4, 3, 2, 1): k_[f] = min([k_[f]] + [k_[n] + .4 for n in (f - 1, f + 1) if 1 <= n <= 4])      # neighbours follow: no single finger sticks out
            if any(k < 1 for k in k_): hands[s] = ([bend(k)[f] for f, k in enumerate(k_)], sp)
        if hands:
            p.pose = full_pose(p.fig, p.q, hands); A_, T_ = affine(p.pose, b); p.skin = b.mush.pose(A_, T_, b.k0 * p.sc); p.skin_n = normals(p.skin, b.F)
    return people


class Posed:
    def __init__(self, fig, q, relax_cloth=True):
        b = self.b = fig.b; self.fig = fig; self.q = q; d = self.d = dress.build(b); self.pose = pose = full_pose(fig, q); self.sc = pose[2]
        A_, T_ = affine(pose, b)
        if not hasattr(b, "mush"): b.mush = Mush(b.v0[:13380], b.F, b.W[:13380], 8)
        self.skin = b.mush.pose(A_, T_, b.k0 * self.sc)
        self.skin_n = normals(self.skin, b.F)
        self.cloth = {}; self.hidden = np.zeros(13380, bool)
        for k in ("bottom", "top"):
            g = d[k]
            if "mush" not in g: g["mush"] = Mush(g["v0"], g["F"], g["W"], 14)
            st = g["mush"].pose(A_, T_, b.k0 * self.sc)
            over, under = [], []
            for q in getattr(fig, "pockets", ()):
                hv = b.W[:13380, [BI[f"hand{q}"]] + [BI[f"{f}{q}"] for f in FINGERS]].sum(1); wv = hv + b.W[:13380, BI[f"farmT{q}"]]
                nb = -(self.pose[0][BI[f"hand{q}"]] @ fig.mark.get("palm" + q)[2])
                front_ = self.skin_n @ nb
                if k == "bottom": over.append((self.skin[hv > .9], nb))
                else: under.append((self.skin[(wv > .6) & (front_ < -.15)], nb))
            if k == "bottom": over_ = over
            if relax_cloth:
                # only the body under the garment pushes on it (a hand resting on the shirt must not)
                own = ("pelvis", "spine1", "spine2", "chest", "neck") + tuple(x + s for s in SIDES for x in (("clav", "uarm", "uarmT", "farm", "farmT") if k == "top" else ("thigh", "thighT", "shin")))
                if k == "top" and b.spec["top"] == "tee": own = tuple(o for o in own if o[:4] != "farm")
                sel = b.W[:13380, [BI[o] for o in own]].sum(1) > .5; bv, bn = self.skin[sel], self.skin_n[sel]
                gap = .006
                if k == "top":
                    lo = self.cloth["bottom"]; nb = normals(lo, d["bottom"]["F"]); bv = np.concatenate([bv, lo]); bn = np.concatenate([bn, nb]); gap = .0055
                self.cloth[k] = relax(st, g["rest"], g["F"], pose, b, bv, bn, gap=gap, seed=len(self.fig.who) + (k == "top"), **{**dict(ease=1.03 if k == "bottom" else 1.05), **fig.spec.get("cloth", {}).get(k, {})})
            else: self.cloth[k] = st
        if getattr(fig, "pockets", ()):       # after the shirt has settled on the plain trousers
            self.cloth["bottom"] = pocket(self.cloth["bottom"], d["bottom"]["F"], over_, 1, self.sc, d["bottom"]["v0"][:, 2], d["top"]["hem"] + .004)
            self.cloth["top"] = pocket(self.cloth["top"], d["top"]["F"], under, -1, self.sc, d["top"]["v0"][:, 2], 9)
            self.hidden = b.W[:13380, [BI[f"f{i}{j}{q}"] for q in fig.pockets for i in range(2, 6) for j in (2, 3)]].sum(1) > .6      # inside the pocket
            self.cloth["bottom"] = tuck(self.cloth["bottom"], self.cloth["top"], d["top"]["F"], d["bottom"]["v0"][:, 2] > d["top"]["hem"] + .002, self.sc)
        self.shoes = [(p["kind"], lbs(p["rest"], p["W"], pose, b.J), p["F"]) for s in SIDES for p in d["shoes"][s]]
        h = BI["head"]; G, P, sc = pose
        self.head = lambda x: (np.asarray(x) - b.J[h]) @ G[h].T * sc + P[h]

    def trims(self):
        """collar, hems, seams, buttons, laces: (material key, vertices, faces)"""
        out = []; sc = self.sc
        for k in ("bottom", "top"):
            g = self.d[k]; v = self.cloth[k]; n = normals(v, g["F"])
            for lp in g["loops"]:
                c = v[lp["idx"]]
                c = dress.loop_smooth(c, 8)
                if lp["name"] == "neck" and g["kind"] == "shirt": out += dress.shirt_collar(c, self.pose[0][BI["chest"]], sc); continue
                out.append((k,) + dress.tube_mesh(c, {"neck": .0032, "hem": .0016, "cuff": .0018}[lp["name"]] * sc, True))
            for d in g["decals"]:
                p = np.einsum("nk,nkc->nc", d["w"], v[d["i"]]); q = np.einsum("nk,nkc->nc", d["w"], n[d["i"]]); q /= np.linalg.norm(q, axis=1, keepdims=True)
                if d["kind"] == "button": out += [("button",) + dress.disc(p[j] + q[j] * .0012 * sc, q[j], .0056 * sc, .0026 * sc) for j in range(len(p))]
                else: out.append((k + "line",) + dress.tube_mesh(p + q * .0002 * sc, .00125 * sc, d["closed"], 6))
        for s in SIDES:
            for c in self.d["laces"][s]: out.append(("lace",) + dress.tube_mesh(lbs(c, np.eye(len(BONES))[[BI[f"foot{s}"]] * len(c)], self.pose, self.b.J), .0028 * sc, False, 8))
        return out

    def covered(self):
        """surface the hair can rest on"""
        ks = [self.skin] + [self.cloth[k] for k in ("top",)]; ns = [self.skin_n, normals(self.cloth["top"], self.d["top"]["F"])]
        return np.concatenate(ks), np.concatenate(ns)

    # -- face details in rest space -------------------------------------------------------------------------------
    def eyes(self, look=None, close=0.0):
        """two spheres with an angle-from-gaze attribute (degrees)"""
        b = self.b; out = []
        W1 = np.zeros((1, len(BONES))); W1[0, BI["head"]] = 1
        for s, rng_ in (("L", (14598, 14670)), ("R", (14670, 14742))):
            e = b.rest[rng_[0]:rng_[1]]; c = (e.min(0) + e.max(0)) / 2; r = (e[:, 0].max() - e[:, 0].min()) / 2 * 0.985
            nu, nv = 56, 40; th = np.linspace(0, np.pi, nv); ph = np.linspace(0, 2 * np.pi, nu, endpoint=False)
            T, Q = np.meshgrid(th, ph, indexing="ij"); loc = np.stack([np.sin(T) * np.cos(Q), np.sin(T) * np.sin(Q), np.cos(T)], -1).reshape(-1, 3)
            ang = np.degrees(T).ravel(); bump = 0.06 * np.clip(1 - (ang / 33) ** 2, 0, 1); pts = loc * (r * (1 + bump))[:, None]
            F = [[i * nu + j, i * nu + (j + 1) % nu, (i + 1) * nu + (j + 1) % nu, (i + 1) * nu + j] for i in range(nv - 1) for j in range(nu)]
            cw = self.head(c[None])[0]; G = self.pose[0][BI["head"]]
            f = -G[:, 1]                                       # straight ahead
            if look is not None:
                g = np.asarray(look, float) - cw if np.ndim(look) == 1 and np.linalg.norm(look) > 2 else np.asarray(look, float); g = g / np.linalg.norm(g)
                a = np.degrees(np.arccos(np.clip(f @ g, -1, 1))); m = 24
                if a > m: ax = np.cross(f, g); g = rot_axis(ax, m * D2R) @ f
                u = G[:, 2]; el = np.degrees(np.arcsin(np.clip(g @ u, -1, 1))); e2 = np.clip(el, -16, 3.5); h_ = g - (g @ u) * u; h_ /= np.linalg.norm(h_); g = h_ * np.cos(e2 * D2R) + u * np.sin(e2 * D2R)   # eyes stay well inside the lids
                f = g
            x = np.cross(G[:, 2], f); x /= np.linalg.norm(x); y = np.cross(f, x); R = np.stack([x, y, f], 1)
            out.append((pts @ R.T * self.sc + cw, F, ang))
        return out

    def brows(self, rng=np.random.default_rng(5)):
        b = self.b; hv = b.rest[:13380]; bvh = BVHTree.FromPolygons([Vector(p) for p in hv], [tuple(f) for f in b.F]); out = []; male = b.spec["gender"] == "m"
        n = 420 if male else 330; K = 5
        for s in SIDES:
            m = 1 if s == "L" else -1; e = b.eyes[s]; k = abs(e[0]) / 0.030
            xs = np.array([-0.0170, -0.004, 0.009, 0.0200, 0.0275]) * k; zs = (np.array([0.0194, 0.0206, 0.0213, 0.0198, 0.0160]) + (-.0010 if male else 0.0008)) * k
            t = rng.beta(1.05, 1.15, n); x = np.interp(t, np.linspace(0, 1, 5), xs); z = np.interp(t, np.linspace(0, 1, 5), zs)
            th = np.interp(t, [0, .12, .35, .7, 1], [.0012, .0021, .0023, .0017, .0005]) * (1.35 if male else .92); off = rng.uniform(-1, 1, n); z = z + off * th
            L = np.interp(t, [0, .3, 1], [.0045, .0070, .0060]); tilt = np.interp(t, [0, .3, .7, 1], [30, 12, -2, -22]) - off * 14 + rng.normal(0, 4, n)
            P = np.empty((n, K, 3))
            for i in range(n):
                for j in range(K):
                    u = j / (K - 1); xx = e[0] + m * (x[i] + np.cos(tilt[i] * D2R) * L[i] * u); zz = e[2] + z[i] + np.sin(tilt[i] * D2R) * L[i] * u - .0012 * u * u
                    hit = bvh.ray_cast(Vector((xx, -0.5, zz)), Vector((0, 1, 0)))[0]; y = hit[1] if hit is not None else e[1] - .02
                    P[i, j] = (xx, y - .0006 - .0009 * np.sin(np.pi * u), zz)
            out.append(self.head(P.reshape(-1, 3)).reshape(P.shape))
        r = np.linspace(.00026, .00012, K) * (1.1 if male else 1) * self.sc
        return np.concatenate(out), np.repeat(r[None], len(out) * n, 0)

    def lashes(self):
        base = A.base(); b = self.b; out = []
        for nme in ("helper-l-eyelashes-2", "helper-r-eyelashes-2"):
            gi = [k for k, n in base["names"].items() if n == nme][0]
            F = [f for f, g in zip(base["f"], base["g"]) if g == gi]; ids = np.unique(F); rm = {i: j for j, i in enumerate(ids)}
            v = b.rest[ids]; out.append((self.head(v), [[rm[i] for i in f] for f in F]))
        return out
