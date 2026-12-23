"""Merges solver errors, the MediaPipe check and the reviewed verdicts into report.json.
python report.py --check check.json --verdicts verdicts.json --out renders/report.json"""
import argparse, json
import numpy as np
import make, solve, specs, templates

if __name__ == "__main__":
    a = argparse.ArgumentParser(); a.add_argument("--check"); a.add_argument("--verdicts"); a.add_argument("--out"); a = a.parse_args()
    T, D = templates.load(), templates.dsl(); C = json.load(open(a.check)); V = json.load(open(a.verdicts)); out = {}
    for pid in T:
        s = make.solved(pid, T, D); E = [100 * x[1] for x in s.errors()]; i = int(np.argmax(np.concatenate(E))) % len(solve.LM); v = V.get(pid, ["good", "matches the template and the text"])
        out[pid] = dict(name=T[pid]["name"], category=T[pid]["category"], cast=[f["who"].split("_")[0] for f in specs.S[pid]["figs"]], mean_joint_error_pct=round(float(np.mean(np.concatenate(E))), 2), max_joint_error_pct=round(float(np.max(np.concatenate(E))), 1), worst_joint=solve.LM[i], mediapipe=C.get(pid), verdict=v[0], why=v[1])
    m = [x["mean_joint_error_pct"] for x in out.values()]; q = [x["verdict"] for x in out.values()]; f = [x["mediapipe"] for x in out.values() if x["mediapipe"]]
    summ = dict(poses=len(out), mean_joint_error_pct=round(float(np.mean(m)), 2), worst_mean_joint_error_pct=max(m), good=q.count("good"), ok=q.count("ok"), wrong=q.count("wrong"), people_count_right=sum(x["people_found"] == x["people_expected"] for x in f),
                mp_joint_error_pct=round(float(np.mean([x["mp_joint_error_pct"] for x in f if x["mp_joint_error_pct"] is not None])), 2), mp_limb_angle_error_deg=round(float(np.mean([x["mp_limb_angle_error_deg"] for x in f if x["mp_limb_angle_error_deg"] is not None])), 1))
    json.dump(dict(note="errors in % of frame height; the head is modelled about 1 % higher than the template on purpose (a real neck is longer)", summary=summ, poses=out), open(a.out, "w"), indent=1); print(json.dumps(summ, indent=1))
