"""The phone under test: finds things on the screen by their words, taps them, takes pictures, reads the phone's own numbers.

Every call to the phone has a time limit, so a hung app or a dead emulator costs seconds, not the job.
"""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass

from PIL import Image, ImageChops, ImageStat

PACKAGE = os.environ.get("PACKAGE", "com.poseit.app")


@dataclass
class Node:
    text: str
    desc: str
    cls: str
    pkg: str
    clickable: bool
    enabled: bool
    checked: bool
    box: tuple
    clip: tuple  # the scrolling list it is in: what touches its edge may be half scrolled away
    inside: list  # the words of everything in it

    @property
    def words(self):
        return [w for w in (self.text, self.desc) if w]

    @property
    def centre(self):
        x0, y0, x1, y1 = self.box
        return (x0 + x1) // 2, (y0 + y1) // 2


def plain(s):
    return re.sub(r"\s+", " ", s.replace("\u2019", "'").replace("\u2026", "...")).strip().lower()


class Phone:
    def __init__(self, out):
        self.out = out
        self.d = None
        self.nodes = []
        self.api = int(self.shell("getprop ro.build.version.sdk") or 0)
        self.connect()

    # ---------------------------------------------------------------- plumbing

    def adb(self, *args, timeout=20, binary=False):
        try:
            r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
        except subprocess.TimeoutExpired:
            return b"" if binary else ""
        return r.stdout if binary else r.stdout.decode("utf8", "replace").replace("\r", "").strip()

    def shell(self, cmd, timeout=20):
        return self.adb("shell", cmd, timeout=timeout)

    def connect(self):
        import uiautomator2 as u2
        self.d = u2.connect()
        self.d.jsonrpc.setConfigurator({"waitForIdleTimeout": 150, "waitForSelectorTimeout": 0})

    # ---------------------------------------------------------------- reading the screen

    def look(self):
        """Reads the screen's elements. A screen that never rests (camera, countdown) still answers."""
        for attempt in range(3):
            try:
                xml = self.d.dump_hierarchy()
                break
            except TimeoutError:
                raise
            except Exception:
                if attempt == 2:
                    raise
                time.sleep(0.7)
        self.xml = xml
        out = []

        def walk(e, clip):
            b = re.findall(r"-?\d+", e.get("bounds", ""))
            if len(b) == 4:
                box = tuple(map(int, b))
                if box[2] > box[0] and box[3] > box[1]:
                    inside = [w for c in e.iter() for w in (c.get("text"), c.get("content-desc")) if w]
                    out.append(Node(e.get("text") or "", e.get("content-desc") or "", e.get("class", ""), e.get("package", ""),
                                    e.get("clickable") == "true", e.get("enabled") != "false", e.get("checked") == "true", box, clip, inside))
                if e.get("scrollable") == "true":
                    clip = box
            for c in e:
                walk(c, clip)

        walk(ET.fromstring(xml), (0, 0, *self.size()))
        self.nodes = out
        other = next((n for n in out if re.search(r"(has stopped|keeps stopping|isn.t responding)", n.text) and "Poseit" not in n.text), None)
        close = other and next((n for n in out if n.text in ("Close app", "Wait", "OK")), None)
        if close:  # another app's trouble in front of ours
            print("       ", other.text, flush=True)
            self.d.click(*close.centre)
            time.sleep(0.7)
            return self.look()
        return out

    def match(self, words, nodes=None):
        """The best element for "Keep|Save": exact words first, then a beginning, then anywhere. "=Save" is exact only."""
        nodes = self.nodes if nodes is None else nodes
        for level in (0, 1, 2):
            for w in words.split("|"):
                only, w = w.startswith("="), plain(w.lstrip("="))
                if only and level:
                    continue
                hits = [n for n in nodes for t in map(plain, n.words)
                        if (level == 0 and t == w) or (level == 1 and t.startswith(w)) or (level == 2 and w in t)]
                if hits:  # something to press before a mere label; the smallest one is the control itself
                    return min(hits, key=lambda n: (not n.enabled, (n.box[2] - n.box[0]) * (n.box[3] - n.box[1])))
        return None

    def find(self, words, wait=8.0):
        end = time.time() + wait
        while True:
            self.look()
            hit = self.match(words)
            if hit or time.time() > end:
                return hit
            time.sleep(0.25)

    def text(self):
        return " | ".join(dict.fromkeys(w for n in self.nodes for w in n.words))

    # ---------------------------------------------------------------- doing things

    def tap(self, words, wait=8.0):
        n = self.find(words, wait)
        if not n:
            raise AssertionError(f'"{words}" is not on the screen')
        self.d.click(*n.centre)
        return n

    def tap_if(self, words, wait=1.0):
        n = self.find(words, wait)
        if n:
            self.d.click(*n.centre)
        return bool(n)

    def see(self, words, wait=8.0):
        n = self.find(words, wait)
        if not n:
            raise AssertionError(f'"{words}" did not appear; on the screen: {self.text()[:160]}')
        return n

    def gone(self, words, wait=8.0):
        end = time.time() + wait
        while time.time() < end:
            self.look()
            if not self.match(words):
                return
            time.sleep(0.25)
        raise AssertionError(f'"{words}" is still there')

    def swipe(self, x0, y0, x1, y1, ms=300):
        """In fractions of the screen."""
        w, h = self.size()
        self.shell(f"input swipe {int(x0 * w)} {int(y0 * h)} {int(x1 * w)} {int(y1 * h)} {ms}")
        time.sleep(0.5)

    def scroll_to(self, words, tries=8, top=False):
        for i in range(tries):
            n = self.find(words, 0.4)
            h = self.size()[1]
            if n and h * 0.08 < n.centre[1] < h * 0.9:
                return n
            self.swipe(0.5, 0.35 if top else 0.72, 0.5, 0.75 if top else 0.36)
        raise AssertionError(f'"{words}" not found while scrolling')

    def type(self, words):
        self.d.send_keys(words, clear=True) if self.api < 33 else self.shell("input text " + words.replace(" ", "%s"))
        time.sleep(0.8)
        field = self.d(className="android.widget.EditText")
        if field.exists and plain(field.get_text() or "") != plain(words):  # letters get lost on a busy emulator
            field.set_text(words)
            time.sleep(0.8)

    def back(self):
        self.shell("input keyevent 4")
        time.sleep(0.7)

    def home(self):
        self.shell("input keyevent 3")
        time.sleep(1)

    def size(self):
        if not hasattr(self, "_size"):
            self._size = tuple(map(int, re.findall(r"(\d+)x(\d+)", self.shell("wm size"))[-1]))
        return self._size

    # ---------------------------------------------------------------- the app and the system

    def launch(self):
        return self.shell(f"am start -W -n {PACKAGE}/.MainActivity", 40)

    def pid(self):
        return self.shell(f"pidof {PACKAGE}")

    def front(self):
        """What the user is looking at: the package and activity on top."""
        s = self.shell("dumpsys activity activities")
        m = re.search(r"(?:topResumedActivity|mResumedActivity|ResumedActivity)[^\n]*?([\w.]+/[\w.$]+)", s)
        return m.group(1) if m else ""

    def photos(self):
        """The photos Poseit has saved, as the phone's own gallery sees them."""
        rows = self.shell("content query --uri content://media/external/images/media --projection _id:_data", 25)
        return sorted(set(re.findall(r"_data=(\S*/Poseit/[^\s,]+)", rows)))

    def frames(self, reset=False):
        """Frame times since the last reset, in milliseconds."""
        s = self.shell(f"dumpsys gfxinfo {PACKAGE}" + (" reset" if reset else ""), 25)
        g = lambda p: (re.search(p, s) or [None, None])[1]
        return dict(frames=int(g(r"Total frames rendered: (\d+)") or 0), janky=g(r"Janky frames: \d+ \(([\d.]+)%"),
                    p50=g(r"\n50th percentile: (\d+)ms"), p90=g(r"\n90th percentile: (\d+)ms"),
                    p95=g(r"\n95th percentile: (\d+)ms"), p99=g(r"\n99th percentile: (\d+)ms"))

    def memory(self):
        """Megabytes: everything, the Java heap, native memory, graphics."""
        s = self.shell(f"dumpsys meminfo {PACKAGE}", 25)
        g = lambda p: round(int((re.search(p, s) or [0, 0])[1]) / 1024)
        return dict(total=g(r"TOTAL(?: PSS)?:?\s+(\d+)"), java=g(r"Java Heap:\s+(\d+)"), native=g(r"Native Heap:\s+(\d+)"),
                    graphics=g(r"Graphics:\s+(\d+)"))

    def cpu(self):
        """Share of one processor core the app uses, in per cent, over about two seconds."""
        pid = self.pid().split()
        if not pid:
            return None
        read = lambda: sum(map(int, self.shell(f"cat /proc/{pid[0]}/stat").rsplit(")", 1)[1].split()[11:13]))
        try:
            t0, a = time.time(), read()
            time.sleep(2)
            return round((read() - a) / (time.time() - t0))  # 100 ticks a second
        except (IndexError, ValueError):
            return None

    # ---------------------------------------------------------------- pictures

    def picture(self):
        import io
        raw = self.adb("exec-out", "screencap -p", binary=True, timeout=15)
        return Image.open(io.BytesIO(raw)).convert("RGB")

    def moving(self, box=(0.2, 0.25, 0.8, 0.5)):
        """(brightness, difference) of the middle of the screen in two pictures: is a live camera picture shown?"""
        w, h = self.size()
        crop = tuple(int(v * s) for v, s in zip(box, (w, h, w, h)))
        first = self.picture().crop(crop).convert("L")
        time.sleep(0.8)
        second = self.picture().crop(crop).convert("L")
        diff = ImageStat.Stat(ImageChops.difference(first, second)).mean[0]
        return round(ImageStat.Stat(second).mean[0]), round(diff, 2)

    # ---------------------------------------------------------------- faults a person with big fingers or a screen reader meets

    def awkward(self):
        """Controls of the app that are smaller than 48 dp or have no words for a screen reader."""
        dpi = int((re.findall(r"density: (\d+)", self.shell("wm density")) or ["320"])[-1])
        least = 48 * dpi / 160 - 2
        out = []
        for n in self.nodes:
            if not n.clickable or n.pkg != PACKAGE:
                continue
            x0, y0, x1, y1 = n.box
            c = n.clip
            name = next(iter(n.inside), "")
            cut = x0 <= c[0] + 1 or y0 <= c[1] + 1 or x1 >= c[2] - 1 or y1 >= c[3] - 1
            if min(x1 - x0, y1 - y0) < least and not cut:
                out.append(f"small: {name or 'unnamed'} {round((x1 - x0) * 160 / dpi)}x{round((y1 - y0) * 160 / dpi)}dp")
            if not name and not cut:
                out.append(f"no words: control at {n.centre}")
        return out
