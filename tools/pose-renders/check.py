"""Runs MediaPipe's pose landmarker on finished pictures and compares it with the app's templates.
Needs `pip install mediapipe` (a different Python than Blender's is fine). The model is the app's own, fetched by the
Gradle build into app/src/main/assets/models; POSE_MODEL=/path/pose_landmarker_full.task overrides it.
python check.py --dir DIR --out FILE.json [--ids a,b]"""
import argparse, itertools, json, math, os
from pathlib import Path
import numpy as np
from PIL import Image
import mediapipe as mp
from mediapipe.tasks.python import BaseOptions, vision
import templates

MODEL = os.environ.get("POSE_MODEL", str(templates.REPO / "app/src/main/assets/models/pose_landmarker_full.task"))
LM = dict(NOSE=0, LEFT_EYE=2, RIGHT_EYE=5, LEFT_EAR=7, RIGHT_EAR=8, LEFT_SHOULDER=11, RIGHT_SHOULDER=12, LEFT_ELBOW=13, RIGHT_ELBOW=14, LEFT_WRIST=15, RIGHT_WRIST=16, LEFT_HIP=23, RIGHT_HIP=24, LEFT_KNEE=25, RIGHT_KNEE=26, LEFT_ANKLE=27, RIGHT_ANKLE=28, LEFT_FOOT=31, RIGHT_FOOT=32)
LIMBS = [(s + a, s + b) for s in ("LEFT_", "RIGHT_") for a, b in (("SHOULDER", "ELBOW"), ("ELBOW", "WRIST"), ("HIP", "KNEE"), ("KNEE", "ANKLE"))]
NAMES = [n for n in LM if n not in ("LEFT_EYE", "RIGHT_EYE", "LEFT_EAR", "RIGHT_EAR", "LEFT_FOOT", "RIGHT_FOOT")]


def compare(lms, fig, aspect):
    P = {n: (lms[i].x * aspect, lms[i].y) for n, i in LM.items()}; T = {k: (v[0] * aspect, v[1]) for k, v in fig["points"].items()}
    ins = lambda n: 0 <= T[n][0] / aspect <= 1 and 0 <= T[n][1] <= 1
    e = {n: math.dist(P[n], T[n]) for n in NAMES if ins(n)}; ang = {}
    for a, b in LIMBS:
        if ins(a) and ins(b) and math.dist(T[a], T[b]) > .25 * fig["unit"]:
            d = lambda Q: math.degrees(math.atan2(Q[b][0] - Q[a][0], Q[b][1] - Q[a][1])); x = abs(d(P) - d(T)) % 360; ang[f"{a}-{b}"] = round(min(x, 360 - x), 1)
    return e, ang


def main():
    a = argparse.ArgumentParser(); a.add_argument("--dir"); a.add_argument("--out"); a.add_argument("--ids", default=""); a = a.parse_args(); T = templates.load(); out = {}
    ids = [i for i in a.ids.split(",") if i] or list(T); det = {}
    for pid in ids:
        f = Path(a.dir) / f"{pid}.webp"
        if not f.exists(): continue
        n = len(T[pid]["figures"])
        if n not in det: det[n] = vision.PoseLandmarker.create_from_options(vision.PoseLandmarkerOptions(base_options=BaseOptions(model_asset_path=MODEL), running_mode=vision.RunningMode.IMAGE, num_poses=n + 1, min_pose_detection_confidence=.4))
        r = det[n].detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.array(Image.open(f).convert("RGB")))).pose_landmarks; best = None
        for perm in itertools.permutations(range(len(r)), min(n, len(r))):
            c = [compare(r[k], T[pid]["figures"][j], T[pid]["aspect"]) for j, k in enumerate(perm)]; s = sum(np.mean(list(x[0].values())) for x in c) if c else 0
            if best is None or s < best[0]: best = (s, c)
        c = best[1] if best else []; E = [v for x in c for v in x[0].values()]; G = {f"{j}:{k}": v for j, x in enumerate(c) for k, v in x[1].items()}
        out[pid] = dict(people_expected=n, people_found=len(r), mp_joint_error_pct=round(100 * float(np.mean(E)), 2) if E else None, mp_limb_angle_error_deg=round(float(np.mean(list(G.values()))), 1) if G else None, worst_limbs=dict(sorted(G.items(), key=lambda x: -x[1])[:3]))
        print(pid, out[pid]["people_found"], "/", n, out[pid]["mp_joint_error_pct"], out[pid]["mp_limb_angle_error_deg"], out[pid]["worst_limbs"], flush=True)
    json.dump(out, open(a.out, "w"), indent=1)


if __name__ == "__main__": main()
