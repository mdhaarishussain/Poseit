"""Render the pose people.   python make.py --ids sit_crossed_legs,walk_across      python make.py --all --shard 0/2
--draft gives small fast pictures for checking; solved poses are cached in the work folder."""
import argparse, hashlib, json, os, sys, time, traceback
from pathlib import Path
import numpy as np
import assets as A
import templates, specs, solve

CODE = lambda *f: b"".join((A.HERE / x).read_bytes() for x in f)
TINT = dict(STANDING=(.80, .74, .67), SITTING=(.76, .75, .68), LEANING=(.78, .72, .68), WALKING=(.74, .76, .74), FLOOR=(.80, .73, .64), PORTRAIT=(.79, .72, .69), SELFIE=(.78, .74, .70), PROFESSIONAL=(.73, .75, .77), FUN=(.82, .74, .62), COUPLE=(.80, .71, .67), GROUP=(.75, .75, .71))


def solved(pid, T, D, force=False):
    sp = dict(specs.S[pid]); sig = repr({k: v for k, v in sp.items() if k != "props"})
    key = hashlib.md5(CODE("solve.py", "body.py", "people.py") + sig.encode() + json.dumps(T[pid]["figures"]).encode()).hexdigest()
    sc = solve.Scene(pid, T[pid], D[pid], sp); f = A.WORK / "solved" / f"{pid}.npz"; f.parent.mkdir(exist_ok=True)
    if f.exists() and not force:
        z = np.load(f)
        if str(z["key"]) == key: sc.X = z["X"]; sc.cost = float(z["cost"]); sc.init_only(); return sc
    best = None
    for seed in range(sp.get("tries", 1)):
        X, c = sc.solve(seed=seed)
        if best is None or c < best[1]: best = (X, c)
    sc.X, sc.cost = best; np.savez(f, X=sc.X, cost=sc.cost, key=key); return sc


def render_one(pid, T, D, out, res, samples, threads=None, draft=False):
    import bpy, render as R, person3d as P3, props as K
    t0 = time.time(); sc = solved(pid, T, D); sp = specs.S[pid]; tpl = T[pid]; Q, ch = sc.unpack(sc.X[None]); ch = ch[0]; R.reset()
    if threads: s = bpy.context.scene; s.render.threads_mode = "FIXED"; s.render.threads = threads
    cam = R.camera(sc.cam, ch, res); cp = np.array(cam.location); posed = P3.fit_fingers([P3.Posed(f, Q[0, i]) for i, f in enumerate(sc.figs)])
    objs = []; over = sp.get("overhead", False); yb = max(p.skin[:, 1].max() for p in posed) + .012; fl = sp.get("floor", 0.0); plane = (np.array([0, yb - .010, 0]), np.array([0, -1.0, 0])) if over else (np.array([0, 0, fl]), np.array([0, 0, 1.0]))
    for i, (f, p) in enumerate(zip(sc.figs, posed)):
        hy = f.d.get("headYaw", f.yaw); hp = f.d.get("headPitch", 0); look = f.spec.get("look")
        if look == 'cam': look = cp
        elif look is None: look = cp if abs(hy) <= 38 and hp > -12 and hp < 15 else None
        px = 0.17 * p.sc / sc.H * res / min(sc.aspect, 1); grav = np.array([0, 1.0, .1]) if over else np.array([0, 0, -1.0])
        hc = p.head((f.b.eyes["L"] + f.b.eyes["R"])[None] / 2)[0]; spread = (lambda q, hc=hc: (lambda d: d / np.maximum(np.linalg.norm(d, axis=1, keepdims=True), 1e-6) * np.array([.62, 0, .62]))((q - hc) * np.array([1, 0, 1.0]) + np.array([0, 0, .05])))
        objs += R.add_person(p, look=look, hair_px=px, gravity=grav, wind=spread if over else f.spec.get("wind", sp.get("wind")), hair=f.spec.get("hair"), plane=plane, style="fan" if over else None)
    ctx = K.Ctx(sc, sc.X, posed); ctx.floor_y = yb; pr = sp["props"](ctx) if "props" in sp else {}
    ctr = (float(np.mean([p.pose[1][0][0] for p in posed])), float(np.mean([p.pose[1][0][1] for p in posed])), ch)
    zf = -sp["lift"] - min(p.shoes[k][1][:, 2].min() for p in posed for k in range(len(p.shoes))) * -1 if "lift" in sp else sp.get("floor", 0.0)
    bd = R.studio(sc.cam, ch, ctr, TINT[tpl["category"]], zf, overhead=yb + .012 if over else None)
    front = [o for o in pr.get("front", []) if o is not None]; back = pr.get("back", [])
    tmp = str(A.WORK / "tmp" / pid); Path(tmp).parent.mkdir(exist_ok=True)
    full, cut, tt = R.render_layers(objs, bd, tmp, samples, 12 if draft else 24, front, back)
    out = Path(out); (out / "cut").mkdir(parents=True, exist_ok=True)
    full.save(out / f"{pid}.webp", quality=90, method=6); cut.save(out / "cut" / f"{pid}.webp", quality=88, method=6, exact=False)
    e = [x[1] for x in sc.errors()]; print(f"{pid:28s} err {100*np.mean(e):.2f}% max {100*np.max(e):.1f}% cost {sc.cost:.0f}  render {tt[0]:.0f}+{tt[1]:.0f}s total {time.time()-t0:.0f}s  {os.path.getsize(out / (pid + '.webp'))//1024} KB", flush=True)


if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("--ids", default=""); ap.add_argument("--all", action="store_true"); ap.add_argument("--category", default=""); ap.add_argument("--out", default=str(A.WORK / "out")); ap.add_argument("--res", type=int, default=720)
    ap.add_argument("--samples", type=int, default=32); ap.add_argument("--draft", action="store_true"); ap.add_argument("--solve", action="store_true", help="only solve"); ap.add_argument("--shard", default="0/1"); ap.add_argument("--threads", type=int, default=0)
    a = ap.parse_args(); T, D = templates.load(), templates.dsl()
    ids = [i for i in a.ids.split(",") if i] or [i for i in T if a.all or T[i]["category"] == a.category.upper()]; k, n = map(int, a.shard.split("/")); ids = ids[k::n]
    if a.draft: a.res, a.samples = 360, 14
    for pid in ids:
        try:
            if a.solve:
                t = time.time(); s = solved(pid, T, D, force=False); e = [x[1] for x in s.errors()]; print(f"{pid:28s} err {100*np.mean(e):.2f}% max {100*np.max(e):.1f}% cost {s.cost:.0f} {time.time()-t:.0f}s", flush=True)
            else: render_one(pid, T, D, a.out, a.res, a.samples, a.threads or None, a.draft)
        except Exception: print("FAILED", pid); traceback.print_exc()
