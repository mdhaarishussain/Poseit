# Pose sample pictures

Renders an invented person (or several) in each of the app's pose templates, with Blender as a Python module.

    pip install bpy numpy scipy pillow          # needs the Python version your bpy wheel was built for
    export MAKEHUMAN_DATA=/path/to/makehuman/makehuman/data

    python make.py --ids sit_crossed_legs --out out            # one pose
    python make.py --all --out out                             # all, one after the other
    python make.py --all --out out --shard 0/3 --threads 1     # one of three parallel workers
    python make.py --ids walk_across --draft --out draft       # small and quick, for checking
    python sheet.py sheet.jpg --dir out --cols 11 --cell 180   # contact sheet, --stick draws the template on top
    python check.py --dir out --out check.json
    python report.py --check check.json --verdicts verdicts.json --out report.json

The poses come from the repository: the joints from `promo/public/poses.json` (export it again after changing the pose
library, see `promo/NOTE.md`) and the angles from pose-core's `library` folder. `POSES_JSON` and `POSE_LIBRARY` point
elsewhere if needed. Solved poses, dressed bodies and temporary files are kept in `work/` (`POSE_RENDER_WORK`), outside
git. A picture takes about 25 seconds on four cores once its pose is solved, all of them about 35 minutes.

`out/<id>.webp` is the full picture, 720 x 960 or 960 x 720 (the pose's own frame), `out/cut/<id>.webp` the people (and
the props they touch) on transparency.

## How the pictures get into the app

The app reads them from `app/src/main/assets/pose_samples/<id>.webp` and `pose_samples/cut/<id>.webp`
(`PoseSamples.kt`): one of each for all 99 built-in poses, about 6 MB together. Copy the finished files there:

    cp out/*.webp ../../app/src/main/assets/pose_samples/
    cp out/cut/*.webp ../../app/src/main/assets/pose_samples/cut/

A joint at (x, y) in the template must be at (x, y) in both files, so never crop them. `tools/pose-pictures` can later
swap single pictures for more lifelike ones; the rendered one is then the reference and still the source of the pose.

## Files

| File | What it does |
|---|---|
| `assets.py` | reads the MakeHuman base mesh, morph targets, rig and weights |
| `people.py` | the cast: morph mix, colours, hair and clothes of each person |
| `body.py` | mesh, small skeleton, neutral rest pose, smooth skinning |
| `dress.py` | clothes and shoes made from the base mesh, seams, buttons, collars |
| `hair.py` | strand hair grown for the final pose |
| `solve.py` | 2D template to 3D pose: joint limits, floor, contacts, collisions |
| `specs.py` | per pose: who, what the hands touch, which foot stands where, props |
| `person3d.py`, `props.py`, `render.py`, `make.py` | posed meshes (fingers open until they lie on what they touch, pocketed hands go under the cloth), props, light and camera, command line |
| `sheet.py`, `check.py`, `report.py` | contact sheet, MediaPipe check, report |
| `example.py` | the outlined picture of the "from a photo" screen, from a finished pose |

On a machine without a display MediaPipe may ask for `libEGL`/`libGLESv2`; install them (`libegl1 libgles2`), the check itself runs on the CPU.

To fix a pose, edit its line in `specs.py` (contacts, `depth`, `feet`, `limit`) and run it with `--draft`.

## Licence of the inputs

The people are built from MakeHuman's base mesh, morph targets, rig and skin weights, which their authors released
under CC0 1.0 (see `LICENSE.ASSETS.md` in the MakeHuman repository). No MakeHuman program code is used or copied; the
loader here is our own. Clothes, hair, props, faces' colours and light are made by these scripts. The people are
invented adults and do not depict anyone real.
