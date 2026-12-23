"""Plain geometric props. Each builder gets a Ctx (marker positions after the solve) and returns Blender objects."""
import math
import numpy as np
import bpy
import render as R
from body import BI

WOOD, METAL, PALE, DARK, CREAM, CORAL, TEAL = (.42, .25, .13), (.13, .14, .16), (.78, .72, .64), (.05, .05, .06), (.86, .80, .70), (.80, .22, .12), (.10, .26, .27)


def Rz(a): a = math.radians(a); return np.array([[math.cos(a), -math.sin(a), 0], [math.sin(a), math.cos(a), 0], [0, 0, 1.0]])


class Ctx:
    def __init__(self, scene, X, posed):
        self.S, self.P = scene, posed; Q, self.camh = scene.unpack(X[None]); self.Q = Q[0]; self.camh = self.camh[0]
        self.fks = [f.fk(Q[:, i]) for i, f in enumerate(scene.figs)]; self.mats = {}
    def m(self, name): return self.S.marker(self.fks, name)[0][0]
    def n(self, name): return self.S.marker(self.fks, name)[1][0]
    def joint(self, b, i=0): return self.fks[i][1][0, BI[b]]
    def rot(self, b, i=0): return self.fks[i][0][0, BI[b]]
    def yaw(self, i=0): return self.S.figs[i].yaw
    def fwd(self, i=0): return Rz(self.yaw(i)) @ np.array([0, -1.0, 0])
    def left(self, i=0): return Rz(self.yaw(i)) @ np.array([1.0, 0, 0])
    def sup(self, d, i=0, bones=None, cloth=True):
        """smallest coordinate of the posed person along direction d (skin of the given bones, plus the clothes)"""
        p = self.P[i]; b = p.b; W = b.W[:13380]; v = p.skin if bones is None else p.skin[W[:, [BI[x] for x in bones]].sum(1) > .5]; r = (v @ np.asarray(d, float)).min()
        if cloth: g = p.cloth["top"]; r = min(r, (g @ np.asarray(d, float)).min())
        return r
    def mat(self, c, rough=.6, metal=0, coat=0):
        k = (tuple(c), rough, metal, coat)
        if k not in self.mats: self.mats[k] = R.mat(f"prop{len(self.mats)}", c, rough=rough, spec=.35, metal=metal, coat=coat)
        return self.mats[k]


def bevel(o, w=.008, seg=3):
    m = o.modifiers.new("b", "BEVEL"); m.width = w; m.segments = seg; m.limit_method = "ANGLE"; return o


def box(c, center, size, rot=np.eye(3), color=PALE, bev=.008, rough=.65, metal=0):
    s = np.asarray(size, float) / 2; V = np.array([[x, y, z] for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * s
    F = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    o = R.mesh("box", V @ np.asarray(rot).T + np.asarray(center, float), F, c.mat(color, rough, metal), smooth=False); return bevel(o, min(bev, min(size) * .4)) if bev else o


def tube(c, pts, r, color=METAL, rough=.35, metal=.6, n=20, closed=False, cap=True):
    """round tube along a polyline; r scalar or per point"""
    pts = np.asarray(pts, float); k = len(pts); r = np.broadcast_to(r, (k,)); T = np.gradient(pts, axis=0) if not closed else np.roll(pts, -1, 0) - np.roll(pts, 1, 0)
    T /= np.linalg.norm(T, axis=1, keepdims=True); up = np.array([0, 0, 1.0]) if abs(T[0][2]) < .9 else np.array([1.0, 0, 0]); V = []
    a = np.cross(T[0], up); a /= np.linalg.norm(a)
    for p, t, q in zip(pts, T, r):
        a = a - (a @ t) * t; a /= np.linalg.norm(a); b = np.cross(t, a); th = np.linspace(0, 2 * np.pi, n, endpoint=False)
        V.append(p + q * (np.outer(np.cos(th), a) + np.outer(np.sin(th), b)))
    F = [[i * n + j, i * n + (j + 1) % n, ((i + 1) % k) * n + (j + 1) % n, ((i + 1) % k) * n + j] for i in range(k if closed else k - 1) for j in range(n)]
    if cap and not closed: F += [list(range(n))[::-1], [(k - 1) * n + j for j in range(n)]]
    return R.mesh("tube", np.concatenate(V), F, c.mat(color, rough, metal))


def lathe(c, base, axis, prof, color, rough=.5, n=40, coat=0):
    """prof: (radius, height) pairs along axis from base"""
    axis = np.asarray(axis, float); axis /= np.linalg.norm(axis); a = np.cross(axis, [0, 1.0, 0.1]); a /= np.linalg.norm(a); b = np.cross(axis, a); th = np.linspace(0, 2 * np.pi, n, endpoint=False)
    V = np.concatenate([base + axis * h + max(r, 1e-4) * (np.outer(np.cos(th), a) + np.outer(np.sin(th), b)) for r, h in prof]); k = len(prof)
    F = [[i * n + j, i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j] for i in range(k - 1) for j in range(n)]
    return R.mesh("lathe", V, F, c.mat(color, rough, 0, coat))


# ---- furniture and architecture -------------------------------------------------------------------------------------
def seat_z(c, i=0, gap=.0): return min(c.m(f"{i}:buttockL")[2], c.m(f"{i}:buttockR")[2], c.m(f"{i}:thighbackL")[2] + .02, c.m(f"{i}:thighbackR")[2] + .02) - .012 - gap


def legs(c, ctr, w, d, h, rot, r=.014, color=METAL, splay=.03):
    out = []
    for x in (-1, 1):
        for y in (-1, 1):
            a = ctr + rot @ np.array([x * w, y * d, 0]); b = ctr + rot @ np.array([x * (w + splay), y * (d + splay), 0]); a[2], b[2] = h, 0.0
            out.append(tube(c, [a, b], [r, r * .8], color))
    return out


def chair(c, i=0, back=True, yaw=None, color=WOOD, shift=0.0, seat=None, flip=False, size=.42):
    y = c.yaw(i) if yaw is None else yaw; rot = Rz(y); z = seat_z(c, i) if seat is None else seat
    hip = (c.joint("thighL", i) + c.joint("thighR", i)) / 2; f = rot @ np.array([0, -1.0, 0]); ctr = hip + f * (.10 + shift); ctr[2] = 0
    o = [box(c, ctr + [0, 0, z - .018], (size, size, .036), rot, color, .014)] + legs(c, ctr, size * .42, size * .42, z - .03, rot)
    if back:
        s = 1 if flip else -1; bz = z + .40
        p = lambda x, k, zz: ctr + rot @ np.array([x, 0, 0]) + f * s * (size * .46 + .05 * k) + np.array([0, 0, zz])
        o += [tube(c, [p(x, 0, z - .02), p(x, .6, z + .2), p(x, 1, bz)], .012) for x in (-size * .42, size * .42)]
        o.append(box(c, p(0, .85, z + .315), (size * .98, .022, .17), rot, color, .010))
    return o


def bench(c, length=1.6, i=0, yaw=None, back=False, z=None, depth=.42, ctr=None, color=WOOD, fwd=.12, base=PALE):
    y = c.yaw(i) if yaw is None else yaw; rot = Rz(y); z = seat_z(c, i) if z is None else z
    hip = (c.joint("thighL", i) + c.joint("thighR", i)) / 2 if ctr is None else np.asarray(ctr, float); f = rot @ np.array([0, -1.0, 0]); p = hip + f * fwd; p[2] = 0
    o = [box(c, p + [0, 0, z - .022], (length, depth, .044), rot, color, .012)]
    for x in (-.40, .40): o.append(box(c, p + rot @ np.array([x * length, 0, 0]) + [0, 0, (z - .044) / 2], (.06, depth * .8, z - .044), rot, METAL, .008))
    if back:
        for k in (.18, .34): o.append(box(c, p - f * (depth * .5 + .02 + k * .18) + [0, 0, z + k], (length, .026, .10), rot, color, .010))
        for x in (-.42, .42): o.append(box(c, p + rot @ np.array([x * length, 0, 0]) - f * (depth * .5 + .045) + [0, 0, z + .18], (.05, .03, .46), rot, METAL, .008))
    return o


def cube_seat(c, i=0, size=(.55, .45), yaw=None, z=None, color=PALE, fwd=.06):
    y = c.yaw(i) if yaw is None else yaw; rot = Rz(y); z = seat_z(c, i) if z is None else z
    hip = (c.joint("thighL", i) + c.joint("thighR", i)) / 2; p = hip + rot @ np.array([0, -fwd, 0]); p[2] = z / 2
    return [box(c, p, (size[0], size[1], z), rot, color, .015)]


def stool(c, i=0, rung=None, color=WOOD):
    z = seat_z(c, i); hip = (c.joint("thighL", i) + c.joint("thighR", i)) / 2; p = hip + c.fwd(i) * .07; p[2] = 0; rot = Rz(c.yaw(i) + 20)
    o = [lathe(c, p + [0, 0, z - .045], [0, 0, 1], [(0, 0), (.155, 0), (.170, .012), (.172, .034), (.160, .045), (0, .045)], color)] + legs(c, p, .10, .10, z - .03, rot, .013, splay=.075)
    h = rung if rung is not None else z * .38; k = .10 + .075 * (1 - h / z); q = [p + rot @ np.array([x * k, y * k, 0]) + [0, 0, h] for x, y in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
    o += [tube(c, [q[j], q[(j + 1) % 4]], .009) for j in range(4)]; return o


def slab(c, p, normal, color=(.70, .60, .50), w=6.0, h=4.5, t=.12, bottom=0.0):
    """a wall whose surface passes through p and faces `normal` (horizontal)"""
    n = np.array([normal[0], normal[1], 0.0]); n /= np.linalg.norm(n); rot = np.stack([np.cross([0, 0, 1.0], n), n, [0, 0, 1.0]], 1); ctr = np.array([p[0], p[1], 0]) - n * t / 2 + [0, 0, bottom + h / 2]
    return box(c, ctr, (w, t, h), rot, color, .004, .9)


def side_wall(c, x, side, y=0.0, color=(.70, .60, .50), front=.35, depth=3.0):
    """wall seen from its end: fills the frame beyond x on that side"""
    return box(c, ((x + side * 1.5), y - front + depth / 2, 2.2), (3.0, depth, 4.4), np.eye(3), color, .012, .9)


def rail(c, p, direction, z, length=3.2, posts=True, color=METAL, r=.024, mid=2):
    d = np.asarray(direction, float); d[2] = 0; d /= np.linalg.norm(d); a = np.array([p[0], p[1], z]); o = [tube(c, [a - d * length / 2, a + d * length / 2], r, color)]
    for k in range(mid): zz = z * (.62 - .30 * k); q = np.array([p[0], p[1], zz]); o.append(tube(c, [q - d * length / 2, q + d * length / 2], r * .5, color))
    if posts:
        for t in np.arange(-length / 2 + .1, length / 2, 1.0): q = a + d * t; o.append(tube(c, [q, [q[0], q[1], 0]], r * .75, color))
    return o


def table(c, z, center, size=(1.3, .7), yaw=0.0, color=WOOD, t=.035, leg=True):
    rot = Rz(yaw); p = np.array([center[0], center[1], z - t / 2]); o = [box(c, p, (size[0], size[1], t), rot, color, .010)]
    if leg:
        for x in (-.46, .46):
            for y in (-.42, .42): q = p + rot @ np.array([x * size[0], y * size[1], 0]); o.append(tube(c, [[q[0], q[1], z - t], [q[0], q[1], 0]], .018))
    return o


# ---- things in the hand or on the body ------------------------------------------------------------------------------
def hand_frame(c, s, i=0):
    """palm centre, finger direction, palm normal, across (toward the index finger)"""
    p = c.m(f"{i}:palm{s}"); f = c.n(f"{i}:handdir{s}"); n = c.n(f"{i}:palm{s}"); n = n - (n @ f) * f; n /= np.linalg.norm(n); a = c.n(f"{i}:handside{s}"); a = a - (a @ f) * f - (a @ n) * n; return p, f, n, a / np.linalg.norm(a)


def phone(c, p, up, face, size=(.074, .152, .009)):
    """back of the phone looks along `face`"""
    up = np.asarray(up, float); up /= np.linalg.norm(up); face = np.asarray(face, float); face = face - (face @ up) * up; face /= np.linalg.norm(face); x = np.cross(up, face); rot = np.stack([x, up, face], 1)
    o = [box(c, p, size, rot, (.045, .05, .065), .004, .3)]; q = np.asarray(p) + up * size[1] * .36 + x * size[0] * .26 + face * size[2] * .5
    o.append(box(c, q, (.026, .030, .004), rot, (.02, .02, .025), .002, .2))
    for dy in (-.007, .007): o.append(lathe(c, q + up * dy + face * .002, face, [(0, 0), (.0048, 0), (.0048, .0014), (0, .0016)], (.01, .01, .012), .1))
    return o


def cup(c, p, up=(0, 0, 1), r=.036, h=.105, color=CREAM, sleeve=(.42, .25, .13), lid=True):
    up = np.asarray(up, float); b = np.asarray(p, float) - up * h / 2
    o = [lathe(c, b, up, [(0, 0), (r * .78, 0), (r, h), (r * .96, h), (0, h * .97)], color, .5)]
    if sleeve: o.append(lathe(c, b, up, [(r * .845, h * .26), (r * .85, h * .26), (r * .965 + .0012, h * .72), (r * .955, h * .72)], sleeve, .8))
    if lid: o.append(lathe(c, b + up * h, up, [(r * 1.07, -.004), (r * 1.07, .004), (r * .95, .007), (r * .9, .014), (0, .014)], (.03, .03, .035), .4))
    return o


def mug(c, p, up=(0, 0, 1), color=CORAL, handle=(1, 0, 0)):
    up = np.asarray(up, float); r, h = .041, .092; b = np.asarray(p, float) - up * h / 2
    return [lathe(c, b, up, [(0, 0), (r * .9, 0), (r, .008), (r, h), (r * .9, h), (r * .88, h * .85), (0, h * .85)], color, .3, coat=.3)]


def head_frame(c, i=0):
    R_ = c.rot("head", i); b = c.S.figs[i].b; sc = c.fks[i][2][0]; P = c.joint("head", i); J = b.J[BI["head"]]
    return lambda q: P + R_ @ (np.asarray(q, float) - J) * sc, R_, b, sc


def sunglasses(c, i=0, pushed_up=False):
    f, Rh, b, sc = head_frame(c, i); e = (b.eyes["L"] + b.eyes["R"]) / 2; o = []; col = (.015, .014, .016); w = abs(b.eyes["L"][0])
    for m in (1, -1):
        th = np.linspace(0, 2 * np.pi, 28, endpoint=False); x = np.sign(np.cos(th)) * abs(np.cos(th)) ** .75 * .0255; z = np.sign(np.sin(th)) * abs(np.sin(th)) ** .8 * .0205 - .002
        ring = np.stack([m * (w + .001) + x, e[1] - .0275 + (np.abs(m * (w + .001) + x) ** 2) * 3.0, e[2] + z], 1)
        o.append(R.mesh("lens", np.array([f(p) for p in np.concatenate([ring, [ring.mean(0) - [0, .003, 0]]])]), [[k, (k + 1) % 28, 28] for k in range(28)], c.mat((.012, .010, .012), .08, 0, 1)))
        o.append(tube(c, [f(p) for p in ring], .0021 * sc, col, .3, 0, 10, closed=True))
        o.append(tube(c, [f([m * (w + .026), e[1] - .012, e[2] + .008]), f([m * .073, e[1] + .02, e[2] + .009]), f([m * .078, e[1] + .085, e[2] + .004]), f([m * .076, e[1] + .105, e[2] - .012])], .0021 * sc, col, .3, 0, 10))
    o.append(tube(c, [f([x, e[1] - .029, e[2] + .004 + .003 * (1 - abs(x) / .01)]) for x in (-.010, -.004, .004, .010)], .0021 * sc, col, .3, 0, 10)); return o


def hat(c, i=0, color=(.62, .45, .27), band=(.25, .10, .06), brim=.155):
    f, Rh, b, sc = head_frame(c, i); e = (b.eyes["L"] + b.eyes["R"]) / 2; base = f([0, e[1] + .080, e[2] + .056]); up = Rh @ np.array([0, .16, 1.0]); up /= np.linalg.norm(up); s = sc * 1.075 * 1.075
    prof = [(.086, .002), (brim, -.006), (brim + .004, -.002), (brim, .003), (.094, .010), (.092, .055), (.084, .085), (.055, .098), (.02, .094), (0, .092)]
    o = [lathe(c, base, up, [(r * s, h * s) for r, h in prof], color, .85)]; o.append(lathe(c, base, up, [(.0935 * s, .012 * s), (.0955 * s, .012 * s), (.0940 * s, .034 * s), (.092 * s, .034 * s)], band, .7)); return o


def pillow(c, ctr, size, color=(.86, .84, .80)):
    """soft square cushion lying in the x-z plane"""
    n = 26; u = np.linspace(-1, 1, n); X, Z = np.meshgrid(u, u, indexing="ij"); e = (1 - np.abs(X) ** 4) * (1 - np.abs(Z) ** 4); q = 1 - .05 * (np.abs(X * Z) ** 2) * -1; V = np.stack([X * size[0] / 2 * (1 - .06 * (1 - Z ** 2) * 0), -np.sqrt(np.maximum(e, 0)) * size[2], Z * size[1] / 2], -1).reshape(-1, 3) + ctr
    return R.mesh("pillow", V, [[i * n + j, (i + 1) * n + j, (i + 1) * n + j + 1, i * n + j + 1] for i in range(n - 1) for j in range(n - 1)], c.mat(color, .95), subsurf=1)


def folder(c, p, up, face, size=(.235, .315, .018), color=TEAL):
    up = np.asarray(up, float); up /= np.linalg.norm(up); face = np.asarray(face, float); face = face - (face @ up) * up; face /= np.linalg.norm(face); x = np.cross(up, face); rot = np.stack([x, up, face], 1)
    return [box(c, p, size, rot, color, .004), box(c, np.asarray(p) + up * .004 - face * .0, (size[0] * .97, size[1] * .985, size[2] * .55), rot, (.9, .88, .84), .001)]


def strap_bag(c, side="R", i=0, color=(.30, .15, .08)):
    """a tote: strap over the shoulder, bag at the hip"""
    m = 1 if side == "L" else -1; sh = c.m(f"{i}:shoulder{side}") * .72 + c.m(f"{i}:collar{side}") * .28; front = c.m(f"{i}:chestside{side}"); back = c.m(f"{i}:back{side}"); hip = c.m(f"{i}:hip{side}"); L = c.left(i) * m; F = c.fwd(i)
    top = hip + L * .075 + np.array([0, 0, .045]); o = []
    f_ = [top + F * .10, (front + F * .020) * .45 + (top + F * .10) * .55 + L * .02, front + F * .022 + L * .012, sh * .5 + front * .5 + F * .030 + np.array([0, 0, .035]), sh + np.array([0, 0, .016])]
    b_ = [sh + np.array([0, 0, .016]), sh * .5 + back * .5 - F * .035 + np.array([0, 0, .03]), back - F * .03 + L * .03, top - F * .10]
    from scipy.interpolate import splprep, splev
    pts = np.array(f_ + b_[1:]); tck, _ = splprep(pts.T, s=0.0005, k=3); q = np.array(splev(np.linspace(0, 1, 60), tck)).T
    # flat strap: offset ribbons
    T = np.gradient(q, axis=0); T /= np.linalg.norm(T, axis=1, keepdims=True); W = np.cross(T, np.where((np.arange(60) < 60)[:, None], q - (sh + hip) / 2 + L * -.05, 0)); W /= np.linalg.norm(W, axis=1, keepdims=True); hw = .011
    V = np.concatenate([q - W * hw, q + W * hw]); FF = [[k, k + 1, 61 + k, 60 + k] for k in range(59)]; o.append(R.mesh("strap", V, FF, c.mat(color, .6), thick=.004, offset=0))
    ctr = top + np.array([0, 0, -.13]); rot = np.stack([F, -L, [0, 0, 1.0]], 1); o.append(box(c, ctr, (.27, .075, .25), rot, color, .025, .6)); return o


def jacket_drape(c, side="R", i=0, color=(.10, .13, .20), k_=1.0):
    """a jacket hanging from the fingers behind the shoulder"""
    m = 1 if side == "L" else -1; h = c.m(f"{i}:fingers{side}"); F = c.fwd(i); L = c.left(i) * m; back = c.m(f"{i}:back{side}"); lo = c.m(f"{i}:lowback{side}")
    rows, cols = 26, 17; V = []; col_ = (back - F * .035)
    for r in range(rows):
        t = r / (rows - 1); w = (.045 + .225 * min(1, (t / .26)) ** .7 + .03 * t) * k_; zc = h[2] + .01 - .66 * t
        base = np.array([h[0], h[1], 0]) * max(0, 1 - t / .22) + np.array([col_[0], col_[1], 0]) * min(1, t / .22)
        if t > .3: base = base + (np.array([lo[0], lo[1], 0]) - F * .045 - np.array([col_[0], col_[1], 0])) * min(1, (t - .3) / .5) * .6
        for k in range(cols):
            u = k / (cols - 1) * 2 - 1; fold = .012 * math.sin(u * 7 + 1.3) * min(1, t * 3) + .006 * math.sin(u * 15 + 4 * t); V.append(base + L * (u * w + .02 + .10 * (1 - k_) / .28) - F * (.012 + fold - .05 * abs(u) ** 2 * t * .3) + np.array([0, 0, zc - .02 * abs(u) ** 2 - (.03 if abs(u) > .75 else 0) * t]))
    FF = [[r * cols + k, r * cols + k + 1, (r + 1) * cols + k + 1, (r + 1) * cols + k] for r in range(rows - 1) for k in range(cols - 1)]
    return [R.mesh("jacket", np.array(V), FF, c.mat(color, .85), subsurf=1, thick=.007, offset=0)]
