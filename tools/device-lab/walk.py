"""walk.py <scenario> <out folder>: walks through the app like a person and notes for every step whether it worked.

Scenarios: main, screens, denied, long, small, shipped (the app on this branch), released (version 1.2.0, for comparison), and
upgrade and upgrade-photo (upgrade.py: this branch installed over version 1.2.0).
Every step has a time limit and a picture; a failed step doesn't stop the walk. The result is summary.md.
"""
import os
import re
import signal
import sys
import time
import traceback

from PIL import Image

from phone import PACKAGE, Phone, plain

NAME, OUT = sys.argv[1], sys.argv[2]
PNG = NAME == "released"
PERMISSION = "While using the app|Only this time|=Allow"
REFUSE = "Don't allow|=Deny|Deny & don't ask again"
SLOW_CODE = os.environ.get("TRANSLATED") == "1"  # ARM code on an x86_64 phone: body tracking takes seconds per picture
SHUTTER = "=Take a photo|=Start the timer|=Stop the timer|=Taking the photo|=Take photo|=Start timer|=Stop timer"


class Walk:
    def __init__(self):
        self.rows, self.notes, self.awkward, self.n = [], [], {}, 0
        self.t0 = time.time()
        self.p = Phone(OUT)

    def step(self, title, *do, see=None, wait=8, limit=45, optional=False, photo=False):
        """Runs the actions (words to tap or functions), then expects `see`, then takes a picture.
        `photo`: the step can't work without a photo, which the emulator of older Androids may not deliver."""
        self.n += 1
        note, ok, began = "", True, time.time()
        signal.alarm(limit)
        try:
            for action in do:
                r = action(self.p) if callable(action) else self.p.tap(action)
                if isinstance(r, str):
                    note = r
            if see:
                self.p.see(see, wait)
        except TimeoutError:
            ok, note = False, f"no answer within {limit} s"
        except AssertionError as e:
            ok, note = False, str(e)
        except Exception as e:
            ok, note = False, f"{type(e).__name__}: {e}"[:200]
            traceback.print_exc()
        finally:
            signal.alarm(0)
        fault = not ok and photo and self.guard(self.lab_fault, 40)
        if fault:
            optional, note = True, fault
        state = "pass" if ok else ("skipped" if optional else "FAIL")
        file = self.shot(title)
        self.rows.append((self.n, title, state, note.replace("|", "/").replace("\n", " "), file, time.time() - began))
        print(f"{state:7s} {self.n:02d} {title}" + (f" ({note})" if note else ""), flush=True)
        if not self.alive():
            self.rows.append((self.n, "The app is still running", "FAIL", "it had stopped; started again", "", 0))
            print("FAIL    the app had stopped", flush=True)
            self.guard(lambda: self.p.launch(), 45)
            time.sleep(3)
        return ok

    def guard(self, f, limit=20, otherwise=None):
        signal.alarm(limit)
        try:
            return f()
        except Exception as e:
            print("       ", type(e).__name__, str(e)[:160], flush=True)
            return otherwise
        finally:
            signal.alarm(0)

    def lab_fault(self):
        """Why there is no photo when it isn't the app's doing: faults of the emulator and of its x86_64 MediaPipe."""
        if self.p.api >= 34 or self.p.photos():
            return ""
        log = self.p.shell("logcat -d -s Camera3-Stream CameraViewModel", 30)
        if "aligned_alloc" in log:  # new in Android 9; the ARM library of MediaPipe 0.10.26.1 doesn't need it
            return "the x86_64 body tracking doesn't run on this Android"
        return "the emulated camera of this Android drops the first photo after every start" if "Prev timestamp 0" in log else ""

    def alive(self):
        # A busy phone now and then answers nothing: ask again before calling the app dead.
        return self.guard(lambda: bool(self.p.pid()) or time.sleep(1) or bool(self.p.pid()), 45, True)

    def shot(self, title):
        name = f"{self.n:02d}-" + re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")

        def take():
            time.sleep(0.4)
            save(self.p.picture(), name)
            self.p.look()
            open(f"{OUT}/{name}.xml", "w").write(self.p.xml)
            for fault in self.p.awkward():
                self.awkward.setdefault(fault, name)
            return True

        return f"{name}.{'png' if PNG else 'jpg'}" if self.guard(take, 30) else ""

    def finish(self):
        good = sum(r[2] == "pass" for r in self.rows)
        bad = sum(r[2] == "FAIL" for r in self.rows)
        lines = [f"## {os.environ.get('LAB_LABEL', NAME)}: {good} of {len(self.rows)} steps passed, {bad} failed", "",
                 f"API {self.p.api}, {'x'.join(map(str, self.p.size()))}, {time.time() - self.t0:.0f} s", ""]
        lines += self.notes and [*self.notes, ""]
        lines += ["| | Step | Result | Note | Picture |", "|---|---|---|---|---|"]
        lines += [f"| {n} | {t} | {'**FAIL**' if s == 'FAIL' else s} | {note} | {f} |" for n, t, s, note, f, _ in self.rows]
        if self.awkward:
            lines += ["", "Controls that are hard to hit or have no words:", ""]
            lines += [f"- {k} (first in {v})" for k, v in self.awkward.items()]
        open(f"{OUT}/summary.md", "w").write("\n".join(lines) + "\n")
        sheet([r[4] for r in self.rows if r[4]])
        return bad


def save(img, name):
    img.save(f"{OUT}/{name}.png") if PNG else img.save(f"{OUT}/{name}.jpg", quality=88)


def sheet(files, cols=8, w=240):
    """All pictures of the walk on one page."""
    ims = [Image.open(f"{OUT}/{f}") for f in files]
    if not ims:
        return
    ims = [i.resize((w, round(i.height * w / i.width))) for i in ims]
    h = max(i.height for i in ims)
    page = Image.new("RGB", (cols * (w + 8), -(-len(ims) // cols) * (h + 8)), "white")
    for k, i in enumerate(ims):
        page.paste(i, (k % cols * (w + 8), k // cols * (h + 8)))
    page.save(f"{OUT}/sheet.jpg", quality=85)


# -------------------------------------------------------------------- things several scenarios do

def launch(p):
    p.launch()


def fresh(p):
    p.shell(f"pm clear {PACKAGE}")
    p.launch()


def type_(words):
    return lambda p: p.type(words)


def scroll(words, **k):
    return lambda p: p.scroll_to(words, **k) and None


def tap_scroll(words, **k):
    def do(p):
        n = p.scroll_to(words, **k)
        p.d.click(*n.centre)
    return do


def pause(s):
    return lambda p: time.sleep(s)


def hide_keyboard(p):
    if "mInputShown=true" in p.shell("dumpsys input_method"):
        p.back()


def allow_camera(p):
    """The app's own reason first, if it shows one, then Android's question."""
    if not p.tap_if(PERMISSION, 2):
        p.tap_if("Allow camera", 3)
        p.tap(PERMISSION, 8)
    if p.api < 29:  # saving photos needs a permission of its own there
        p.tap_if("=Allow", 4)
    p.tap_if("Got it", 4)


def live_camera(p):
    """The scene has noise in every frame, so a picture that doesn't change at all is a frozen one."""
    t0 = time.time()
    while True:
        bright, moves = p.moving()
        if bright >= 15 and moves >= 0.1:
            return f"brightness {bright}, change {moves}" + (f", but only after {time.time() - t0:.0f} s" if time.time() - t0 > 4 else "")
        if time.time() - t0 > 12:
            raise AssertionError(f"no live picture (brightness {bright}, change {moves})")


def wait_for_photo(seconds, folder="match"):
    """Waits until the app has taken a photo by itself; keeps a picture whenever the words on the screen change."""
    def do(p):
        os.makedirs(f"{OUT}/{folder}", exist_ok=True)
        had, t0, said, last, k = len(p.photos()), time.time(), [], None, 0
        while time.time() - t0 < seconds:
            p.look()
            now = p.text()
            if now != last and k < 24:
                k, last = k + 1, now
                p.picture().save(f"{OUT}/{folder}/{time.time() - t0:05.1f}.jpg", quality=80)
            for n in p.nodes:  # the coaching is the largest text over the picture; short, and not a button
                if n.text and not n.clickable and 6 < len(n.text) < 60 and n.text not in said:
                    said.append(n.text)
            if len(p.photos()) > had:
                return f"photo after {time.time() - t0:.0f} s; said: " + "; ".join(said[-9:])
        raise AssertionError(f"no photo within {seconds} s; said: " + "; ".join(said[-12:]))
    return do


def photo_count(change):
    """Runs after a step that adds or removes photos."""
    def do(p):
        time.sleep(1.5)
        now = len(p.photos())
        was, p.count = getattr(p, "count", 0), now
        if (now > was) != (change > 0) or now == was:
            raise AssertionError(f"photos on the phone: {was} before, {now} after")
        return f"photos on the phone: {now}"
    return do


def offline(p):
    """What Android knows of the installed app: Poseit promises that nothing leaves the phone."""
    said = p.shell(f"dumpsys package {PACKAGE}", 30)
    asks = sorted(set(re.findall(r"android\.permission\.(\w+)", said)))
    online = [x for x in asks if x in ("INTERNET", "ACCESS_NETWORK_STATE")] + re.findall(r"\S*datatransport\S*", said)
    if online or "CAMERA" not in asks:
        raise AssertionError(f"asks for {', '.join(asks) or 'nothing at all'}; {', '.join(online)}")
    return "asks for " + ", ".join(asks)


def note_count(p):
    p.count = len(p.photos())
    return f"photos on the phone: {p.count}"


def in_front(*parts):
    def do(p):
        end = time.time() + 8
        while time.time() < end:
            f = p.front()
            if any(x.lower() in f.lower() for x in parts):
                return f
            time.sleep(0.4)
        raise AssertionError(f"in front: {f}")
    return do


def back_to(words, most=4):
    def do(p):
        for _ in range(most):
            if p.find(words, 1.2) and PACKAGE in p.front():
                return
            p.back()
        p.see(words, 3)
    return do


def pull_photo(p):
    """The last photo itself, to see that it is upright and has no drawing on it."""
    files = p.photos()
    if not files:
        raise AssertionError("no photo to look at")
    p.adb("pull", files[-1], f"{OUT}/photo.jpg", timeout=30)
    im = Image.open(f"{OUT}/photo.jpg")
    turn = im.getexif().get(274, 1)
    bright = im.convert("L").resize((1, 1), Image.BOX).getpixel((0, 0))
    if bright < 15:
        raise AssertionError("the photo is black")
    return f"{im.width}x{im.height}, exif turn {turn}, {os.path.getsize(f'{OUT}/photo.jpg') // 1024} KB"


# -------------------------------------------------------------------- the scenarios

def chips_to_start(p):
    y = p.see("Sitting", 2).centre[1] / p.size()[1]
    for _ in range(2):
        p.swipe(.15, y, .75, y, 200)


def clear_filters(p):
    p.tap_if("=Clear filters", 1)


def poses_home(p):
    """The first tab as it opens: no search, at the top."""
    leave_to_tabs(p)
    p.tap("=Poses")
    p.tap_if("Close search", 1.5)
    top_of_list(p)


def open_pose(w, name="Hand on hip"):
    w.step("Search opens", "Search", see="Search")
    w.step("Search finds the pose", type_(name.lower()), see=name)
    w.step("Pose page", hide_keyboard, name, see="Try this pose")


def intro(w):
    w.step("First launch", fresh, see="Choose a pose", wait=25)
    w.step("Poses", "Choose a pose", see="Search", wait=12)


def main(w):
    p = w.p
    intro(w)
    w.step("It has no way to go online", offline)
    w.step("Scroll the poses", lambda p: [p.swipe(.5, .75, .5, .3) for _ in range(3)] and None)
    w.step("Back to the top", top_of_list)
    w.step("A category", "Sitting", pause(1))
    w.step("All poses again", chips_to_start, "=All", pause(1))
    w.step("Filters", "Filters", see="Just me")
    w.step("Filter by people", "Two people", pause(1))
    w.step("Filters closed", "Show ", see="Search poses")
    w.step("Filters cleared", "Filters", "Anyone", "Show ", see="Search poses")
    w.step("Search inside a category still finds everything", "Sitting", "Search", type_("hand on hip"), see="=Hand on hip")
    w.step("Search closed", hide_keyboard, clear_filters, "Close search", see="Settings")
    open_pose(w)
    w.step("Save it as a favourite", "Add Hand on hip to favourites", see="Remove Hand on hip")
    w.step("How to do it", scroll("Where to put the phone"))
    w.step("More like this", scroll("More like this"), optional=True)
    w.step("Flip", lambda p: [p.swipe(.5, .3, .5, .8, 200) for _ in range(4)] and None, "Flip left and right", pause(1))
    w.step("Flip back", "Flip left and right", pause(1))
    w.step("Try this pose asks for the camera", note_count, "Try this pose", pause(3))
    w.step("Allow the camera", allow_camera, see=SHUTTER, wait=15)
    w.step("The camera shows a picture", live_camera)
    if SLOW_CODE:
        w.step("Body tracking started", tracking_started)
        w.step("It follows the person", follows, limit=120)
    w.step("It takes the photo by itself", wait_for_photo(180 if SLOW_CODE else 100), limit=210, photo=True, optional=SLOW_CODE)
    w.step("After the shot", see="Keep|Retake", wait=3, optional=True)
    w.step("Keep", lambda p: p.tap_if("Keep", 1) and None, see=SHUTTER, wait=10)
    w.step("The photo is on the phone", photo_count(+1), pull_photo, photo=True, optional=SLOW_CODE)
    w.step("The sample picture opens large", "Picture of Hand on hip", see="Make the picture small again")
    w.step("and closes again", "Make the picture small again", see="Picture of Hand on hip")
    w.step("Back closes it too", "Picture of Hand on hip", pause(1), lambda p: p.back(), see="Picture of Hand on hip")
    w.step("More", "=More", see="Take the photo for me")
    w.step("Take photos by hand", "Take the photo for me", pause(1))
    w.step("More closed", lambda p: p.back(), see=SHUTTER)
    w.step("Retake deletes the photo", note_count, SHUTTER, pause(3), photo_count(+1), "Retake", photo_count(-1), see=SHUTTER, wait=10, limit=60, photo=True)
    # Whoever leaves right after the shutter still has the photo.
    w.step("Shutter, and home at once", SHUTTER, lambda p: p.home(), pause(4), photo_count(+1), lambda p: p.launch(),
           lambda p: p.tap_if("Keep", 5) and None, see=SHUTTER, wait=15, limit=80, photo=True)
    w.step("Shutter", note_count, SHUTTER, pause(3), photo_count(+1), limit=60, photo=True)
    w.step("Keep the second one", lambda p: p.tap_if("Keep", 3) and None, see=SHUTTER, wait=10)
    if SLOW_CODE:  # one photo is deleted further down, and one is needed after that
        w.step("One more", note_count, SHUTTER, pause(5), photo_count(+1), lambda p: p.tap_if("Keep", 3) and None, see=SHUTTER, wait=10, limit=60)
    # While somebody is being coached their hints have the place of the strip; the name of the pose brings it back.
    w.step("Another pose from the strip", lambda p: p.find("All poses", 2) or p.tap("Choose another pose"), "All poses", pause(1.5))
    w.step("Strip closed", back_to(SHUTTER))
    w.step("Front camera", "Switch camera", pause(3), live_camera)
    w.step("Rear camera again", "Switch camera", pause(3), live_camera)
    w.step("Home and back", lambda p: (p.home(), time.sleep(4), p.launch()) and None, pause(2), live_camera)
    w.step("Leave the camera", "Close camera", back_to("=Saved", 5), see="Search poses|Search")
    w.step("Photos tab", "=Photos", pause(1.5))
    w.step("Back ends selecting", "=Select photos", lambda p: p.see("Stop selecting", 3) and None, lambda p: p.back(), see="=Select photos", photo=True)
    w.step("Photo viewer", first_photo, see="Share", photo=True)
    w.step("Share", "Share", in_front("chooser", "resolver", "intentresolver"), photo=True)
    w.step("Share closed", lambda p: p.back(), see="Delete", photo=True)
    w.step("Delete a photo", note_count, "=Delete", see="Delete this photo?", photo=True)
    w.step("Deleted", confirm_delete, lambda p: p.see("Undo", 5) and None, lambda p: p.gone("Undo", 20), photo_count(-1), limit=60, photo=True)
    w.step("Back to the tabs", back_to("=Saved"), "=Saved", see="Hand on hip")
    w.step("Back ends a search", poses_home, "Search", lambda p: p.see("Close search", 3) and None, hide_keyboard, lambda p: p.back(), see="Settings")
    w.step("My poses", "=Saved", "My poses", see="From a photo")
    own_pose(w)
    settings(w)
    w.step("The app survives being closed", restart, see="Search|Saved", wait=20)
    open_pose(w)
    w.step("Killed in the background on a pose page", killed_in_background, see="Try this pose", wait=15)
    w.step("Frames while scrolling the poses", poses_home, scroll_frames, limit=60)


def first_photo(p):
    p.look()
    w, h = p.size()
    tiles = [n for n in p.nodes if n.clickable and n.pkg == PACKAGE and n.box[2] - n.box[0] < w * .6
             and abs((n.box[2] - n.box[0]) - (n.box[3] - n.box[1])) < w * .2 and h * .12 < n.centre[1] < h * .85 and n.box[2] - n.box[0] > w * .22]
    if not tiles:
        raise AssertionError("no photo in the grid")
    p.d.click(*tiles[0].centre)
    p.find("Share", 4) or p.d.click(w // 2, h // 2)


def confirm_delete(p):
    """The button of the question, not the one behind it."""
    p.see("Delete this photo?", 3)
    n = max((n for n in p.nodes if plain(n.text) == "delete"), key=lambda n: n.centre[1])
    p.d.click(*n.centre)


def own_pose(w, photo=True):
    w.step("A pose page for editing", poses_home, see="Settings")
    open_pose(w)
    w.step("Editor", "=More", "Edit a copy", see="Drag the dots|Save")
    w.step("Move an arm", lambda p: p.swipe(.62, .42, .72, .33, 700), pause(1))
    w.step("Back asks before the work is lost", lambda p: p.back(), see="Leave without saving?")
    w.step("Stay", "=Stay", see="=Save")
    w.step("Save sheet", "=Save", see="Save as a new pose|Save pose")
    w.step("Saved as my pose", save_new_pose, pause(2), see="Saved as a new pose|Pose saved|My pose|Try this pose")
    w.step("It is under My poses", back_to("=Saved", 5), "=Saved", "My poses", pause(1.5))
    if photo:
        w.step("Create from a photo", create_from_photo(200 if SLOW_CODE else 40), limit=230 if SLOW_CODE else 90, photo=True)
    w.step("Back again", leave_to_tabs)


def top_of_list(p):
    for _ in range(4):
        p.swipe(.5, .3, .5, .8, 400)  # a quicker one counts as a tap on a slow phone


def save_new_pose(p):
    hide_keyboard(p)
    n = p.see("Save as a new pose|=Save pose", 3)
    buttons = [n for n in p.nodes if plain(n.text) in ("save as a new pose", "save pose", "save")]
    p.d.click(*max(buttons or [n], key=lambda n: n.centre[1]).centre)


def create_from_photo(patience=40, way_in="From a photo"):
    def do(p):
        p.tap(way_in)
        p.tap("Choose a photo", 8)
        time.sleep(3)
        p.look()
        w, h = p.size()
        pick = p.match("Photo taken|Poseit_|IMG_|image")
        p.d.click(*(pick.centre if pick else (w // 6, int(h * .55))))
        t0 = time.time()
        p.tap_if("Add|Done", 1.5)
        n = p.see("Save pose|Nobody found|Too little|Can't look|doesn't open|isn't supported|No one found|Couldn't trace", patience)
        if plain(n.text) != "save pose":
            raise AssertionError(n.words[0])
        return f"found the person in the photo after {time.time() - t0:.0f} s"
    return do


def leave_to_tabs(p):
    for _ in range(6):
        if p.tap_if("=Leave|=Discard", .5):
            continue
        if p.find("=Saved", .8) and p.find("=Photos", .5):
            return
        p.back()
    p.see("Saved", 3)


def settings(w):
    w.step("Settings", poses_home, "Settings", see="Taking photos")
    w.step("Strict, and back to normal", "=Strict", pause(.7), "=Normal", pause(.7))
    w.step("Further down", scroll("Photos"), pause(.5))
    w.step("Back up my poses", tap_scroll("Back up my poses"), in_front("documentsui"))
    w.step("The back-up is saved", "=Save", see="Exported|Couldn't")
    w.step("Credits", tap_scroll("Credits and licences"), see="Pictures of the poses|Made for Poseit")
    w.step("A photo's credit", tap_scroll("Photo of a person in the Hand on hip pose"), see="=Changes")
    w.step("Its licence", "=Licence", see="Open its web page")
    w.step("Back leads to the credit, then to the list", lambda p: p.back(), lambda p: p.see("=Changes", 4) and None, lambda p: p.back(),
           lambda p: p.gone("=Changes", 4) and None, see="Photos from Mixkit")
    w.step("Out of settings", leave_to_tabs)


def restart(p):
    p.shell(f"am force-stop {PACKAGE}")
    return re.sub(r"\s+", " ", " ".join(re.findall(r"(?:LaunchState|TotalTime): \S+", p.launch())))


def killed_in_background(p):
    p.home()
    time.sleep(2)
    before = p.pid()
    p.shell(f"am kill {PACKAGE}")
    time.sleep(1)
    p.launch()
    time.sleep(1.5)
    return f"process {before} became {p.pid()}"


def scroll_frames(p):
    p.frames(reset=True)
    for _ in range(6):
        p.swipe(.5, .8, .5, .25, 180)
    for _ in range(6):
        p.swipe(.5, .25, .5, .8, 180)
    return "frames: " + ", ".join(f"{k} {v}" for k, v in p.frames().items())


def denied(w):
    intro(w)
    open_pose(w)
    w.step("Try this pose", "Try this pose", pause(3))
    w.step("Refuse the camera", lambda p: p.find(REFUSE, 1) or p.tap_if("Allow camera", 3), REFUSE, see="Allow camera|Open settings")
    w.step("Refuse it again", "Allow camera", REFUSE, see="Open settings|Allow camera")
    w.step("For good: the way to the phone's settings", lambda p: p.find("Open settings", 1) or p.tap_if("Allow camera", 2), "Open settings", in_front("settings"))
    w.step("Allowed there, back in the app", lambda p: p.shell(f"pm grant {PACKAGE} android.permission.CAMERA") and None, lambda p: p.back(), pause(2),
           lambda p: PACKAGE in p.front() or p.launch(), lambda p: p.tap_if("Got it", 4) and None, see=SHUTTER, wait=15)
    w.step("The camera shows a picture", live_camera)
    w.step("It takes the photo by itself", wait_for_photo(80), limit=110, photo=True)
    w.step("Taken away while in the background", lambda p: p.home(), lambda p: p.shell(f"pm revoke {PACKAGE} android.permission.CAMERA") and None,
           pause(3), launch, see="Allow camera|Open settings|Try this pose|Search|Poses", wait=20)


def to_camera(w):
    intro(w)
    open_pose(w)
    w.step("To the camera", "Try this pose", allow_camera, see=SHUTTER, wait=20)


def endure(w, seconds, every=20):
    """Memory, processor and frame times during a long stay in the camera."""
    p = w.p
    table = ["| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |", "|" + "---|" * 12]
    first = last = None
    w.guard(lambda: p.frames(reset=True), 30)
    t0 = time.time()
    while time.time() - t0 < seconds:
        time.sleep(max(1, every - 3))
        m, c, f = (w.guard(g, 30, {}) for g in (p.memory, p.cpu, p.frames))
        w.guard(lambda: p.frames(reset=True), 30)
        if not m or not m["total"]:
            continue
        first, last = first or m, m
        table.append(f"| {time.time() - t0:.0f} s | {m['total']} | {m['java']} | {m['native']} | {m['graphics']} | {c} | {f.get('frames')} | "
                     f"{f.get('janky')} | {f.get('p50')} | {f.get('p90')} | {f.get('p95')} | {f.get('p99')} |")
        print("       ", table[-1], flush=True)
    w.notes += ["In the camera (frame times in ms):", "", *table]
    return first, last


def long(w):
    to_camera(w)
    w.step("The camera shows a picture", live_camera)
    first, last = endure(w, int(os.environ.get("STAY", 180)))

    def steady(p):
        if not first:
            raise AssertionError("no memory numbers")
        if last["total"] > first["total"] * 1.35 + 40:
            raise AssertionError(f"memory grew from {first['total']} to {last['total']} MB")
        return f"{first['total']} MB at first, {last['total']} MB at the end"

    w.step("Memory stays level", steady)
    w.step("Still live after three minutes", live_camera)
    w.step("Photos were taken", note_count)
    w.step("Out and in ten times", in_and_out, limit=150)
    w.step("Still live", live_camera)


def shipped(w):
    """The APK people download: does it start, open the camera, start body tracking and take a photo?"""
    to_camera(w)
    w.step("The camera shows a picture", live_camera)
    w.step("Body tracking started", tracking_started)
    w.step("It follows the person", follows, limit=120, optional=True)
    w.step("Shutter", note_count, SHUTTER, pause(5), photo_count(+1), limit=60, photo=True)
    w.step("The photo", pull_photo)
    w.step("Front camera", lambda p: p.tap_if("Keep", 3) and None, "Switch camera", pause(4), live_camera)
    w.step("Leave the camera", "Close camera", back_to("=Saved", 5), "=Saved", "My poses", see="From a photo")
    w.step("It finds the person in a photo", create_from_photo(200), limit=230)


# What the app only says about someone it sees (pose-core/match/MatchHints.kt), whole, so that no name of a pose and no
# line of the "How it works" card counts.
HINT = re.compile(r"(\w+ person: |Person \d: )?((Raise|Bend|Straighten|Move|Lift|Lower|Show|Drop|Cross|Tilt|Lean to|Move to|Turn a little to) your .*|"
                  r"(Left|Right|left|right) (hand|arm|foot) (to|on|in|behind|above|around|up|down|out|a little|higher|lower|further)\b.*|"
                  r"Hold hands|Feet wide apart|Feet close together|Stand the phone upright|Hold still|Nearly there|Step back|Come closer|Turn to face the camera|Stand up|Come up a little|Look at the camera)$")


def follows(p):
    """A hint that only a person in view can cause. Translated code may need long for that, so this is not a must."""
    t0 = time.time()
    while time.time() - t0 < 90:
        p.look()
        said = next((n.text for n in p.nodes if n.pkg == PACKAGE and HINT.match(n.text)), None)
        if said:
            return f"{said}, after {time.time() - t0:.0f} s"
        time.sleep(1)
    raise AssertionError("no hint within 90 s")


def tracking_started(p):
    """From the log: MediaPipe prints that its graph runs; the app prints when it could not make one."""
    log = p.shell(f"logcat -d --pid={p.pid()}", 30)
    bad = re.search(r".*(no caller found|could not be created|isn't supported on this device|UnsatisfiedLinkError).*", log)
    if bad:
        raise AssertionError(bad[0][31:200])
    good = re.search(r".*(TensorFlow Lite XNNPACK|GL version|Created TensorFlow Lite|InferenceCalculator|gl_context).*", log)
    return good[0][31:160] if good else "no complaint in the log"


def in_and_out(p):
    before = p.memory()["total"]
    for _ in range(10):
        p.home()
        p.launch()
        time.sleep(1.5)
    return f"{before} MB before, {p.memory()['total']} MB after"


def screens(w):
    """Everything but the camera, for an Android whose emulated camera takes the whole phone down."""
    intro(w)
    w.step("It has no way to go online", offline)
    open_pose(w)
    w.step("Save it as a favourite", "Save pose|Add Hand on hip to favourites", see="Remove from saved|Remove Hand on hip from favourites")
    w.step("Back to the tabs", poses_home, "=Saved", see="Hand on hip")
    own_pose(w, photo=False)
    w.step("Photos tab asks for access", "=Photos", see="Allow access")
    w.step("Allowed", "Allow access", lambda p: p.tap_if("=Allow", 5) and None, see="No photos yet")
    settings(w)
    w.step("The app survives being closed", restart, see="Search|Saved", wait=20)
    open_pose(w)
    w.step("Killed in the background on a pose page", killed_in_background, see="Try this pose", wait=15)


def small(w):
    """A small screen, large text, dark: does everything still fit?"""
    p = w.p
    p.shell("settings put system font_scale 1.3")
    p.shell("cmd uimode night yes")
    intro(w)
    w.step("Scrolled", lambda p: p.swipe(.5, .75, .5, .3))
    w.step("Filters", "Filters", see="Just me")
    w.step("Filters closed", "Show ", top_of_list, see="Search")
    open_pose(w)
    w.step("The button is still there after scrolling", scroll("Where to put the phone"), see="Try this pose")
    w.step("To the camera", "Try this pose", pause(3), allow_camera, see=SHUTTER, wait=20)
    w.step("The camera shows a picture", live_camera)
    w.step("It takes the photo by itself", wait_for_photo(80), limit=110, photo=True)
    w.step("Keep", lambda p: p.tap_if("Keep", 1) and None, see=SHUTTER, wait=10)
    w.step("More", "=More", pause(1))
    w.step("Leave the camera", back_to("=Saved", 6))
    w.step("Saved", "=Saved", pause(1))
    w.step("My poses", "My poses", pause(1))
    w.step("Photos", "=Photos", pause(1))
    w.step("Settings", poses_home, "Settings", pause(1))
    w.step("Settings, further down", lambda p: p.swipe(.5, .8, .5, .2), pause(.5))
    w.step("Light again", lambda p: p.shell("cmd uimode night no") and None, pause(2))


def released(w):
    """Version 1.2.0 through its own screens."""
    w.step("First launch", fresh, see="Next|Get started", wait=30)
    for i in range(3):
        w.step(f"Introduction {i + 2}", "Next", pause(1.2))
    w.step("Asks for the camera", "Get started", see=PERMISSION)
    w.step("Home", PERMISSION, see="Search poses", wait=15)
    w.step("Home, further down", lambda p: p.swipe(.5, .75, .5, .3), pause(1))
    w.step("Search", top_of_list, tap_scroll("Search poses", top=True), type_("hand on hip"), see="Hand on hip")
    w.step("Pose page", hide_keyboard, "=Hand on hip", see="Try this pose")
    w.step("Pose page, further down", lambda p: p.swipe(.5, .7, .5, .3), pause(1))
    w.step("Try this pose", "Try this pose", see=SHUTTER, wait=20)
    w.step("The camera shows a picture", pause(3), live_camera)
    w.step("Body tracking runs", tracking_state)
    w.step("It takes the photo by itself", note_count, wait_for_photo(60), limit=90, photo=True)
    w.step("Shutter", note_count, SHUTTER, pause(4), photo_count(+1), limit=60, photo=True)
    w.step("Shutter again", note_count, SHUTTER, pause(4), photo_count(+1), limit=60)
    w.step("The photo", pull_photo)
    endure(w, int(os.environ.get("STAY", 60)))
    w.step("Quick settings", "Quick settings", pause(1.5))
    w.step("Back on the pose page", lambda p: p.back(), back_to("Try this pose"))
    w.step("Settings", back_to("Settings"), "Settings", pause(1.5))


def tracking_state(p):
    p.find("Pose match|Nobody detected|Pose detection unavailable|Pose matching unavailable", 12)
    hit = p.match("Pose detection unavailable|Pose matching unavailable|Pose detection couldn't start")
    if hit:
        raise AssertionError(hit.words[0])
    hit = p.match("Pose match|Nobody detected|Starting pose detection")
    return hit.words[0] if hit else "nothing said: " + p.text()[:120]


SCENARIOS = dict(main=main, screens=screens, denied=denied, long=long, small=small, shipped=shipped, released=released)

if __name__ == "__main__":
    from upgrade import upgrade, upgrade_photo

    SCENARIOS |= {"upgrade": upgrade, "upgrade-photo": upgrade_photo}
    signal.signal(signal.SIGALRM, lambda *_: (_ for _ in ()).throw(TimeoutError()))
    signal.alarm(90)
    walk = Walk()
    signal.alarm(0)
    try:
        SCENARIOS[NAME](walk)
    except Exception:
        traceback.print_exc()
    sys.exit(1 if walk.finish() else 0)
