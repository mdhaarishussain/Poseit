"""The cast: invented adults, each a mix of CC0 MakeHuman morph targets, with their own clothes and hair."""
import numpy as np
import assets as A


def macro(gender, race, muscle=0.5, weight=0.5, height=0.5, ideal=0.8):
    g = {"f": "female", "m": "male"}[gender]
    def split(x, lo, mid, hi):
        return {lo: max(0, 1 - 2 * x), mid: 1 - abs(2 * x - 1), hi: max(0, 2 * x - 1)}
    ms = split(muscle, "minmuscle", "averagemuscle", "maxmuscle")
    ws = split(weight, "minweight", "averageweight", "maxweight")
    w = {f"macrodetails/{r}-{g}-young": f for r, f in race.items()}
    for m, mf in ms.items():
        for q, qf in ws.items():
            f = mf * qf
            if f < 1e-4:
                continue
            w[f"macrodetails/universal-{g}-young-{m}-{q}"] = f
            if height > 0.5:
                w[f"macrodetails/height/{g}-young-{m}-{q}-maxheight"] = f * (2 * height - 1)
            else:
                w[f"macrodetails/height/{g}-young-{m}-{q}-minheight"] = f * (1 - 2 * height)
            pth = f"macrodetails/proportions/{g}-young-{m}-{q}-idealproportions"
            if (A.DATA / "targets" / (pth + ".target")).exists():
                w[pth] = f * ideal
    return w


def both(name, w):
    return {name.replace("@", "l"): w, name.replace("@", "r"): w}


def smile(race, k=0.5):
    p = f"expression/units/{race}/"
    return {p + "mouth-corner-puller": k, p + "mouth-elevation": 0.12 * k,
            p + "eye-left-slit": 0.10 * k, p + "eye-right-slit": 0.10 * k}


APPEAL_F = {**both("eyes/@-eye-scale-incr", 0.65), **both("eyes/@-eye-height2-incr", 0.6),
            "head/head-oval": 0.45, "nose/nose-scale-horiz-decr": 0.35, "nose/nose-volume-decr": 0.4,
            "nose/nose-point-up": 0.25, "mouth/mouth-upperlip-volume-incr": 0.35,
            "mouth/mouth-lowerlip-volume-incr": 0.3, "chin/chin-width-decr": 0.3,
            **both("cheek/@-cheek-bones-incr", 0.25), "head/head-age-decr": 0.35,
            **both("eyes/@-eye-bag-decr", 0.6)}
APPEAL_M = {**both("eyes/@-eye-scale-incr", 0.60), **both("eyes/@-eye-height2-incr", 0.75), **both("eyes/@-eye-height1-incr", 0.4), **both("eyes/@-eye-height3-incr", 0.4),
            "head/head-oval": 0.2, "nose/nose-volume-decr": 0.25, "chin/chin-width-incr": 0.15,
            "chin/chin-prominent-incr": 0.2, "head/head-age-decr": 0.2, **both("eyes/@-eye-bag-decr", 0.6)}

CAST = {
    "asha": dict(gender="f", height_m=1.66,
        morph={**macro("f", {"caucasian": .50, "asian": .30, "african": .20}, muscle=.55, weight=.42, height=.55, ideal=.9),
               **APPEAL_F, **smile("caucasian", .95)},
        skin=(0.42, 0.225, 0.130), lip=(0.42, 0.13, 0.105), hair=(0.018, 0.011, 0.008), hairstyle="long_wavy",
        iris=(0.09, 0.045, 0.02), top="tee", top_color=(0.86, 0.235, 0.13), bottom="trousers",
        bottom_color=(0.055, 0.075, 0.125), shoe_color=(0.86, 0.84, 0.80)),
    "rohan": dict(gender="m", height_m=1.78,
        morph={**macro("m", {"caucasian": .55, "asian": .20, "african": .25}, muscle=.55, weight=.42, height=.6, ideal=.9),
               **APPEAL_M, **smile("caucasian", 1.1)},
        skin=(0.40, 0.212, 0.122), lip=(0.33, 0.115, 0.085), hair=(0.013, 0.009, 0.007), hairstyle="short_quiff",
        iris=(0.07, 0.035, 0.018), top="shirt", top_color=(0.80, 0.77, 0.70), button=(.30, .22, .16), bottom="trousers",
        bottom_color=(0.075, 0.10, 0.085), shoe_color=(0.16, 0.105, 0.07)),
    "mei": dict(gender="f", height_m=1.64,
        morph={**macro("f", {"asian": .70, "caucasian": .30}, muscle=.5, weight=.42, height=.5, ideal=.9),
               **APPEAL_F, **smile("asian", .95)},
        skin=(0.68, 0.44, 0.315), lip=(0.55, 0.19, 0.16), hair=(0.028, 0.015, 0.010), hairstyle="bob",
        iris=(0.08, 0.04, 0.02), top="knit", top_color=(0.90, 0.56, 0.17), button=(.36, .17, .07), bottom="trousers",
        bottom_color=(0.60, 0.53, 0.43), shoe_color=(0.80, 0.78, 0.75)),
    "tunde": dict(gender="m", height_m=1.80,
        morph={**macro("m", {"african": .8, "caucasian": .2}, muscle=.58, weight=.42, height=.62, ideal=.9),
               **APPEAL_M, **smile("african", 1.25)},
        skin=(0.185, 0.090, 0.050), lip=(0.22, 0.085, 0.068), hair=(0.010, 0.008, 0.007), hairstyle="crop",
        iris=(0.045, 0.022, 0.012), top="tee", top_color=(0.13, 0.33, 0.33), bottom="trousers",
        bottom_color=(0.47, 0.40, 0.31), shoe_color=(0.85, 0.83, 0.79)),
}


def variant(name, of, **k):
    d = dict(CAST[of]); m = dict(d["morph"]); m.update(k.pop("extra", {})); d.update(k); d["morph"] = m; CAST[name] = d


SHUT = lambda race: {f"expression/units/{race}/eye-left-closure": .95, f"expression/units/{race}/eye-right-closure": .95, f"expression/units/{race}/eye-left-slit": 0, f"expression/units/{race}/eye-right-slit": 0}
variant("tunde_shirt", "tunde", top="shirt", top_color=(.42, .53, .66), button=(.80, .78, .74), bottom_color=(.10, .105, .125), shoe_color=(.13, .085, .055))
variant("asha_shirt", "asha", hairstyle="bun", top="shirt", top_color=(.80, .76, .69), button=(.35, .28, .22), bottom_color=(.12, .10, .10), shoe_color=(.12, .10, .10))
variant("asha_bun", "asha", hairstyle="bun")
variant("mei_shut", "mei", extra=SHUT("asian")); variant("tunde_shut", "tunde", extra=SHUT("african")); variant("rohan_shut", "rohan", extra=SHUT("caucasian"))
