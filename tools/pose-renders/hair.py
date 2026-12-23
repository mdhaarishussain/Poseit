"""Strand hair, grown in world space for the final pose so long hair falls with gravity over head, shoulders and clothes."""
import numpy as np
from scipy.spatial import cKDTree
from body import BI

HAIRLINE = np.array([(0, .064), (20, .0635), (38, .056), (52, .040), (64, .016), (76, -.014), (84, .000), (93, .018), (106, .010), (118, -.022), (135, -.050), (155, -.066), (180, -.070)])


HAIRLINE_F = HAIRLINE + np.stack([0 * HAIRLINE[:, 0], np.interp(HAIRLINE[:, 0], [0, 40, 60, 80, 100, 180], [-.003, -.005, -.010, -.004, 0, 0])], 1)


class Head:
    def __init__(self, b, F):
        self.b = b; self.line = HAIRLINE_F if b.spec["gender"] == "f" else HAIRLINE
        e = (b.eyes["L"] + b.eyes["R"]) / 2
        self.c = np.array([0, e[1] + 0.088, e[2] + 0.012]); self.ez = e[2]; self.eye = e
        v = b.rest[:13380]
        hd = b.W[:13380, BI["head"]] + b.W[:13380, BI["neck"]] > 0.95
        T = np.array([t for f in F for t in ((f[0], f[1], f[2]), (f[0], f[2], f[3]))])
        T = T[hd[T].all(1)]
        c = v[T].mean(1); nn = np.cross(v[T[:, 1]] - v[T[:, 0]], v[T[:, 2]] - v[T[:, 0]]); a = np.linalg.norm(nn, axis=1) / 2; nn /= 2 * a[:, None]
        out = ((c - self.c) * nn).sum(1) > 0
        ok = self.scalp(c) & out
        self.T, self.area, self.nrm = T[ok], a[ok], nn[ok]
        self.v = v
        self.scalp_v = self.scalp(v) & hd

    def scalp(self, p, grow=0.0):
        d = p - self.c; phi = np.degrees(np.abs(np.arctan2(d[:, 0], -d[:, 1])))
        zh = np.interp(phi, self.line[:, 0], self.line[:, 1]) + .0016 * np.sin(phi * .55) + .0010 * np.sin(phi * 1.7); z = p[:, 2] - self.ez
        ear = (abs(abs(d[:, 0]) - 0.078) < 0.016) & (z < 0.012) & (z > -0.06) & (abs(d[:, 1] - 0.0) < 0.036)
        return (z > zh - grow) & ~ear

    def roots(self, n, rng):
        i = rng.choice(len(self.T), n, p=self.area / self.area.sum()); r = rng.random((n, 2)); s = np.sqrt(r[:, :1])
        w = np.concatenate([1 - s, s * (1 - r[:, 1:]), s * r[:, 1:]], 1)
        return np.einsum("nk,nkc->nc", w, self.v[self.T[i]]), self.nrm[i]


def unit(v): return v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)


def grow(b, F, style, to_world, body_pts, body_nrm, count, gravity=np.array([0, 0, -1.0]), seed=3, wind=None, detail=1.0, fall=None, plane=None):
    """to_world(points) maps rest-space head points to the posed world (rigid). Returns strands (N,K,3), radius (N,K)."""
    rng = np.random.default_rng(seed); H = Head(b, F)
    R0 = to_world(np.zeros((1, 3)))[0]; Rm = np.stack([to_world(np.eye(3)[k][None])[0] - R0 for k in range(3)], 1); sc = np.cbrt(np.linalg.det(Rm)); Rm = Rm / sc
    inv = lambda p: ((p - R0) @ Rm) / sc
    vec = lambda d: d @ Rm.T
    c = H.c
    if style in ("short_quiff", "crop"):
        p, n = H.roots(count, rng); d = p - c; z = p[:, 2] - H.ez; phi = np.degrees(np.abs(np.arctan2(d[:, 0], -d[:, 1])))
        zh = np.interp(phi, HAIRLINE[:, 0], HAIRLINE[:, 1]); edge = np.clip((z - zh) / 0.012, 0, 1)
        topness = np.clip((z - 0.052) / 0.035, 0, 1); topness = topness * topness * (3 - 2 * topness)
        K = 7; s = np.linspace(0, 1, K)
        if style == "crop":
            L = (0.0025 + 0.0050 * topness) * (0.35 + .65 * edge) * rng.uniform(.8, 1.15, count)
            j = rng.normal(0, .55, (count, 3)); dirs = unit(n + j)
            j2 = rng.normal(0, .8, (count, 3))
            P = p[:, None] + dirs[:, None] * (s[None, :, None] * L[:, None, None]) + j2[:, None] * (s[None, :, None] ** 2 * L[:, None, None] * .35)
            rad = np.full((count, K), 0.00060)
        else:
            front = np.clip((-d[:, 1] + 0.01) / 0.09, 0, 1)
            L = (0.010 + topness * (0.020 + 0.014 * front)) * (0.45 + .55 * edge) * rng.uniform(.82, 1.12, count)
            side = np.sign(d[:, 0]) * np.clip(abs(d[:, 0]) / 0.05, 0, 1)
            flow_top = np.stack([0.55 + 0 * z, 0.70 + 0 * z, 0.10 + 0.32 * front], 1); flow_side = np.stack([0 * z, 0.55 + 0 * z, -0.85 + 0 * z], 1)
            flow = unit(flow_top * topness[:, None] + flow_side * (1 - topness[:, None]))
            clump = np.floor(p[:, :2] / 0.011) @ np.array([12.9898, 78.233]); cr = np.modf(np.abs(np.sin(clump) * 43758.5))[0][:, None]
            flow = unit(flow + (np.concatenate([cr, np.modf(cr * 7.3)[0], np.modf(cr * 3.1)[0]], 1) - .5) * 0.34 + rng.normal(0, .05, (count, 3)))
            P = np.empty((count, K, 3)); P[:, 0] = p; q = p.copy(); dr = unit(n * (0.35 + .55 * topness[:, None] * (.4 + .6 * front[:, None])) + flow * .7)
            for k in range(1, K):
                q = q + dr * (L / (K - 1))[:, None]; P[:, k] = q
                dr = unit(dr * .55 + flow * .45)
                rr = q - c; h = (rr * n).sum(1)
            # keep strands outside the skull
            t = cKDTree(H.v[H.scalp_v]); nv = unit(H.v[H.scalp_v] - c)
            for k in range(1, K):
                _, i = t.query(P[:, k]); h = ((P[:, k] - H.v[H.scalp_v][i]) * nv[i]).sum(1); P[:, k] += nv[i] * np.maximum(0, 0.0025 * k ** .5 - h)[:, None]
            rad = np.full((count, K), 0.00040) * np.linspace(1, .45, K)[None]
        return to_world(P.reshape(-1, 3)).reshape(P.shape), rad * sc

    if style == "bun" or style == "fan":
        p, n = H.roots(count, rng); K = 14 if style == "bun" else 30; s = np.linspace(0, 1, K); hs = H.v[H.scalp_v | ((b.W[:13380, BI["head"]] > .9) & (H.v[:, 2] > H.ez - .05))]; ud = unit(hs - c); ut = cKDTree(ud); ur = np.linalg.norm(hs - c, axis=1)
        clump = np.floor(np.degrees(np.arctan2(p[:, 0] - c[0], p[:, 2] - c[2])) / 5); lay = rng.random(count)
        if style == "bun":
            B = c + np.array([0, .064, .084]); ub = unit((B - c)[None])[0]; u0 = unit(p - c); om = np.arccos(np.clip(u0 @ ub, -1, 1)); so = np.maximum(np.sin(om), 1e-3)
            t = s[None] * .97; U = (np.sin((1 - t) * om[:, None]) / so[:, None])[..., None] * u0[:, None] + (np.sin(t * om[:, None]) / so[:, None])[..., None] * ub
            U = unit(U + np.array([0, 0, -.10]) * (np.sin(np.pi * s)[None, :, None] * np.clip((c[2] + .02 - p[:, 2]) / .05, 0, 1)[:, None, None]))      # side hair dips slightly over the ear
            dd, i = ut.query(U.reshape(-1, 3), k=4); w = 1 / np.maximum(dd, 1e-3); w /= w.sum(1, keepdims=True); rr = (ur[i] * w).sum(1).reshape(count, K)
            wob = .0014 * np.sin(clump * 2.4)[:, None] * np.sin(np.pi * s)[None]
            P = c + U * (rr + (.0022 + .0100 * lay[:, None]) * np.minimum(1, s * 5)[None] + wob)[..., None]; P[:, 0] = p
            m = int(count * .42); th0 = rng.uniform(0, 2 * np.pi, m); tilt = rng.normal(0, .55, m); C0 = B + ub * .024; a = unit(np.cross(ub, [1.0, 0, 0])[None])[0]; q = np.cross(ub, a); arc = th0[:, None] + s[None] * 2.3; rad_ = .034 + .010 * rng.random(m)
            ring = np.cos(arc)[..., None] * a + np.sin(arc)[..., None] * q; h = np.sin(tilt)[:, None] * (.8 + .2 * np.cos(arc * 2)); rb = np.cos(tilt)[:, None]
            Q = C0 + ring * (rad_[:, None] * rb)[..., None] + ub * (h * rad_[:, None])[..., None] * .85; P = np.concatenate([P, Q]); count = len(P)
            for sg in (1,) if fall == "tidy" else (-1, 1):       # a loose lock in front of each ear ("tidy": not on the side a partner leans against)
                k = 75; r_ = np.array([sg * .071, c[1] - .030, H.ez + .018]) + rng.normal(0, 1, (k, 3)) * [.0012, .0050, .0060]; ln = rng.uniform(.085, .118, k); u = s[None] * ln[:, None]
                q = np.stack([r_[:, :1] + sg * (.006 * np.sin(np.pi * np.clip(s / .7, 0, 1.25)))[None] + sg * .0025, r_[:, 1:2] - (.012 * np.sin(np.pi * s))[None], r_[:, 2:] - u], -1); q = q + rng.normal(0, .0009, (k, 1, 3)) * s[None, :, None] * 2; P = np.concatenate([P, q])
            count = len(P)
            return to_world(P.reshape(-1, 3)).reshape(P.shape), np.full((count, K), .00050 * detail) * sc * np.linspace(1, .8, K)[None]
        # fan: lying on the back, hair spread around the head on the ground plane
        pw = to_world(p); hc = to_world(np.array([[0, c[1], c[2] - .01]]))[0]; nrm = plane[1]; upw = vec(np.array([[0, 0, 1.0]]))[0]; upw = unit((upw - (upw @ nrm) * nrm)[None])[0]; rt = np.cross(upw, nrm)
        d = pw - hc; x, z_ = d @ rt, d @ upw; y0 = (pw - plane[0]) @ nrm; an = np.arctan2(x, z_); r0 = np.hypot(x, z_)
        # an even fan whose strands draw together into soft locks near the tips; length and wave change slowly around the head
        _, g = np.unique(np.floor(np.degrees(an) / 6.5) * 100 + np.floor(r0 / (.040 * sc)), return_inverse=True); ng = g.max() + 1; pick = lambda lo, hi: rng.uniform(lo, hi, ng)[g]
        mid = (np.bincount(g, an) / np.bincount(g))[g]; own = np.clip(an * .94, -1.95, 1.95) + rng.normal(0, .035, count); to = np.clip(mid * .94, -1.95, 1.95) + pick(-.03, .03)
        L = (.150 + .022 * np.sin(mid * 2.7 + .8) + pick(-.016, .022)) * sc * rng.uniform(.84, 1.0, count)
        sm = np.clip(s / .42, 0, 1); sm = sm * sm * (3 - 2 * sm); rim = .088 * sc
        R1 = r0[:, None] + (np.maximum(rim, r0) - r0)[:, None] * np.clip(s / .3, 0, 1)[None] + L[:, None] * np.clip((s - .12) / .88, 0, 1)[None]
        wave = (.0065 * np.sin(R1 / (.020 * sc) + (mid * 2.2 + pick(0, 1.1))[:, None]) * s[None] + .034 * np.sin(mid * 1.9 + .6)[:, None] * s[None] ** 1.6) * sc
        A_ = an[:, None] + (own - an)[:, None] * sm[None] + (to - own)[:, None] * (.62 * s ** 3)[None] + wave / R1
        yy = y0[:, None] * (1 - sm[None]) + (pick(.004, .016)[:, None] + .006 * lay[:, None]) * sc * sm[None] * (1 - .4 * s[None]) + .010 * sc * np.sin(np.pi * np.clip(s / .5, 0, 1))[None]
        P = hc - ((hc - plane[0]) @ nrm) * nrm + (np.sin(A_) * R1)[..., None] * rt + (np.cos(A_) * R1)[..., None] * upw + yy[..., None] * nrm; P[:, 0] = pw
        return P, np.full((count, K), .00052 * detail) * sc * np.linspace(1, .35, K)[None]

    # ---- long styles: guides integrated with gravity and collision ------------------------------------------
    NG = 900; K = 30 if style == "long_wavy" else 20
    part = 0.020 if style == "long_wavy" else -0.022
    p, n = H.roots(NG, rng); d = p - c
    sidev = np.where(p[:, 0] - part * np.clip(1 - (d[:, 1] / 0.09), 0, 1) > 0, 1.0, -1.0)
    backness = np.clip((d[:, 1] + 0.0) / 0.09, 0, 1); topn = np.clip((p[:, 2] - H.ez - 0.03) / 0.06, 0, 1)
    zlen = {"long_wavy": .385, "bob": .150}[style]
    L = zlen + (p[:, 2] - H.ez) * .75 + rng.uniform(-.012, .012, NG)
    if style == "long_wavy": L = L + 0.03 * backness
    step = L / (K - 1)
    layer = rng.random(NG); lay0 = np.clip(1 - topn, .12, 1)
    front = {'back': np.zeros(NG, bool), 'front': (d[:, 1] < 0.0), None: (d[:, 1] < -0.030) & (sidev < 0) | (d[:, 1] < -0.058)}[fall]
    dirs = unit(n * 0.34 + np.stack([sidev * 0.80 * (1 - .6 * backness), 0.34 + .35 * backness - .15 * (1 - topn), -0.25 + 0 * layer], 1))
    P = np.empty((NG, K, 3)); P[:, 0] = to_world(p); q = P[:, 0].copy(); dw = unit(vec(dirs)); g = unit(gravity)
    down_local = vec(np.array([[0, 0.12, -1.0]]))[0]
    hv = to_world(H.v[H.scalp_v | (b.W[:13380, BI["head"]] > .9)]); hs = H.v[H.scalp_v | (b.W[:13380, BI["head"]] > .9)]
    hn = vec(unit(hs - (c + np.array([0, 0, -0.02])))); ht = cKDTree(hv)
    bt = cKDTree(body_pts)
    for k in range(1, K):
        f = k / (K - 1)
        stiff = 0.70
        aim = unit(g * (0.5 + .5 * f) + down_local * max(0, .55 - f))
        if style == "long_wavy":      # past the jaw the hair runs down in front of or behind the shoulder, not over it
            lq = inv(q); low = np.clip((H.ez - 0.075 - lq[:, 2]) / 0.05, 0, 1); wide = np.clip((abs(lq[:, 0]) - 0.070) / 0.03, 0, 1)
            fb = np.where(front, -1.0, 1.0)
            aim = unit(aim + vec(np.stack([-np.sign(lq[:, 0]) * low * wide * 1.3, fb * low * 0.55, 0 * low], 1)))
        if wind is not None: aim = unit(aim + (wind(q) if callable(wind) else wind) * f * 1.1)
        dw = unit(dw * stiff + aim * (1 - stiff))
        old = q; q = q + dw * step[:, None] * sc
        # skull: stay a layer above it
        _, i = ht.query(q); h = ((q - hv[i]) * hn[i]).sum(1); need = (0.004 + (0.013 if style == 'long_wavy' else 0.011) * layer * np.where(k < 5, lay0, 1) * min(1, k / 4)) * sc
        near = np.linalg.norm(q - hv[i], axis=1) < 0.05
        q = q + hn[i] * (np.maximum(0, need - h) * near)[:, None]
        # keep the face clear
        lq = inv(q); face = (lq[:, 1] < c[1] - 0.030) & (lq[:, 2] < H.ez + 0.050) & (lq[:, 2] > H.ez - 0.135)
        lim = np.interp(lq[:, 2] - H.ez, [-.13, -.07, 0.0, .03, .05], [.052, .060, .067, .062, .045]) + 0.008 * layer
        push = np.where(face & (abs(lq[:, 0]) < lim), (lim - abs(lq[:, 0])) * sidev, 0)
        back = np.where(face & (lq[:, 1] < c[1] - 0.065), (c[1] - 0.065 - lq[:, 1]) * .5, 0)
        q = q + vec(np.stack([push, back, 0 * push], 1)) * sc
        # shoulders, chest, back
        dd, i = bt.query(q, k=3); m = body_pts[i].mean(1); bn = unit(body_nrm[i].mean(1)); h = ((q - m) * bn).sum(1)
        need = (0.004 + 0.012 * layer) * sc
        q = q + bn * (np.clip(need - h, 0, 0.03) * (dd[:, 0] < 0.05))[:, None]
        if plane is not None: h = (q - plane[0]) @ plane[1]; q = q + plane[1] * np.maximum(0, .003 + .012 * layer - h)[:, None]
        dw = unit(q - old); q = old + dw * step[:, None] * sc; P[:, k] = q
    for _ in range(4): P[:, 1:-1] = P[:, 1:-1] * .5 + (P[:, :-2] + P[:, 2:]) * .25
    s = np.linspace(0, 1, K)
    # children
    r, rn = H.roots(count, rng); rd = r - c
    rs = np.where(r[:, 0] - part * np.clip(1 - (rd[:, 1] / 0.09), 0, 1) > 0, 1.0, -1.0)
    key = lambda x, sd: np.concatenate([x, sd[:, None] * 0.04], 1)
    dd, i = cKDTree(key(p, sidev)).query(key(r, rs), k=3); w = 1 / np.maximum(dd, 1e-3) ** 2; w /= w.sum(1, keepdims=True)
    rel = P - P[:, :1]; C = np.einsum("nk,nkjc->njc", w, rel[i]); C = C + to_world(r)[:, None]
    near = P[i[:, 0]]
    cl = (0.62 * s ** 1.1)[None, :, None] * np.clip(1.25 - 6 * np.linalg.norm(C - near, axis=2, keepdims=True), 0, 1)
    C = C * (1 - cl) + near * cl
    jit = rng.normal(0, 1, (count, 3)) * 0.0032 * sc; C = C + jit[:, None] * (s ** .8)[None, :, None]
    if style == "long_wavy":
        gid = i[:, 0]; ph = rng.uniform(0, .7, NG)[gid] + np.round(np.arctan2(p[gid, 0] - c[0], -(p[gid, 1] - c[1])) * 2.2) * 1.9
        arc = s[None] * L[gid][:, None]; tang = unit(np.gradient(C, axis=1)); lat = unit(np.cross(tang, unit(C - to_world(c[None])[0]) + 1e-6))
        amp = 0.0085 * np.clip((arc - .07) / .12, 0, 1); C = C + lat * (amp * np.sin(arc * 2 * np.pi / 0.105 + ph[:, None]))[..., None] * sc
        C = C + unit(np.cross(lat, tang)) * (amp * .55 * np.cos(arc * 2 * np.pi / 0.105 + ph[:, None]))[..., None] * sc
    else:   # bob: ends turn in toward the neck
        lc = inv(C.reshape(-1, 3)).reshape(C.shape); ax = np.array([0, c[1] + 0.02, 0]); o = lc - ax; o[..., 2] = 0
        C = C - (unit(o) @ Rm.T) * (0.016 * np.clip((s - .72) / .28, 0, 1) ** 2)[None, :, None] * sc
    trim = rng.uniform(.90, 1.0, count); C = C[:, :1] + (C - C[:, :1]) * 1.0
    rad = 0.00045 * detail * np.where(s < .75, 1, np.interp(s, [.75, 1], [1, .35]))[None] * np.ones((count, 1))
    # drop strands that ended up inside the body
    return C, rad * sc
