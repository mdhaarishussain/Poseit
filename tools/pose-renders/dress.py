"""Clothes, shoes, eyes and colour masks for a Body. Everything is built from the CC0 base mesh (its 'tights' helper
layer) in the A-pose build space, then carried to the neutral rest pose with the body's own skin weights."""
import pickle
import numpy as np
import bpy, bmesh
from scipy.spatial import cKDTree
import assets as A
from body import BI, SIDES, BONES


def tights(b):
    base = A.base(); gi = [k for k, n in base["names"].items() if n == "helper-tights"][0]
    F = np.array([f for f, g in zip(base["f"], base["g"]) if g == gi])
    ids = np.unique(F); remap = -np.ones(len(b.v0), int); remap[ids] = np.arange(len(ids))
    return b.v0[ids].copy(), remap[F], b.W[ids].copy()


def smooth_verts(v, F, it, lam=0.5, mask=None):
    n = len(v); e = edges_of(F)
    deg = np.bincount(e.ravel(), minlength=n).astype(float)[:, None]
    for _ in range(it):
        s = np.zeros_like(v); np.add.at(s, e[:, 0], v[e[:, 1]]); np.add.at(s, e[:, 1], v[e[:, 0]])
        d = s / np.maximum(deg, 1) - v
        v = v + lam * d * (1 if mask is None else mask[:, None])
    return v


def edges_of(F):
    F = [list(f) for f in F]
    e = np.array([(f[i], f[(i + 1) % len(f)]) for f in F for i in range(len(f))]); e.sort(1)
    return np.unique(e, axis=0)


def normals(v, F):
    n = np.zeros_like(v)
    for k in (3, 4):
        f = np.array([x for x in F if len(x) == k])
        if len(f) == 0: continue
        c = np.cross(v[f[:, 2]] - v[f[:, 0]], v[f[:, k - 1 if k == 4 else 1]] - v[f[:, 1 if k == 4 else 0]])
        if k == 3: c = np.cross(v[f[:, 1]] - v[f[:, 0]], v[f[:, 2]] - v[f[:, 0]])
        else: c = np.cross(v[f[:, 2]] - v[f[:, 0]], v[f[:, 3]] - v[f[:, 1]])
        for i in range(k): np.add.at(n, f[:, i], c)
    return n / np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-12)


def cut(v, F, planes, hole=None):
    """planes: (point, normal, face filter fn on face-centre index array) ; removes the side the normal points to."""
    bm = bmesh.new()
    vs = [bm.verts.new(p) for p in v]
    for f in F: bm.faces.new([vs[i] for i in f])
    for p, n, ok in planes:
        faces = [f for f in bm.faces if ok(np.array(f.calc_center_median()))]
        geom = list({x for f in faces for x in f.verts}) + list({x for f in faces for x in f.edges}) + faces
        r = bmesh.ops.bisect_plane(bm, geom=geom, dist=1e-4, plane_co=p, plane_no=n, clear_outer=False)
        kill = [f for f in bm.faces if ok(np.array(f.calc_center_median())) and (np.array(f.calc_center_median()) - p) @ np.asarray(n) > 0]
        bmesh.ops.delete(bm, geom=kill, context="FACES")
    if hole is not None:      # elliptic neck opening: split along tangent planes, then drop what lies inside
        c0, ax, bf, bb, zlow = hole; tang = []
        for th in np.linspace(0, 2 * np.pi, 28, endpoint=False):
            bb_ = bb if np.sin(th) > 0 else bf; n = np.array([np.cos(th) / ax, np.sin(th) / bb_, 0]); n /= np.linalg.norm(n)
            tang.append((np.array([c0[0] + ax * np.cos(th), c0[1] + bb_ * np.sin(th), 0]), n))
        inzone = lambda q: q[2] > zlow and abs(q[0]) < ax * 1.5 and abs(q[1] - c0[1]) < 0.16
        for q, n in tang:
            fs = [f for f in bm.faces if inzone(f.calc_center_median())]
            bmesh.ops.bisect_plane(bm, geom=list({x for f in fs for x in f.verts}) + list({x for f in fs for x in f.edges}) + fs, dist=2e-3, plane_co=q, plane_no=n)
        kill = [f for f in bm.faces if inzone(f.calc_center_median()) and all((np.array(f.calc_center_median()) - q) @ n < 1e-5 for q, n in tang)]
        bmesh.ops.delete(bm, geom=kill, context="FACES")
        bmesh.ops.remove_doubles(bm, verts=bm.verts[:], dist=0.0028)
    left = set(bm.faces); best = []       # keep only the largest connected piece
    while left:
        st = [left.pop()]; comp = list(st)
        while st:
            f = st.pop()
            for e in f.edges:
                for g in e.link_faces:
                    if g in left: left.discard(g); st.append(g); comp.append(g)
        if len(comp) > len(best): best = comp
    keep = set(best); bmesh.ops.delete(bm, geom=[f for f in bm.faces if f not in keep], context="FACES")
    bmesh.ops.delete(bm, geom=[x for x in bm.verts if not x.link_faces], context="VERTS")
    bm.verts.index_update(); bm.verts.ensure_lookup_table()
    v2 = np.array([x.co[:] for x in bm.verts]); F2 = [[x.index for x in f.verts] for f in bm.faces]
    bm.free()
    return v2, F2


def subdivide(v, F, levels=1):
    me = bpy.data.meshes.new("t"); me.from_pydata(v.tolist(), [], [list(map(int, f)) for f in F]); me.update()
    o = bpy.data.objects.new("t", me); bpy.context.scene.collection.objects.link(o)
    m = o.modifiers.new("s", "SUBSURF"); m.levels = levels; m.boundary_smooth = "PRESERVE_CORNERS"
    ev = o.evaluated_get(bpy.context.evaluated_depsgraph_get()); me2 = ev.to_mesh()
    v2 = np.array([p.co[:] for p in me2.vertices]); F2 = [list(p.vertices) for p in me2.polygons]
    ev.to_mesh_clear(); bpy.data.objects.remove(o); bpy.data.meshes.remove(me)
    return v2, F2


def knn_weights(pts, src, W, k=6):
    d, i = cKDTree(src).query(pts, k=k)
    w = 1 / np.maximum(d, 1e-4) ** 2; w /= w.sum(1, keepdims=True)
    return np.einsum("vk,vkb->vb", w, W[i])


def drape(v, axis_fn, sel, slope, base_gap, body, body_sel, z0, z1, nz=70, na=48, down=True):
    """Lets cloth hang: along each azimuth the radius may shrink only by `slope` per metre going down from z1 to z0."""
    def cyl(p):
        c = axis_fn(p[:, 2]); d = p[:, :2] - c
        return np.linalg.norm(d, axis=1), np.arctan2(d[:, 1], d[:, 0]), c
    r, a, _ = cyl(body[body_sel]); z = body[body_sel][:, 2]
    zz = np.linspace(z1, z0, nz); aa = np.linspace(-np.pi, np.pi, na, endpoint=False)
    pts = np.stack([np.cos(a) * 0.15, np.sin(a) * 0.15, z], 1); t = cKDTree(pts)
    g = np.stack(np.meshgrid(zz, aa, indexing="ij"), -1).reshape(-1, 2)
    d, i = t.query(np.stack([np.cos(g[:, 1]) * 0.15, np.sin(g[:, 1]) * 0.15, g[:, 0]], 1), k=6)
    w = 1 / np.maximum(d, 1e-3) ** 2; R = ((r[i] * w).sum(1) / w.sum(1)).reshape(nz, na) + base_gap
    dz = abs(zz[1] - zz[0])
    for k in range(1, nz): R[k] = np.maximum(R[k], R[k - 1] - (slope(zz[k]) if callable(slope) else slope) * dz)
    for _ in range(3):
        R = (np.roll(R, 1, 1) + 2 * R + np.roll(R, -1, 1)) / 4
        R[1:-1] = (R[:-2] + 2 * R[1:-1] + R[2:]) / 4
    r0, a0, c0 = cyl(v[sel]); fz = np.clip((z1 - v[sel][:, 2]) / dz, 0, nz - 1.001); fa = ((a0 + np.pi) / (2 * np.pi) * na) % na
    i0 = fz.astype(int); j0 = fa.astype(int); u = fz - i0; w_ = fa - j0; j1 = (j0 + 1) % na
    Rg = (R[i0, j0] * (1 - u) * (1 - w_) + R[i0 + 1, j0] * u * (1 - w_) + R[i0, j1] * (1 - u) * w_ + R[i0 + 1, j1] * u * w_)
    out = v.copy(); blend = np.clip((z1 - v[sel][:, 2]) / 0.05, 0, 1)
    rn = r0 + (np.maximum(Rg, r0) - r0) * blend
    out[sel, :2] = c0 + np.stack([np.cos(a0), np.sin(a0)], 1) * rn[:, None]
    return out


def top(b, kind):
    v, F, W = tights(b); J = {n: b.joints0[BI[n]] for n in BONES}
    arm = W[:, [BI[x] for s in SIDES for x in (f"uarm{s}", f"uarmT{s}", f"farm{s}", f"farmT{s}", f"hand{s}")]].sum(1)
    vk = cKDTree(v)
    sleeve = {"tee": .52, "shirt": 1.90, "knit": 1.86}[kind]
    zcrotch = J["thighL"][2]; neck = J["neck"]
    hem = {"tee": zcrotch + 0.045, "shirt": zcrotch + 0.005, "knit": zcrotch + 0.075}[kind]
    is_arm = lambda c: arm[vk.query(c)[1]] > 0.55
    planes = [(np.array([0, 0, hem]), np.array([0, 0, -1.0]), lambda c: not is_arm(c))]
    for s in SIDES:
        if sleeve <= 1: a, c_ = J[f"uarm{s}"], J[f"farm{s}"]; t = sleeve
        else: a, c_ = J[f"farm{s}"], J[f"hand{s}"]; t = sleeve - 1
        n = (c_ - a) / np.linalg.norm(c_ - a); sg = 1 if s == "L" else -1
        planes.append((a + (c_ - a) * t, n, (lambda sg: lambda c: is_arm(c) and c[0] * sg > 0)(sg)))
        if sleeve <= 1:   # nothing of the forearm may stay
            planes.append((J[f"farm{s}"], (J[f"hand{s}"] - J[f"farm{s}"]) / np.linalg.norm(J[f"hand{s}"] - J[f"farm{s}"]), (lambda sg: lambda c: is_arm(c) and c[0] * sg > 0.16)(sg)))
    # neck opening: an ellipse seen from above, its front edge where the chest reaches the wanted height
    zf = neck[2] + {"tee": -0.058, "shirt": -0.035, "knit": -0.030}[kind]
    mid = v[(abs(v[:, 0]) < 0.02) & (arm < .3)]
    yf = np.interp(zf, *zip(*sorted((p[2], p[1]) for p in mid if p[1] < neck[1] - .02 and p[2] > neck[2] - .2)))
    yb = np.interp(neck[2] + 0.012, *zip(*sorted((p[2], p[1]) for p in mid if p[1] > neck[1] + .02 and p[2] > neck[2] - .2)))
    wide = {"tee": .088, "shirt": .070, "knit": .076}[kind] * (1.06 if b.spec["gender"] == "m" else 1.0)
    yc = neck[1] + 0.005
    hole = ((0, yc), wide, yc - yf, yb - yc, neck[2] - 0.16)
    pf, pb = np.array([0, yf, zf + 0.022]), np.array([0, yb, neck[2] + 0.034]); n = np.cross([1, 0, 0], pf - pb); n = n / np.linalg.norm(n); n = n if n[2] > 0 else -n
    planes.append((pf, n, lambda c: not is_arm(c) and abs(c[0]) < wide * 1.12))
    v2, F2 = cut(v, F, planes, hole)
    W2 = knn_weights(v2, v, W); arm2 = W2[:, [BI[x] for s in SIDES for x in (f"uarmT{s}", f"farm{s}", f"farmT{s}", f"hand{s}", f"uarm{s}")]].sum(1)
    # offsets
    N = normals(v2, F2)
    gap = {"tee": 0.007, "shirt": 0.009, "knit": 0.011}[kind]
    v3 = v2 + N * gap
    torso = arm2 < 0.5
    axis = lambda z: np.stack([0 * z, 0 * z + J["spine2"][1] - 0.005], 1)
    slope = {("tee", "f"): 0.62, ("tee", "m"): 0.24, ("shirt", "m"): 0.20, ("shirt", "f"): 0.3, ("knit", "f"): 0.40, ("knit", "m"): .3}[(kind, b.spec["gender"])]
    body = b.v0[:13380]; bw = b.W[:13380]
    core = (bw[:, [BI[x] for x in ("pelvis", "spine1", "spine2", "chest", "thighL", "thighR", "thighTL", "thighTR")]].sum(1) > 0.6)
    v3 = drape(v3, axis, np.where(torso)[0], slope, gap, body, np.where(core)[0], hem - 0.01, J["uarmL"][2] - 0.10)
    for s in SIDES:   # sleeves: loosen toward the hem
        a, c_ = J[f"uarm{s}"], J[f"farm{s}"]; ax = (c_ - a); L = np.linalg.norm(ax); ax = ax / L
        sg = 1 if s == "L" else -1
        sel = (arm2 > 0.5) & (v2[:, 0] * sg > 0)
        t = (v3[sel] - a) @ ax / L; ta = np.clip(t, 0, 1)
        c0 = a + np.outer(t * L, ax)
        if sleeve > 1:
            ax2 = (J[f"hand{s}"] - c_); L2 = np.linalg.norm(ax2); ax2 = ax2 / L2; t2 = (v3[sel] - c_) @ ax2 / L2
            c0 = np.where((t2 > 0)[:, None], c_ + np.outer(t2 * L2, ax2), c0)
        d = v3[sel] - c0; r = np.linalg.norm(d, axis=1, keepdims=True)
        ex = {"tee": 0.004 + 0.012 * np.clip((ta - .1) / .4, 0, 1), "shirt": 0.007 + 0.004 * ta, "knit": 0.007 + 0 * ta}[kind]
        tgt = r + ex[:, None]
        if kind == "tee": tgt = np.maximum(tgt, 0.052 if b.spec["gender"] == "f" else 0.062)
        v3[sel] = c0 + d / np.maximum(r, 1e-6) * tgt
    v3 = tidy_edges(v3, F2)
    seam = np.clip(1 - np.abs(arm2 - 0.5) / 0.45, 0, 1)
    v3 = smooth_verts(v3, F2, 8, 0.5, mask=np.where(boundary(F2, len(v3)), 0, seam))
    v3 = smooth_verts(v3, F2, 3, 0.4, mask=np.where(boundary(F2, len(v3)), 0, 1.0))
    v3 = push_out(v3, body, b_normals(b), gap * 0.8)
    v3, F3 = subdivide(v3, F2, 1)
    W3 = knn_weights(v3, v, W, 8); W3 = smooth_verts(W3, F3, 3, 0.5); W3 = np.maximum(W3, 0); W3 /= W3.sum(1, keepdims=True)
    dec = []; ray = caster(v3, F3)
    fy = lambda x, z: ray((x, -1.0, z), (0, 1, 0))
    if kind in ("shirt", "knit"):
        zt = max(p[2] for p in v3[boundary(F3, len(v3))] if abs(p[0]) < .02 and p[1] < neck[1]) if True else 0
        zs = np.linspace(min(zt, zf + .01) - .004, hem + .012, 60); m = 1 if b.spec["gender"] == "m" else -1
        for x in (.016 * m,): dec.append(bind(v3, F3, [q for q in (fy(x, z) for z in zs) if q is not None]))
        dec.append(bind(v3, F3, [q for q in (fy(0, z) for z in np.linspace(zs[0] - .025, hem + .055, 6)) if q is not None], "button"))
    return finish(b, v3, F3, W3, kind, decals=dec, hem=hem)


def boundary(F, n):
    e = np.array([sorted((f[i], f[(i + 1) % len(f)])) for f in F for i in range(len(f))]); u, c = np.unique(e, axis=0, return_counts=True)
    m = np.zeros(n, bool); m[u[c == 1].ravel()] = True
    return m


def b_normals(b):
    if not hasattr(b, "_n0"):
        base = A.base(); F = [f for f, g in zip(base["f"], base["g"]) if g == 0]
        b.F = F; b._n0 = normals(b.v0[:13380], F)
    return b._n0


def push_out(v, body, bn, gap, it=2):
    t = cKDTree(body)
    for _ in range(it):
        d, i = t.query(v, k=4); w = 1 / np.maximum(d, 1e-4); w /= w.sum(1, keepdims=True)
        p = np.einsum("vk,vkc->vc", w, body[i]); n = np.einsum("vk,vkc->vc", w, bn[i]); n /= np.linalg.norm(n, axis=1, keepdims=True)
        h = ((v - p) * n).sum(1); v = v + n * np.maximum(0, gap - h)[:, None]
    return v


def loops_of(F, n):
    """ordered boundary loops"""
    cnt = {}
    for f in F:
        for i in range(len(f)): a, c = f[i], f[(i + 1) % len(f)]; cnt[(min(a, c), max(a, c))] = cnt.get((min(a, c), max(a, c)), 0) + 1
    nx = {}
    for (a, c), k in cnt.items():
        if k == 1: nx.setdefault(a, []).append(c); nx.setdefault(c, []).append(a)
    out, seen = [], set()
    for st in nx:
        if st in seen: continue
        lp = [st]; seen.add(st)
        while True:
            q = [x for x in nx[lp[-1]] if x not in seen]
            if not q: break
            lp.append(q[0]); seen.add(q[0])
        if len(lp) > 8: out.append(lp)
    return out


def loop_smooth(c, it):
    """evens a closed loop, then gives it back its original width"""
    m = c.mean(0); r0 = np.linalg.norm(c - m, axis=1).mean()
    for _ in range(it): c = c * .5 + (np.roll(c, 1, 0) + np.roll(c, -1, 0)) * .25
    m2 = c.mean(0); return m2 + (c - m2) * (.955 * r0 / np.linalg.norm(c - m2, axis=1).mean())


def tidy_edges(v, F, it=30, rings=3):
    """evens out ragged cut edges along each opening, then eases the neighbouring rows in"""
    v = v.copy(); start = v.copy(); e = edges_of(F); n = len(v)
    for lp in loops_of(F, n):
        c = v[lp]
        # even spacing + smoothing
        c = loop_smooth(c, it)
        v[lp] = c
    bd = boundary(F, n); near = bd.astype(float); ring = bd.copy()
    for k in range(rings):
        q = ring.copy(); q[e[:, 0]] |= ring[e[:, 1]]; q[e[:, 1]] |= ring[e[:, 0]]; near[q & ~ring] = 1 - (k + 1) / (rings + 1); ring = q
    return smooth_verts(v, F, 10, .5, mask=np.where(bd, 0, near))


def tube_mesh(c, r, closed, n=10):
    c = np.asarray(c, float); k = len(c); T = (np.roll(c, -1, 0) - np.roll(c, 1, 0)) if closed else np.gradient(c, axis=0); T = T / np.maximum(np.linalg.norm(T, axis=1, keepdims=True), 1e-9)
    a = np.cross(T[0], [0.3, .2, 1.0]); a /= np.linalg.norm(a); th = np.linspace(0, 2 * np.pi, n, endpoint=False); V = []
    for p, t in zip(c, T): a = a - (a @ t) * t; a /= np.linalg.norm(a); V.append(p + r * (np.outer(np.cos(th), a) + np.outer(np.sin(th), np.cross(t, a))))
    return np.concatenate(V), [[i * n + j, i * n + (j + 1) % n, ((i + 1) % k) * n + (j + 1) % n, ((i + 1) % k) * n + j] for i in range(k if closed else k - 1) for j in range(n)]


def disc(p, nrm, r, h, n=18):
    a = np.cross(nrm, [0.2, .1, 1.0]); a /= np.linalg.norm(a); b_ = np.cross(nrm, a); th = np.linspace(0, 2 * np.pi, n, endpoint=False); ring = np.outer(np.cos(th), a) + np.outer(np.sin(th), b_)
    V = np.concatenate([p + ring * r, p + ring * r + nrm * h * .7, p + ring * r * .8 + nrm * h, p + ring * r * .6 + nrm * h * .6, [p + nrm * h * .6]])
    return V, [[k * n + j, k * n + (j + 1) % n, (k + 1) * n + (j + 1) % n, (k + 1) * n + j] for k in range(3) for j in range(n)] + [[3 * n + j, 3 * n + (j + 1) % n, 4 * n] for j in range(n)]


def shirt_collar(c, R, sc):
    """a folded shirt collar standing on the posed neck opening, open at the front"""
    ctr = c.mean(0); up = R[:, 2]; fr = -R[:, 1]; d = c - ctr; flat = d - np.outer(d @ up, up); x = flat @ R[:, 0]; y = flat @ fr; ang = np.degrees(np.arctan2(x, y))
    o = np.argsort(ang); A_ = np.linspace(9, 351, 76); src = ang[o] % 360; q = np.argsort(src); cs = c[o][q]; ss = src[q]
    L = np.stack([np.interp(A_, np.concatenate([ss - 360, ss, ss + 360]), np.tile(cs[:, k], 3)) for k in range(3)], 1)
    out = L - ctr; out = out - np.outer(out @ up, up); out /= np.linalg.norm(out, axis=1, keepdims=True); f = np.clip(1 - np.minimum(A_, 360 - A_) / 60, 0, 1)
    st = (.026 - .010 * f)[:, None] * sc; fall = (.032 + .030 * f ** 1.5)[:, None] * sc; tang = np.where((A_ < 180)[:, None], 1.0, -1.0) * np.gradient(L, axis=0); tang /= np.linalg.norm(tang, axis=1, keepdims=True)
    side = np.where(A_ < 180, 1.0, -1.0)[:, None] * R[:, 0]
    r0 = L - out * .001 * sc; r1 = L + up * st - out * .005 * sc; r2 = r1 + out * .005 * sc + up * .0025 * sc; r3 = r1 + out * .011 * sc - up * .003 * sc
    slope = up * .80 - out * .42; r5 = r3 - slope * fall + side * (.012 * f ** 2)[:, None] * sc + fr * (.010 * f)[:, None] * sc; r4 = (r3 + r5) / 2 + out * .0015 * sc
    rows = [r0, r1, r2, r3, r4, r5]; n = len(L); V = np.concatenate(rows); th = .0016 * sc
    V2 = V + 0; F = [[i * n + j, i * n + j + 1, (i + 1) * n + j + 1, (i + 1) * n + j] for i in range(5) for j in range(n - 1)]
    edge = np.concatenate([r3[:1], r4[:1], r5, r4[-1:], r3[-1:]])
    return [("top", V2, F), ("top",) + tube_mesh(edge, th, False, 8)]


def bind(v, F, pts, kind="line", closed=False):
    """ties points to the garment surface: triangle vertices and barycentric weights"""
    from mathutils.bvhtree import BVHTree
    from mathutils import Vector
    T = np.array([t for f in F for t in (((f[0], f[1], f[2]), (f[0], f[2], f[3])) if len(f) == 4 else ((f[0], f[1], f[2]),))])
    bvh = BVHTree.FromPolygons([Vector(p) for p in v], [tuple(map(int, t)) for t in T]); I, Wt = [], []
    for p in pts:
        q, _, fi, _ = bvh.find_nearest(Vector(p)); t = T[fi]; a, b_, c = v[t]; M = np.stack([b_ - a, c - a], 1); uv = np.linalg.lstsq(M, np.array(q) - a, rcond=None)[0]
        I.append(t); Wt.append([1 - uv.sum(), uv[0], uv[1]])
    return dict(i=np.array(I), w=np.array(Wt), kind=kind, closed=closed)


def caster(v, F):
    from mathutils.bvhtree import BVHTree
    from mathutils import Vector
    bvh = BVHTree.FromPolygons([Vector(p) for p in v], [tuple(map(int, f)) for f in F])
    def ray(o, d):
        h = bvh.ray_cast(Vector(o), Vector(d))[0]; return None if h is None else np.array(h)
    return ray


def finish(b, v, F, W, kind, **k):
    neck = b.joints0[BI["neck"]]; lps = []
    for lp in loops_of(F, len(v)):
        c = v[lp].mean(0); lps.append(dict(idx=np.array(lp), name="neck" if kind != "trousers" and abs(c[0]) < .05 and c[2] > neck[2] - .14 else "cuff" if kind != "trousers" and abs(c[0]) > .12 else "hem"))
    k["loops"] = lps
    return dict(v0=v, F=F, W=W, rest=b.to_rest(v, W), kind=kind, bd=boundary(F, len(v)), **k)


def trousers(b, kind="straight"):
    v, F, W = tights(b); J = {n: b.joints0[BI[n]] for n in BONES}
    vk = cKDTree(v); male = b.spec["gender"] == "m"
    arm = W[:, [BI[x] for s in SIDES for x in (f"uarm{s}", f"uarmT{s}", f"farm{s}", f"farmT{s}", f"hand{s}")]].sum(1)
    waist = J["thighL"][2] + (0.115 if male else 0.135); hem = J["footL"][2] + 0.012
    F = np.array([f for f in F if arm[f].max() < 0.3])
    v2, F2 = cut(v, F, [(np.array([0, 0, waist]), np.array([0, 0, 1.0]), lambda c: True), (np.array([0, 0, hem]), np.array([0, 0, -1.0]), lambda c: True)])
    N = normals(v2, F2); gap = 0.007; v3 = v2 + N * gap
    body = b.v0[:13380]; bw = b.W[:13380]
    for s in SIDES:
        sg = 1 if s == "L" else -1
        h, k_, a = J[f"thigh{s}"], J[f"shin{s}"], J[f"foot{s}"]
        def axis(z, h=h, k_=k_, a=a):
            x = np.interp(z, [a[2], k_[2], h[2]], [a[0], k_[0], h[0]]); y = np.interp(z, [a[2], k_[2], h[2]], [a[1] + .004, k_[1] + .012, h[1]])
            return np.stack([x, y], 1)
        zt = h[2] - 0.13
        sel = np.where((v3[:, 0] * sg > 0) & (v3[:, 2] < zt + .02))[0]
        legb = np.where((body[:, 0] * sg > 0) & (bw[:, [BI[f"thigh{s}"], BI[f"thighT{s}"], BI[f"shin{s}"]]].sum(1) > 0.6) & (body[:, 2] < zt + 0.05))[0]
        v3 = drape(v3, axis, sel, 0.045 if male else 0.035, gap, body, legb, hem - .01, zt)
    v3 = tidy_edges(v3, F2, 12)
    v3 = smooth_verts(v3, F2, 3, 0.4, mask=np.where(boundary(F2, len(v3)), 0, 1.0))
    v3 = push_out(v3, body, b_normals(b), gap * .8)
    v3, F3 = subdivide(v3, F2, 1)
    W3 = knn_weights(v3, v, W, 8); W3 = smooth_verts(W3, F3, 3, 0.5); W3 = np.maximum(W3, 0); W3 /= W3.sum(1, keepdims=True)
    ray = caster(v3, F3); dec = []; yc = J["pelvis"][1] + .01
    az = lambda deg, z: ray((np.sin(np.radians(deg)) * .6, yc - np.cos(np.radians(deg)) * .6, z), (-np.sin(np.radians(deg)), np.cos(np.radians(deg)), 0))
    ok = lambda P: [p for p in P if p is not None]
    dec.append(bind(v3, F3, ok([az(1.5, z) for z in np.linspace(waist - .02, waist - .115, 24)])))
    dec.append(bind(v3, F3, ok([az(9 * m_, z) for m_, z in zip(np.interp(np.linspace(0, 1, 30), [0, .75, 1], [1, 1, .18]), np.linspace(waist - .02, waist - .125, 30))])))
    for s in SIDES:
        sg = 1 if s == "L" else -1; t = np.linspace(0, 1, 24)
        dec.append(bind(v3, F3, ok([az(sg * (34 + 48 * u ** .8), waist - .02 - .125 * u ** 1.25) for u in t])))
        P = [(26, .060)] * 0 + [(a, .055) for a in np.linspace(20, 50, 10)] + [(50, z) for z in np.linspace(.055, .155, 10)] + [(a, .155 + .012 * (1 - abs(a - 35) / 15)) for a in np.linspace(50, 20, 10)] + [(20, z) for z in np.linspace(.155, .055, 10)]
        dec.append(bind(v3, F3, ok([az(180 - sg * a, waist - z) for a, z in P]), closed=True))
        h, k_, a = J[f"thigh{s}"], J[f"shin{s}"], J[f"foot{s}"]; seam_ = []
        for z in np.linspace(waist - .02, hem + .004, 110):
            ax = np.array([np.interp(z, [a[2], k_[2], h[2]], [a[0], k_[0], h[0]]), np.interp(z, [a[2], k_[2], h[2]], [a[1] + .006, k_[1] + .012, h[1] + .005]), z]); seam_.append(ray(ax + [sg * .5, 0, 0], (-sg, 0, 0)))
        dec.append(bind(v3, F3, ok(seam_)))
    return finish(b, v3, F3, W3, "trousers", waist=waist, decals=dec)


def shoe(b, s):
    """A plain low trainer lofted around the bare foot, in rest space. Returns upper and sole."""
    foot = np.where(b.W[:13380, [BI[f"foot{s}"], BI[f"toe{s}"]]].sum(1) > 0.5)[0]
    p = b.rest[foot]; a = b.J[BI[f"foot{s}"]]; t = b.J[BI[f"toe{s}"]]
    d = np.array([t[0] - a[0], t[1] - a[1], 0]); d /= np.linalg.norm(d); lat = np.array([-d[1], d[0], 0])
    o = np.array([a[0], a[1], 0]); u = (p - o) @ d; w = (p - o) @ lat; z = p[:, 2]
    u0, u1 = u.min() - 0.006, u.max() + 0.012; K = 26; M = 28
    us = u0 + (u1 - u0) * (0.5 - 0.5 * np.cos(np.linspace(0, np.pi, K)))
    c, hw, ht = [], [], []
    for x in us:
        sel = abs(u - np.clip(x, u.min() + .012, u.max() - .012)) < 0.014
        low = sel & (z < 0.05)
        l, r = np.percentile(w[low], [1, 99]); c.append((l + r) / 2); hw.append((r - l) / 2 + 0.007); ht.append(np.percentile(z[sel], 99) + 0.008)
    f = lambda q, it=2: np.array([np.mean(q[max(0, i - it):i + it + 1]) for i in range(len(q))])
    c, hw, ht = f(np.array(c)), f(np.array(hw)), f(np.array(ht), 1)
    q = (us - u0) / (u1 - u0)
    rt = np.sqrt(np.clip(1 - (np.clip(q - .80, 0, 1) / .20) ** 2, 0.0, 1)); rh = np.sqrt(np.clip(1 - (np.clip(.14 - q, 0, 1) / .14) ** 2, 0.0, 1))
    hw = np.maximum(hw * np.minimum(rt, rh), 0.004)
    collar = 0.088
    ht = np.minimum(ht, collar); ht = np.maximum(ht, 0.045); ht = np.where(q > .8, 0.02 + (ht - 0.02) * np.maximum(rt, 0.05) ** .8, ht)
    ht = np.where(q < .12, collar * .97, ht)
    def ring(i, hwk, z0, z1, n1=2.6):
        th = np.linspace(-np.pi / 2, 1.5 * np.pi, M, endpoint=False); cs, sn = np.cos(th), np.sin(th)
        e = 2 / n1
        x = np.sign(cs) * abs(cs) ** e * hwk; y = np.sign(sn) * abs(sn) ** e
        return x, z0 + (y + 1) / 2 * (z1 - z0)
    def loft(rows, toe=0.0):
        V, FF = [], []
        for i, (x, zz) in enumerate(rows): V.append(o + np.outer(np.full(M, us[i] - toe * q[i] ** 8), d) + np.outer(c[i] + x, lat) + np.outer(zz, [0, 0, 1.0]))
        n = len(rows)
        for i in range(n - 1):
            for j in range(M): FF.append([i * M + j, i * M + (j + 1) % M, (i + 1) * M + (j + 1) % M, (i + 1) * M + j])
        FF.append(list(range(M))[::-1]); FF.append([(n - 1) * M + j for j in range(M)])
        return np.concatenate(V), FF
    upper = loft([ring(i, hw[i] - .001, 0.001, ht[i], 2.3) for i in range(K)], toe=.005)      # the toe cap ends just behind the front edge of the sole
    spring = 0.010 * np.clip((q - .75) / .25, 0, 1) ** 2
    sole = loft([ring(i, hw[i] + 0.0055, -0.022 + spring[i], 0.006 + spring[i] * .8, 6.0) for i in range(K)])
    out = []; lace = []
    for u_ in (.43, .50, .57, .64):        # laces across the instep
        i = int(np.argmin(abs(q - u_))); x, zz = ring(i, hw[i], -0.004, ht[i], 2.3); sel = np.argsort(x); top_ = [j for j in sel if zz[j] > ht[i] * .72]
        lace.append(o + np.outer(np.full(len(top_), us[i]) , d) + np.outer(c[i] + x[top_], lat) + np.outer(zz[top_] + .0010, [0, 0, 1.0]))
    b._lace = getattr(b, "_lace", {}); b._lace[s] = lace
    ti = (t - o) @ d
    for (V, FF), k in ((upper, "upper"), (sole, "sole")):
        W = np.zeros((len(V), len(BONES))); x = np.clip(((V - o) @ d - (ti - 0.018)) / 0.036, 0, 1); x = x * x * (3 - 2 * x)
        W[:, BI[f"toe{s}"]] = x; W[:, BI[f"foot{s}"]] = 1 - x
        out.append(dict(rest=V, F=FF, W=W, kind=k))
    return out


def masks(b):
    """per-vertex colour weights on the body: lips, blush, nose tip, eyelids (from where the CC0 morph targets act)."""
    n = 13380; m = {}
    def mag(names, lo=.25, hi=.7):
        a = np.zeros(n)
        for t in names:
            i, d = A.target(t); q = np.linalg.norm(d, axis=1); ok = i < n; a[i[ok]] = np.maximum(a[i[ok]], (q / q.max())[ok])
        return np.clip((a - lo) / (hi - lo), 0, 1)
    m["lips"] = np.maximum(mag(["mouth/mouth-upperlip-volume-incr"], .12, .4), mag(["mouth/mouth-lowerlip-volume-incr"], .12, .4))
    m["blush"] = mag(["cheek/l-cheek-volume-incr", "cheek/r-cheek-volume-incr"], .1, 1.0)
    m["nose"] = mag(["nose/nose-volume-incr"], .3, 1)
    m["lid"] = mag(["eyes/l-eye-height2-incr", "eyes/r-eye-height2-incr"], .3, 1)
    return m


def build(b):
    """All rest-space parts of one person (cached)."""
    cache = A.WORK / f"dress_{b.name}.pkl"; b_normals(b)
    import hashlib
    key = hashlib.md5(b"".join((A.HERE / f).read_bytes() for f in ("dress.py", "body.py")) + repr(b.spec).encode()).hexdigest()
    if cache.exists():
        d = pickle.load(open(cache, "rb"))
        if d.get("key") == key: return d
    d = dict(key=key, top=top(b, b.spec["top"]), bottom=trousers(b), shoes={s: shoe(b, s) for s in SIDES}, masks=masks(b))
    d["laces"] = b._lace
    # which body faces stay visible
    J = {n: b.joints0[BI[n]] for n in BONES}
    cov = np.zeros(13380, bool)
    for g in (d["top"], d["bottom"]):
        bdp = g["v0"][g["bd"]]
        near = cKDTree(bdp).query(b.v0[:13380])[0]
        dist, i = cKDTree(g["v0"]).query(b.v0[:13380])
        nn = normals(g["v0"], g["F"])
        inside = ((g["v0"][i] - b.v0[:13380]) * nn[i]).sum(1) > -0.002
        rim = g["bd"].copy(); ed = edges_of(g["F"])
        for _ in range(2):
            q = rim.copy(); q[ed[:, 0]] |= rim[ed[:, 1]]; q[ed[:, 1]] |= rim[ed[:, 0]]; rim = q
        cov |= inside & (dist < 0.09) & (near > 0.022) & ~rim[i]
    feet = b.W[:13380, [BI[x + s] for s in SIDES for x in ("foot", "toe")]].sum(1) > 0.6
    cov |= feet & (b.rest[:13380, 2] < 0.075)
    F = [f for f in b.F if not cov[f].all()]
    d["skinF"] = F
    pickle.dump(d, open(cache, "wb"))
    return d
