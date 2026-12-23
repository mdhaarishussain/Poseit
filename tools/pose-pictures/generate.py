"""Makes the lifelike pose pictures with OpenAI's Codex CLI, one after the other, into out/<id>.png.
generate.sh and generate.ps1 only start this file. Standard library only; the app is never touched.

    python generate.py --sample        three poses first, to see whether you like them
    python generate.py                 every pose that has no picture yet; stop with Ctrl+C, start again any time
    python generate.py --ids a,b       only these poses
    python generate.py --redo a,b      put the pictures of these poses aside (out/old) and make new ones
    python generate.py --redo failed   the same for everything import.py marked "redo"
    python generate.py --dry-run       show the first command and its prompt, make nothing"""
import argparse
import datetime
import json
import os
import shutil
import signal
import struct
import subprocess
import sys
import tempfile
import time
from pathlib import Path

import common

SAMPLE = ["stand_hand_on_hip", "sit_crossed_legs", "couple_side_hug"]
TRIES = 3              # one try and two repeats
TIMEOUT = 15 * 60      # seconds for one picture; most take a few minutes
MADE = common.OUT / "made.json"
LOGS = common.OUT / "log"

ENV = {k: v for k, v in os.environ.items() if k not in ("OPENAI_API_KEY", "CODEX_API_KEY")}      # never bill a key by accident

TASK = """$imagegen
Use the built-in image generation tool exactly once to make the photograph described below. Pass the attached picture to the tool as the reference image; it is also the file {reference}
Use the description below as the prompt, word for word. Make one picture only. Run no other commands, write no files and do not move or copy the picture: the script that started you collects it. When it is made, answer only DONE. If image generation is not available or refuses, answer only with the reason.

{prompt}
"""


def codex_command(codex, folder, picture):
    """The one place that knows how to call Codex. Checked with codex-cli 0.179.0 on 2026-12-23.

    The prompt goes in through standard input ("-"). `--image=` needs the equals sign: `--image file -` would take the
    dash for a second picture. Codex saves what it makes under CODEX_HOME/generated_images/<thread id>/; the thread id
    is in the first line that --json prints. Read-only and ephemeral: Codex changes nothing on this computer."""
    return [codex, "exec", "--json", "--skip-git-repo-check", "--ephemeral", "--ignore-user-config", "--sandbox", "read-only", "--cd", str(folder), f"--image={picture}", "-"]


class Stop(Exception):
    """Something that would go wrong for every picture; the message says what to do."""


def picture_size(data):
    """Width and height of a PNG, JPEG or WebP file, or None when it is no picture."""
    if data[:8] == b"\x89PNG\r\n\x1a\n": return struct.unpack(">II", data[16:24])
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP": return (1, 1)
    if data[:2] == b"\xff\xd8": return (1, 1)
    return None


def generated():
    """Every picture file Codex has made on this computer so far."""
    home = Path(os.environ.get("CODEX_HOME") or Path.home() / ".codex") / "generated_images"
    return {f for f in home.rglob("*") if f.is_file() and f.suffix.lower() in (".png", ".webp", ".jpg", ".jpeg")} if home.is_dir() else set()


def end(proc):
    """Ends Codex and what it started."""
    if proc.poll() is not None: return
    if os.name == "nt": subprocess.run(["taskkill", "/F", "/T", "/PID", str(proc.pid)], capture_output=True)
    else: os.killpg(proc.pid, signal.SIGTERM)


def ask(codex, pose):
    """One call. Returns (picture file or None, what Codex said)."""
    with tempfile.TemporaryDirectory(prefix="poseit-") as tmp:
        (Path(tmp) / "pose.webp").write_bytes(common.rendered(pose["id"])); before = generated()
        text = TASK.format(reference=Path(tmp) / "pose.webp", prompt=pose["prompt"])
        proc = subprocess.Popen(codex_command(codex, tmp, "pose.webp"), cwd=tmp, env=ENV, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE, start_new_session=os.name != "nt")
        try: out, err = proc.communicate(text.encode("utf8"), timeout=TIMEOUT)
        except subprocess.TimeoutExpired: end(proc); out, err = proc.communicate(); err += b"\ntimed out"
        except BaseException: end(proc); raise
    out, err = out.decode("utf8", "replace"), err.decode("utf8", "replace"); thread, said = None, []
    for line in out.splitlines():
        try: e = json.loads(line)
        except ValueError: continue
        thread = e.get("thread_id") or thread; item = e.get("item") or {}
        if e.get("type") in ("error", "turn.failed"): said.append(str(e.get("message") or e.get("error")))
        if item.get("type") in ("agent_message", "error"): said.append(str(item.get("text") or item.get("message")))
    LOGS.mkdir(parents=True, exist_ok=True); (LOGS / f"{pose['id']}.txt").write_text(out + "\n--- stderr\n" + err, encoding="utf8")
    words = " ".join(said + [err]).lower()
    new = generated() - before; own = [f for f in new if thread and thread in f.parts] or new
    if own: return max(own, key=lambda f: f.stat().st_mtime), ""
    if "usage limit" in words or "usage_limit" in words or "rate limit" in words or "too many requests" in words:
        raise Stop("The image limit of your ChatGPT plan is used up for now. Nothing is lost: run the same command again\nlater (`codex` and then /status shows when the limit resets) and it goes on where it stopped.")
    if "not logged in" in words or "codex login" in words or "401 unauthorized" in words:
        raise Stop("Codex is not signed in. Run `codex login`, choose \"Sign in with ChatGPT\", then start again.")
    return None, (said[-1] if said else err.strip().splitlines()[-1] if err.strip() else "no answer")[:300]


def version(codex):
    r = subprocess.run([codex, "--version"], capture_output=True, text=True)
    return r.stdout.strip() or "codex-cli (version unknown)"


def signed_in(codex):
    """Stops early without a ChatGPT sign-in: only that uses the plan. An API key would be billed for every picture."""
    r = subprocess.run([codex, "login", "status"], capture_output=True, text=True, env=ENV); said = (r.stdout + r.stderr).lower()
    if "api key" in said: raise Stop("Codex is signed in with an API key, so every picture would be billed. Run `codex login` and\nchoose \"Sign in with ChatGPT\" to use your plan instead.")
    if r.returncode or "not logged in" in said: raise Stop("Codex is not signed in. Run `codex login`, choose \"Sign in with ChatGPT\", then start again.")


def aside(ids):
    old = common.OUT / "old"; old.mkdir(parents=True, exist_ok=True)
    for i in ids:
        f = common.OUT / f"{i}.png"
        if f.exists(): f.rename(old / f"{i}-{int(time.time())}.png")


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--sample", action="store_true"); a.add_argument("--ids", nargs="+", default=[], metavar="ID"); a.add_argument("--redo", nargs="+", default=[], metavar="ID"); a.add_argument("--dry-run", action="store_true"); a = a.parse_args()
    data = common.prompts(); poses = {p["id"]: p for p in data["poses"]}; ids = SAMPLE if a.sample else [i for w in a.redo or a.ids for i in w.split(",") if i] or list(poses)      # "a,b" and "a b": PowerShell turns one into the other
    if a.redo == ["failed"]:
        report = common.REVIEW / "report.json"
        if not report.exists(): sys.exit("There is no review yet. Run import.py first.")
        ids = [i for i, r in json.loads(report.read_text(encoding="utf8"))["pictures"].items() if r["verdict"] == "redo"]
        if not ids: return print("The last review has nothing to redo.")
    unknown = [i for i in ids if i not in poses]
    if unknown: sys.exit(f"No such pose: {', '.join(unknown)}. The ids are in poses.json.")
    todo = ids if a.redo else [i for i in ids if not (common.OUT / f"{i}.png").exists()]
    if a.dry_run:
        if not todo: return print("Nothing left to make.")
        print(" ".join(codex_command("codex", "<temporary folder>", "pose.webp")), "\n\n" + TASK.format(reference="<temporary folder>/pose.webp", prompt=poses[todo[0]]["prompt"])); return
    codex = shutil.which("codex")
    if not codex: sys.exit("Codex CLI is not installed. Run `npm install -g @openai/codex`, then `codex login`.")
    common.OUT.mkdir(exist_ok=True); made = json.loads(MADE.read_text(encoding="utf8")) if MADE.exists() else {}; cli = version(codex)
    print(f"{len(ids) - len(todo)} of {len(ids)} pictures are there, {len(todo)} to make with {cli}. Stop with Ctrl+C whenever you like.", flush=True)
    done, failed, row, times = 0, [], 0, []
    try:
        if todo: signed_in(codex)
        for n, i in enumerate(todo, 1):
            if a.redo: aside([i])
            start = time.time(); print(f"[{n}/{len(todo)}] {i} ...", end=" ", flush=True)
            for k in range(TRIES):
                file, why = ask(codex, poses[i]); raw = file.read_bytes() if file else b""
                if raw and picture_size(raw): break
                file = None; print(f"no picture ({why}){', trying again' if k < TRIES - 1 else ''} ...", end=" ", flush=True); time.sleep(5 * (k + 1) if k < TRIES - 1 else 0)
            if not file:
                failed.append(i); row += 1; print("left out", flush=True)
                if row == 2: raise Stop("Two poses in a row gave no picture, so the rest would hardly work either. What Codex said is in\nout/log/. Often `npm install -g @openai/codex@latest` or signing in again with ChatGPT helps.")
                continue
            row = 0; part = common.OUT / f"{i}.part"; part.write_bytes(raw); part.replace(common.OUT / f"{i}.png"); done += 1; times.append(time.time() - start)
            made[i] = dict(date=datetime.date.today().isoformat(), generator=f"OpenAI image generation in Codex CLI ({cli.split()[-1]})", promptVersion=data["promptVersion"]); MADE.write_text(json.dumps(made, indent=1) + "\n", encoding="utf8")
            left = (len(todo) - n) * sum(times) / len(times) / 60; print(f"done in {times[-1]:.0f} s" + (f", about {left:.0f} min left" if n < len(todo) else ""), flush=True)
    except KeyboardInterrupt: print("\nStopped. Run the same command again to go on.")
    except Stop as e: print(f"\n\n{e}"); sys.exit(2)
    finally: print(f"\n{done} new pictures in {common.OUT}." + (f" No picture: {', '.join(failed)}." if failed else ""))
    if done: print("Next: python import.py (looks at them and makes a contact sheet).")


if __name__ == "__main__": main()
