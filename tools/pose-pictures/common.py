"""Paths and data shared by build.py, generate.py and import.py. Standard library only."""
import json
import subprocess
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
SAMPLES = REPO / "app/src/main/assets/pose_samples"      # what the app shows: <id>.webp and cut/<id>.webp
SOURCES = SAMPLES / "sources.json"                       # which of them are generated; all others are rendered
TEMPLATES = REPO / "promo/public/poses.json"             # the pose library, exported by pose-core
LIBRARY = REPO / "pose-core/src/main/kotlin/com/poseit/app/pose/library"
PROMPTS = HERE / "poses.json"                            # the finished prompts, written by build.py
OUT = HERE / "out"                                       # generated pictures, <id>.png; not in git
REVIEW = HERE / "review"                                 # contact sheets and report; not in git


def templates():
    """id -> the pose's joints: x and y from 0 to 1 across and down the frame, left and right are the person's own."""
    return {p["id"]: p for p in json.loads(TEMPLATES.read_text(encoding="utf8"))["poses"]}


def prompts():
    return json.loads(PROMPTS.read_text(encoding="utf8"))


def sources():
    return json.loads(SOURCES.read_text(encoding="utf8")) if SOURCES.exists() else dict(pictures={})


def rendered(pose_id, cut=False):
    """The rendered picture of a pose (or its cut-out) as bytes. It stays the reference even after a generated picture
    has taken its place in the app; then it comes from the last commit in which it was still there."""
    file = SAMPLES / ("cut" if cut else "") / f"{pose_id}.webp"; mine = sources()["pictures"].get(pose_id)
    if not mine or (cut and mine["cutOut"] == "rendered"): return file.read_bytes()
    git = lambda *a: subprocess.run(["git", "-C", str(REPO), *a], capture_output=True)
    name = lambda f: f.relative_to(REPO).as_posix()
    for commit in git("log", "--format=%H", "--", name(file)).stdout.decode().split():
        then = git("show", f"{commit}:{name(SOURCES)}")
        if then.returncode == 0 and pose_id in json.loads(then.stdout)["pictures"]: continue
        old = git("show", f"{commit}:{name(file)}")
        if old.returncode == 0: return old.stdout
    raise SystemExit(f"The rendered picture of {pose_id} is not in this repository's history. Get a full clone (git fetch --unshallow).")
