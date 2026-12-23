# Lifelike pose pictures

Every pose in the app has a rendered picture of a person (`app/src/main/assets/pose_samples`). This folder makes
photo-like ones for all 99 poses with OpenAI's Codex CLI, on your own computer and your own ChatGPT plan, checks them
against the pose and swaps the good ones in. Nothing in the app changes until you say `--apply`.

The people in these pictures do not exist. The app's credits must say so plainly, and putting such pictures into a
release is the owner's decision.

## Once: what to install

1. Node.js, then Codex: `npm install -g @openai/codex` (use the newest version).
2. `codex login`, and choose **Sign in with ChatGPT**. Plus, Pro, Business, Enterprise and Edu plans include pictures in
   Codex, the free plan doesn't. With an API key every picture would be billed, so the script refuses to run with one.
3. Python 3.10 or newer (Windows: `winget install Python.Python.3.12`), then `pip install mediapipe pillow` for the check.

Run everything from a normal clone of this repository, in this folder.

## The one command

Try three poses first (one standing, one sitting, one couple):

    powershell -ExecutionPolicy Bypass -File generate.ps1 --sample        Windows
    ./generate.sh --sample                                               macOS, Linux

Look at them in `out/`. If you like them, run the same command without `--sample` and leave the computer on. It makes
one picture after the other, tries each up to three times, and can be stopped with Ctrl+C or a shutdown at any time:
started again, it goes on with the poses that have no picture yet.

**How long:** a picture usually takes one to a few minutes, so all 99 are a job for a night, not for a coffee break.

**What it costs:** no extra money by itself; it uses up your plan's Codex allowance. A picture takes about 3 to 5 times
as much of it as an ordinary request, and there seems to be a separate limit for pictures: one Plus user reported the
stop after 97 pictures. When the limit is reached, the script says so and ends; run it again after the reset. If you have
bought extra credits, Codex may use them by itself after that, so keep an eye on the usage page if you have any.

## Look at them

    python import.py

This changes nothing in the app. It measures every picture with the pose model the app uses, compares it with the pose
(how many people, every arm and leg, the head, left and right, nothing cut off) and writes `review/sheet-1.jpg` and
more: the rendered picture on the left, the new one on the right, and a verdict.

| Verdict | Meaning | What to do |
|---|---|---|
| pass | fits the pose | still look: the check can't see a sixth finger, a strange face or lettering on a shirt |
| look | something may be off, the reason is below the picture | decide yourself; good ones go in with `--accept` |
| redo | wrong pose, wrong number of people, mirrored or cut off | make a new one |

New ones for everything marked redo: the same generate command with `--redo failed` at the end. For poses you don't like:
`--redo fun_twirl sit_hug_knees` (the old pictures go to `out/old`). Pictures that only came out mirrored can be turned
round for free: `python import.py --unmirror`.

## Put them in

    python import.py --apply                                  all that pass
    python import.py --apply --accept couple_dip group_jump   these two as well

Each picture is cropped so that the body sits exactly where the pose expects it, scaled to 720 x 960 (or 960 x 720) and
saved as WebP under 90 KB; with all 99 the app grows by up to about 6 MB. The transparent cut-out is made new where the
person can be cut out cleanly and nobody sits or leans on anything; otherwise the rendered one stays, which still fits.
A pass you don't want: delete it from `out/` before you apply.

`pose_samples/sources.json` then lists every generated picture for the credits:
`{"note": ..., "pictures": {"fun_twirl": {"date", "generator", "promptVersion", "cutOut": "generated" or "rendered"}}}`.
A pose that isn't in it still has its rendered picture.

Build the app, look at the library, the pose page and the camera, then commit.

## Take them out again

    python import.py --undo fun_twirl      one or several
    python import.py --undo all            every one

This brings the rendered pictures back, before or after a commit (it reads them from git, so it needs the full history).

## Change what is made

| File | What it holds |
|---|---|
| `cast.py` | the 40 invented adults, aged 22 to 58, half of them South Asian; `python build.py --cast` counts who is in the library |
| `texts.py` | for each pose: who, clothes, body, each arm, each leg, head, objects, place |
| `build.py` | the common wording, style and rules; checks the words against the pose's geometry and writes `poses.json` |
| `poses.json` | the 99 finished prompts with id, name, people, format, size and reference picture |
| `generate.py` | calls Codex; the whole command is in one function, `codex_command` |
| `import.py` | the check, the cropping, the cut-outs and `sources.json` |

After a change run `python build.py`, and raise `PROMPT_VERSION` in it. Of the ten couples one is two women and one is two
men; to change that, or anybody else, edit the `person("w14", ...)` lines in `texts.py`.

## What was checked, and what wasn't

- **Codex:** codex-cli 0.179.0, on 2026-12-23. The options are those of `codex exec --help`, and a run against a stand-in
  server showed that the prompt, the reference picture and the built-in image instructions arrive. How pictures are
  asked for (`$imagegen`), the plans and the allowance are from OpenAI's pages on
  [image generation](https://learn.chatgpt.com/docs/image-generation), [running without
  a window](https://learn.chatgpt.com/docs/non-interactive-mode.md) and [pricing](https://learn.chatgpt.com/docs/pricing).
- **Not checked:** a real picture; that needs a signed-in account. So `--sample` is the real test. The least certain part
  is where Codex leaves the picture: `.codex/generated_images/` in your home folder according to its own instructions, and the
  script takes whatever new picture appears there. `generate.ps1` hasn't been run on a Windows computer yet either.
- If Codex says that image generation isn't available: some versions had that fault, on Windows too
  ([openai/codex#19133](https://github.com/openai/codex/issues/19133)). Update Codex and sign in again with ChatGPT. What it
  said is in `out/log/`. The report about the limit is [openai/codex#49214](https://github.com/openai/codex/issues/49214).
- **The check** was tried with the rendered pictures in the part of generated ones: 99 rescaled, shifted and recoloured (88
  pass, 11 to look at, mostly couples and groups who hide each other; none redo), 82 with a wrong pose (81 redo, 1 look),
  99 with the head cut off (94 redo, 5 look) and 99 mirrored (75 redo, 16 look, and 8 pass because they are nearly the same both
  ways, such as the star jump). Real generated pictures will differ more, so expect more to look at.
- MediaPipe tries to reach `play.googleapis.com` when it runs. The check works without it.
