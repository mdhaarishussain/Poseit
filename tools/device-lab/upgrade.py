"""What happens to everything someone made with version 1.2.0 when the new version is installed over it.

`upgrade` uses the released 1.2.0. Its body tracking never starts, so it can't make a pose from a photo; `upgrade-photo`
therefore begins with 1.2.0 built from its own source plus the one rule that repairs that (the workflow makes it).
"""
import os
import re
import subprocess
import time

from phone import PACKAGE, plain
from stored import Stored
from walk import (OUT, PERMISSION, SHUTTER, confirm_delete, create_from_photo, follows, fresh, hide_keyboard, in_front, launch, leave_to_tabs,
                  live_camera, note_count, pause, photo_count, poses_home, scroll, tap_scroll, tracking_state)

FAVORITES = {"stand_hand_on_hip": "Hand on hip", "fun_star_jump": "Star jump"}
DRAWN, COPY, TRACED = "Hello there", "My hip", "From my photo"
KEPT = ["voice", "auto_capture", "countdown", "accurate_model", "mirror_front", "grid", "level", "haptics", "shutter_sound", "onboarding_done",
        "hand_raise", "audience"]


# -------------------------------------------------------------------- version 1.2.0, through its own screens

def old_start(w):
    w.step("1.2.0: first launch", fresh, see="Next", wait=30)
    w.step("1.2.0: introduction", "Next", pause(1), "Next", pause(1), "Next", see="Get started")
    w.step("1.2.0: asks for the camera", "Get started", see=PERMISSION)
    w.step("1.2.0: home", PERMISSION, see="Search poses", wait=15)


def old_search(name):
    def do(p):
        old_home(p)
        p.tap_if("Clear search", .5) or p.tap("Search poses")
        if "mInputShown=true" not in p.shell("dumpsys input_method"):
            p.tap("Search poses")
        p.d(className="android.widget.EditText").set_text(name.lower())  # typed letters can swap places on a busy emulator
        hide_keyboard(p)
        p.see(name)
    return do


def old_home(p):
    """Back to the library, at its top."""
    for _ in range(6):
        if p.find("=Create a pose", 1) and p.find("=Settings|Search poses", .5):
            break
        p.back()
    for _ in range(3):
        p.swipe(.5, .35, .5, .85, 300)
    p.see("Settings", 4)


def old_favorites(w):
    first, second = FAVORITES.values()
    w.step(f"1.2.0: heart on the card of {first}", old_search(first), f"=Add {first} to favourites", see=f"=Remove {first} from favourites")
    w.step(f"1.2.0: heart on the page of {second}", old_search(second), f"={second}", lambda p: p.see("Try this pose") and None,
           f"=Add {second} to favourites", see=f"=Remove {second} from favourites")
    w.step("1.2.0: both are under Favourites", old_home, lambda p: p.tap_if("Clear search", 1) and None, "=Favourites", see=f"={second}")


def old_drawing(w):
    w.step("1.2.0: draw a pose", old_home, "=Create a pose", "Draw a pose", see="Drag a dot", limit=60)
    w.step("1.2.0: raise an arm", drag_in_editor((.518, .528), (.62, .10)), pause(.5))
    w.step("1.2.0: move a foot", drag_in_editor((.308, .917), (.22, .87)), pause(.5))
    w.step("1.2.0: name it", "=Save", lambda p: p.see("Save pose") and None, name_it(DRAWN))
    w.step("1.2.0: saved", bottom("Save pose"), see="Pose saved", wait=10)
    w.step("1.2.0: change a built-in pose", old_search("Hand on hip"), "=Hand on hip", "Customise", see="Drag a dot", limit=60)
    w.step("1.2.0: with a second person", "Add person", pause(1), see="Person 2")
    w.step("1.2.0: name that", "=Save", lambda p: p.see("Save pose") and None, name_it(COPY))
    w.step("1.2.0: saved too", bottom("Save pose"), see="Pose saved", wait=10)
    w.step("1.2.0: both under My poses", old_home, lambda p: p.tap_if("Clear search", 1) and None, "=My poses", pause(1), scroll(f"={COPY}"), scroll(f"={DRAWN}"))


def drag_in_editor(start, end):
    """Drags from one place to another in 1.2.0's editor. In frame heights from the corner of the 3:4 photo frame,
    which stands 24 dp inside the canvas."""
    def do(p):
        x0, y0, x1, y1 = p.see("Pose editing canvas").box
        margin = 24 * 2
        height = min(y1 - y0 - 2 * margin, (x1 - x0 - 2 * margin) * 4 / 3)
        left, top = (x0 + x1 - height * .75) / 2, (y0 + y1 - height) / 2
        spots = [round(v) for x, y in (start, end) for v in (left + x * height, top + y * height)]
        p.shell("input swipe {} {} {} {} 900".format(*spots))
        p.look()
    return do


def name_it(name):
    def do(p):
        p.d(className="android.widget.EditText").set_text(name)  # typing over the suggested name leaves bits of it
        time.sleep(.5)
        hide_keyboard(p)
        p.see(f"={name}", 3)
    return do


def bottom(words):
    """The lowest thing with these words: the button, not the title above it."""
    def do(p):
        p.see(words, 4)
        n = max((n for n in p.nodes if plain(n.text) == plain(words)), key=lambda n: n.centre[1])
        p.d.click(*n.centre)
    return do


def old_settings(w):
    w.step("1.2.0: settings", old_home, "=Settings", see="Match strictness")
    w.step("1.2.0: stricter, longer countdown, no voice", strictest, "=5 seconds", pause(.5), "Voice guidance", pause(.7))
    w.step("1.2.0: stick figure as the guide", tap_scroll("Stick figure guide"), pause(.7))
    w.step("1.2.0: golden grid", tap_scroll("Grid: Golden ratio"), pause(.7))


def strictest(p):
    p.look()
    x0, y0, x1, y1 = next(n for n in p.nodes if n.cls.endswith("SeekBar")).box
    y = (y0 + y1) // 2
    p.shell(f"input swipe {int(x0 + (x1 - x0) * .57)} {y} {x1 - 4} {y} 800")  # from 80 %, where the handle stands
    p.see("Needs an almost exact match", 4)


def old_camera(w, pose, shots):
    w.step(f"1.2.0: {pose} in the camera", old_search(pose), f"={pose}", "Try this pose", see=SHUTTER, wait=20, limit=60)
    w.step("1.2.0: the camera shows a picture", pause(3), live_camera)
    w.step("1.2.0: body tracking", tracking_state, optional=True)
    for i in range(shots):
        w.step(f"1.2.0: photo {i + 1}", note_count, SHUTTER, pause(5), photo_count(+1), limit=60)


def old_backup(w):
    w.step("1.2.0: export the poses", old_home, "=Settings", tap_scroll("Export poses"), in_front("documentsui"), limit=60)
    w.step("1.2.0: exported", "=Save", see="Exported")


# -------------------------------------------------------------------- the new version over it

def install_over(w):
    p = w.p
    p.before = None

    def take_stock(p):
        p.home()
        p.before = Stored(p, f"{OUT}/stored/1-before")
        p.old_photos = p.photos()
        p.old_dates = dates(p)
        return (f"{len(p.before.poses)} own poses, favourites {', '.join(sorted(p.before.favorites))}, {len(p.old_photos)} photos, "
                f"{p.before.settings}")

    def install(p):
        r = subprocess.run(["adb", "install", "-r", os.environ["NEW_APK"]], capture_output=True, text=True, timeout=170)
        said = " ".join((r.stdout + r.stderr).split())
        if "Success" not in said:
            raise AssertionError(said[-300:])
        now = dates(p)
        if now[2] != p.old_dates[2]:
            raise AssertionError(f"first installed {p.old_dates[2]}, now {now[2]}: it was removed and installed anew")
        p.shell("log -p i -t DeviceLab 'the new version is installed'")
        return f"version {p.old_dates[0]} ({p.old_dates[1]}) became {now[0]} ({now[1]}), first installed {now[2]}, updated {now[3]}"

    def no_intro(p):
        p.launch()
        n = p.see("Search poses|=Search|Choose a pose|=Next", 25)
        if p.match("Choose a pose|=Next"):
            raise AssertionError(f"the introduction again: {n.words[0]}")

    def same_files(p):
        after = Stored(p, f"{OUT}/stored/2-after")
        old = p.before
        if after.poses != old.poses or not old.poses:
            raise AssertionError(f"poses {list(old.poses)} became {list(after.poses)}")
        if after.favorites != old.favorites or after.favorites != getattr(p, "wanted_favorites", after.favorites):
            raise AssertionError(f"favourites {old.favorites} became {after.favorites}")
        if old.settings.get("threshold") == .8 and hasattr(p, "wanted_favorites"):
            raise AssertionError("the strictness was never changed in 1.2.0")
        changed = {k: (old.settings.get(k), after.settings.get(k)) for k in KEPT if old.settings.get(k) != after.settings.get(k)}
        if changed:
            raise AssertionError(f"settings changed: {changed}")
        if p.photos() != p.old_photos:
            raise AssertionError("photos changed")
        return f"{len(after.poses)} own poses, {len(after.favorites)} favourites, {len(p.old_photos)} photos and the settings are as they were"

    w.step("What 1.2.0 has stored", take_stock)
    w.step("The new version installs over it and opens without the introduction", install, no_intro, limit=230)
    w.step("The stored files are as before", pause(2), same_files, limit=60)


def dates(p):
    s = p.shell(f"dumpsys package {PACKAGE}", 30)
    return [(re.search(k + r"=(\S+(?: [\d:]+)?)", s) or ["", "?"])[1] for k in ("versionName", r"versionCode", "firstInstallTime", "lastUpdateTime")]


def is_chosen(*words):
    """Every one of these switches or choices is on; "!" in front: is off."""
    def do(p):
        for w in words:
            off, w = w.startswith("!"), w.lstrip("!")
            n = p.scroll_to(w)
            x, y = n.centre
            holders = [h for h in p.nodes if h.clickable and h.box[0] <= x <= h.box[2] and h.box[1] <= y <= h.box[3]]
            on = min(holders, key=lambda h: (h.box[2] - h.box[0]) * (h.box[3] - h.box[1])).checked
            if on == off:
                raise AssertionError(f'"{w}" is {"on" if on else "off"}')
        return "right: " + ", ".join(w.replace("!", "not ") for w in words).replace("=", "")
    return do


def new_saved(w, mine):
    w.step("Favourites", leave_to_tabs, "=Saved", pause(1), see="=Favourites")
    for name in FAVORITES.values():
        w.step(f"{name} is among them", see=f"={name}")
    w.step("My poses", "=My poses", pause(1.5), see=f"={mine[0]}")
    for name in mine[1:]:
        w.step(f"{name} is there too", see=f"={name}")


def new_page(name):
    def do(p):
        leave_to_tabs(p)
        p.tap("=Saved")
        p.tap("=My poses")
        p.tap(f"={name}")
        p.see("Try this pose")
        time.sleep(1)
    return do


def new_camera(w, name, first=False):
    w.step(f"Page of {name}", new_page(name), limit=60)
    w.step(f"{name} in the camera", "Try this pose", (lambda p: p.tap_if("Got it", 6) and None) if first else pause(1), see=SHUTTER, wait=20)
    w.step("The camera shows a picture", pause(2), live_camera)
    w.step("It says what to change", follows, limit=120, optional=True)
    w.step(f"A photo with {name}", pause(1), note_count, SHUTTER, pause(5), photo_count(+1), limit=60)
    w.step("Kept", lambda p: p.tap_if("Keep", 4) and None, see=SHUTTER, wait=10)


def new_photos(w):
    def all_there(p):
        shown = [n for n in p.nodes if n.desc.startswith("Photo, ")]
        there = len(p.photos())
        if len(shown) != there:
            raise AssertionError(f"{len(shown)} photos shown, {there} on the phone")
        return f"{there} photos, {len(p.old_photos)} of them from 1.2.0"

    def oldest(p):
        n = max((n for n in p.nodes if n.desc.startswith("Photo, ")), key=lambda n: (n.box[1], n.box[0]))
        p.d.click(*n.centre)

    w.step("Photos", leave_to_tabs, "=Photos", pause(2), lambda p: p.see("Photo, ") and None, all_there)
    w.step("A photo from 1.2.0 opens", oldest, see="Share")
    w.step("and can be deleted without the system asking", note_count, "=Delete", confirm_delete, lambda p: p.see("Undo", 5) and None,
           lambda p: p.gone("Undo", 20), photo_count(-1), limit=60)


def new_settings(w):
    w.step("Settings", poses_home, "Settings", see="Taking photos")
    w.step("Countdown as chosen in 1.2.0, strictness starts at normal", is_chosen("=5 seconds", "=Normal", "Take the photo for me"))
    w.step("No voice as chosen in 1.2.0, the guide starts as an outline", is_chosen("!Spoken help", "=Outline"))
    w.step("Golden grid as chosen in 1.2.0", is_chosen("=Golden ratio|=Golden"))


def new_edit(w):
    w.step(f"{DRAWN} opens in the editor", new_page(DRAWN), "=More", "=Edit", see="Drag the dots", limit=60)
    w.step("The raised hand goes a little higher, and it saves", lambda p: p.swipe(.73, .363, .78, .33, 700), "=Save", lambda p: p.see("Save changes") and None, "Save changes", pause(2),
           see="Try this pose", limit=60)


def new_bring_back(w):
    """1.2.0's exported file, after one of its poses was deleted."""
    w.step(f"Delete {COPY}", new_page(COPY), "=More", "=Delete", lambda p: p.see("Delete this pose?") and None, bottom("Delete"), see="Pose deleted", limit=60)
    w.step("Bring back 1.2.0's exported file", poses_home, "Settings", tap_scroll("Bring back a backup"), in_front("documentsui"), limit=60)
    w.step("The deleted pose is back", pick_backup, see="Imported 1 pose", wait=15)
    w.step("under My poses", leave_to_tabs, "=Saved", "=My poses", pause(1), see=f"={COPY}")


def pick_backup(p):
    if not p.find("poseit-poses", 4):  # "Recent" may not know the file yet
        p.tap("Show roots")
        p.tap("=Downloads")
    p.tap("poseit-poses", 6)


def new_restart(w, mine):
    w.step("Closed and opened again", lambda p: p.shell(f"am force-stop {PACKAGE}") and None, launch, see="Search poses|=Search", wait=20)
    w.step("Still all there", leave_to_tabs, "=Saved", "=My poses", pause(1), see=f"={mine[0]}")


# -------------------------------------------------------------------- the two scenarios

def upgrade(w):
    p = w.p
    p.wanted_favorites = set(FAVORITES)
    old_start(w)
    old_favorites(w)
    old_drawing(w)
    old_settings(w)
    old_camera(w, DRAWN, shots=2)
    w.step("1.2.0: it can't make a pose from a photo", old_home, "=Create a pose", create_from_photo(60, "Pose from a photo"), limit=100, optional=True)
    old_backup(w)
    install_over(w)
    new_saved(w, [DRAWN, COPY])
    new_camera(w, DRAWN, first=True)
    new_photos(w)
    new_settings(w)
    new_bring_back(w)
    new_edit(w)
    new_restart(w, [DRAWN, COPY])


def upgrade_photo(w):
    old_start(w)
    old_camera(w, "Hand on hip", shots=1)
    w.step("1.2.0: a pose from that photo", old_home, "=Create a pose", create_from_photo(200, "Pose from a photo"), limit=240)
    w.step("1.2.0: how it can guide", scroll("Guide styles"), pause(15))
    w.step("1.2.0: name it", tap_name, name_it(TRACED), limit=60)
    w.step("1.2.0: saved", bottom("Save pose"), see="Pose saved", wait=60, limit=90)
    install_over(w)
    w.step("My poses", leave_to_tabs, "=Saved", "=My poses", pause(1.5), see=f"={TRACED}")
    w.step("The person in the photo from 1.2.0", create_from_photo(200), limit=240)
    new_camera(w, TRACED, first=True)
    w.step("Its photo as the guide", "=More", lambda p: p.scroll_to("Guide on the picture") and None, "=Picture", pause(1), lambda p: p.back(), pause(2),
           see=SHUTTER, wait=10)
    new_photos(w)
    new_restart(w, [TRACED])


def tap_name(p):
    for _ in range(6):
        if any(n.cls.endswith("EditText") for n in p.look()):
            return
        p.swipe(.5, .7, .5, .45)
    raise AssertionError("no field for the name")
