"""What the 2D templates cannot say: who poses, what the hands touch, which foot stands where, props, camera pitch.

Marker names are in solve.Markers. 'L'/'R' are the person's own sides. In poses with several people, markers of
person n are written 'n:name'. Lengths in metres, angles in degrees.
"""
import numpy as np
import props as K

FLAT = dict(L="flat", R="flat")
AIR = dict(L="air", R="air")


def m_(s): return 1 if s == "L" else -1


def hip(s, i=0, fist=False):
    """hand on the hip, fingers to the front"""
    p = f"{i}:"
    if fist: return [("touch", p + "knuckles" + s, p + "hipf" + s, .02), ("bdir", p + "handdir" + s, (-m_(s) * .85, .15, -.5), .7)]
    return [("touch", p + "palm" + s, p + "hipf" + s, .026), ("face", p + "palm" + s, p + "hipf" + s, .6), ("bdir", p + "handdir" + s, (-m_(s) * .75, .45, -.35), .8)]


def on_knee(s, i=0):
    """hand resting on top of the thigh near the knee, away from the lap"""
    p = f"{i}:"
    return [("touch", p + "palm" + s, p + "kneetop" + s, .024), ("face", p + "palm" + s, p + "kneetop" + s, .8), ("ydir", p + "handdir" + s, p + "wrist" + s, (0, 1, 0), .07, .3)]


LAP_L, LAP_R = dict(LEFT_WRIST=.12, LEFT_HAND=.03), dict(RIGHT_WRIST=.12, RIGHT_HAND=.03)      # the template's wrist would put the hand in the lap


def pocket(s, i=0):
    """fingers slipped into the front pocket: the hand goes under the trouser surface"""
    p = f"{i}:"
    return [("touch", p + "fingers" + s, p + "pocket" + s, .008), ("face", p + "palm" + s, p + "pocket" + s, .9), ("bdir", p + "handdir" + s, (-m_(s) * .42, .30, -.9), 1.4)]


def crossed(over="R", i=0):
    """folded arms: the `over` hand lies on the other upper arm, the other hand is tucked in"""
    p = f"{i}:"; o, u = over, "LR"["RL".index(over)]
    return [("touch", p + "palm" + o, p + "upperarm" + u, .024, .9), ("face", p + "palm" + o, p + "upperarm" + u, .4),
            ("touch", p + "fingers" + u, p + "side" + o, .035, .7), ("front", p + "forearm" + o, p + "forearm" + u, .055), ("bdir", p + "handdir" + u, (m_(u) * -1, .1, .15), .5), ("ge", p + "forearm" + u, p + "belly", (0, 1, 0), .035), ("ge", p + "forearm" + o, p + "belly", (0, 1, 0), .05)]


def pk(*s): return [x for q in s for x in ((f"hand{q}", f"thigh{q}"), (f"hand{q}", "torso"), (f"farm{q}", "torso"))]


HAT_HAND = ([(6, 14, 14), (6, 12, 8), (6, 14, 8), (8, 15, 9), (10, 16, 9)], (12, 5, 0, -4, -8))      # laid over a hat crown
ONE = lambda who, **k: [dict(who=who, **k)]
S = {}


def pose(pid, figs, **k): S[pid] = dict(figs=figs, **k)


# ---------------------------------------------------------------- standing
pose("stand_hand_on_hip", ONE("asha", hands=dict(L="hip")), contacts=hip("L"))
pose("stand_hands_in_pockets", ONE("rohan", hands=dict(L="flat", R="flat")), contacts=pocket("L") + pocket("R"), nocollide=pk("L", "R"))
pose("stand_crossed_ankles", ONE("mei", feet=dict(L="flat", R="ball"), hands=dict(L="flat")), contacts=[("touch", "palmL", "buttockL", .02), ("face", "palmL", "buttockL", .5), ("front", "ankleR", "ankleL", .13)])
pose("stand_collar_touch", ONE("rohan", w=dict(LEFT_WRIST=.4, LEFT_HAND=.05), hands=dict(L="pinch", R="flat")), contacts=[("touch", "pinchL", "collartipL", .020, 1.5), ("bdir", "palmL", (-.35, -1, .1), .6)] + pocket("R"), nocollide=pk("R"))
pose("stand_look_away", ONE("asha_shirt", hands=dict(R="loosefist")), contacts=[("touch", "fingersR", "chestsideR", .045), ("bdir", "palmR", (.6, -.8, 0), .5)], props=lambda c: dict(front=K.strap_bag(c, "R")))
pose("stand_arms_crossed", ONE("tunde", hands=dict(L="soft", R="flat")), contacts=crossed("L"), tries=3)
pose("stand_hand_in_hair", ONE("asha", hands=dict(L="soft")), contacts=[("touch", "fingersL", "hairsideL", .012), ("face", "palmL", "hairsideL", .5)])
pose("stand_over_shoulder", ONE("mei", head_yaw_add=-14, look="cam"))
pose("stand_power_pose", ONE("tunde", hands=dict(L="hip", R="hip")), contacts=hip("L") + hip("R"))
pose("stand_sunglasses", ONE("rohan", hands=dict(L="pinch", R="flat")), contacts=[("touch", "pinchL", "templeL", .014), ("bdir", "palmL", (-.8, -.6, 0), .4)] + pocket("R"), nocollide=pk("R"), props=lambda c: dict(front=K.sunglasses(c)))

# ---------------------------------------------------------------- sitting
SIT = dict(pitch=8)
pose("sit_crossed_legs", ONE("asha", feet=dict(L="flat", R="air"), hands=dict(L="soft", R="soft"), depth=dict(thighR=-.15), limit=dict(hpR_y=(-45, 62))), contacts=[("touch", "kneebackR", "kneetopL", .035, 1.2), ("touch", "palmR", "kneetopR", .022), ("face", "palmR", "kneetopR", .4), ("touch", "palmL", "handbackR", .02, .8)],
     nocollide=[("shinR", "thighL"), ("shinR", "shinL"), ("handR", "handL")], props=lambda c: dict(front=K.chair(c)), **SIT)
pose("sit_elbows_on_knees", ONE("rohan", hands=dict(L="cup", R="cup"), lean_root=.45), contacts=[("touch", "elbowtipR", "kneetopR", .018), ("touch", "elbowtipL", "kneetopL", .018), ("touch", "palmR", "palmL", .035, .7)], nocollide=[("handL", "handR")], props=lambda c: dict(front=K.cube_seat(c, 0, (.60, .46), fwd=.02)), **SIT)
pose("sit_one_knee_up", ONE("tunde", ground=dict(R=.16), w=dict(LEFT_ANKLE=.8, LEFT_FOOT=.2, LEFT_KNEE=.9), hands=dict(R="relaxed", L="flat")), contacts=[("touch", "forearminR", "kneeR", .03), ("sameaxis", "palmL", "buttockL", 2, 0.0), ("dir", "palmL", (0, 0, -1), .8), ("front", "toeR", "shinlowL", .05), ("front", "heelR", "calfL", .04)], tries=4,
     props=lambda c: dict(front=steps_for(c)), pitch=8)
pose("sit_side_saddle", ONE("mei", hands=dict(L="soft", R="soft")), contacts=[("touch", "palmR", "thighR", .022), ("touch", "palmL", "handbackR", .016), ("face", "palmL", "thighR", .3), ("touch", "kneesideL", "kneesideR", .0, .0)], nocollide=[("handL", "handR")], props=lambda c: dict(front=K.bench(c, 1.25, yaw=8)), **SIT)
pose("sit_steps_sideways", ONE("asha", feet=dict(L="heel", R="flat"), hands=dict(L="flat")), contacts=[("touch", "forearmR", "kneeR", .060, .8), ("ge", "forearmR", "kneeR", (0, 0, 1), .045, "w"), ("ge", "palmR", "kneeR", (0, 0, 1), .0, "w"), ("bdir", "palmR", (0, .3, -1), .5), ("at", "palmL", 2, .012), ("dir", "palmL", (0, 0, -1), .7), ("at", "buttockL", 2, .014), ("at", "buttockR", 2, .014)],
     props=lambda c: dict(back=[K.side_wall(c, c.m("backR")[0] - .035, -1, c.m("backR")[1], front=.42)] + wide_steps(c)), tries=4, pitch=9, floor=-.36)
pose("sit_hug_knees", ONE("mei", hands=dict(L="soft", R="soft")), contacts=[("touch", "forearminR", "shinR", .040), ("touch", "palmR", "shinL", .030), ("touch", "palmL", "handbackR", .016), ("bdir", "handdirR", (.9, .3, .1), .6), ("at", "buttockL", 2, .014), ("at", "buttockR", 2, .014)], nocollide=[("farmL", "handR"), ("handL", "farmR"), ("handL", "handR")], pitch=9)
pose("sit_armchair_lounge", ONE("rohan", dsl=dict(facing=50), w=dict(RIGHT_ELBOW=.08, RIGHT_WRIST=.2, RIGHT_HAND=.05, LEFT_SHOULDER=.5, RIGHT_SHOULDER=.5), feet=AIR, hands=dict(L="flat", R="soft"), lean_root=.9), contacts=[("touch", "palmR", "hairbackR", .022, 1.3), ("face", "palmR", "hairbackR", .5), ("ge", "templeR", "elbowR", (1, 0, 0), .06, "w"), ("ge", "elbowR", "shoulderR", (0, 0, 1), .08, "w"), ("touch", "palmL", "belly", .022), ("face", "palmL", "belly", .5)],
     camh=.75, tries=4, props=lambda c: dict(front=armchair(c)), pitch=9)
pose("sit_chair_backwards", ONE("tunde", cloth=dict(bottom=dict(ease=.97, smooth=.30, fold=.0)), hands=dict(L="relaxed", R="relaxed"), depth=dict(uarmL=-.65, uarmR=-.65, farmL=(-.1, .6), farmR=(-.1, .6))), contacts=[("sameaxis", "forearmL", "forearmR", 2, .055), ("sameaxis", "forearmL", "forearmR", 1, 0.0), ("ge", "forearmL", "chest", (0, 1, 0), .15), ("ge", "forearmR", "chest", (0, 1, 0), .15)],
     nocollide=[("farmL", "farmR"), ("handL", "farmR"), ("handR", "farmL"), ("handR", "handL")], props=lambda c: dict(front=back_chair(c)), **SIT)
pose("sit_ankle_on_knee", ONE("rohan", feet=dict(L="air", R="flat"), hands=dict(L="soft", R="relaxed"), limit=dict(hpL_y=(-28, 85), hpL_t=(-85, 45))), contacts=[("touch", "ankleL", "kneetopR", .055), ("touch", "palmL", "shinL", .025, .8)], nocollide=[("shinL", "thighR"), ("footL", "thighR"), ("shinL", "shinR")],
     props=lambda c: dict(front=K.bench(c, 1.5, yaw=6, back=True)), **SIT)
pose("sit_high_perch", ONE("asha", feet=dict(L="free", R="ball"), ground=dict(L=.2), hands=dict(L="soft", R="grip")), contacts=[("touch", "palmL", "kneetopL", .022), ("sameaxis", "palmR", "buttockR", 2, .0)], props=lambda c: dict(front=K.stool(c, rung=c.m("ballL")[2] - .012)), **SIT)


def steps_for(c):
    z = K.seat_z(c); y = c.yaw(); rot = K.Rz(y); f = c.fwd(); hipc = (c.joint("thighL") + c.joint("thighR")) / 2; w = 1.9
    base = hipc + f * .17; o = []
    k = lambda front, h, d: K.box(c, [*(front - f * d / 2)[:2], h / 2], (w, d, h), rot, K.PALE, .012, .8)
    foot = c.m("toeR"); fr = base.copy(); fr = base + f * max(0, min((foot - base) @ f + .03, min(c.m('heelL') @ f, c.m('calfL') @ f) - base @ f - .025))
    o.append(k(fr, .17, 1.0)); o.append(k(base, z, .8)); return o


def wide_steps(c):
    b = c.m("buttockR"); y = min(c.m("ballR")[1], c.m("heelR")[1], c.m("heelL")[1]) - .16
    return [K.box(c, (b[0] + 1.0, y + 1.5, -.09), (6, 3.0, .18), np.eye(3), K.PALE, .012, .8), K.box(c, (b[0] + 1.0, y + 1.2, -.27), (6, 3.0, .18), np.eye(3), K.PALE, .012, .8)]


def armchair(c):
    hipc = (c.joint("thighL") + c.joint("thighR")) / 2; z = min(c.m("buttockL")[2], c.m("buttockR")[2]) - .02; col = K.TEAL; x = hipc[0]; y = hipc[1] + .05; kx = max(c.m("kneebackR")[0], c.m("kneebackL")[0]); bx = c.m("backR")[0]
    kz = min(c.m("kneebackR")[2], c.m("kneebackL")[2]); lo, hi = bx - .10, kx - .05; mid = (lo + hi) / 2; w = hi - lo
    o = [K.box(c, (mid, y, z / 2 + .02), (w, .72, z - .06), np.eye(3), col, .04, .9), K.box(c, (mid, y - .01, z - .045), (w - .02, .70, .10), np.eye(3), tuple(np.array(col) * 1.25), .04, .9)]
    arm_h = kz - .03; o.append(K.box(c, (hi - .02, y, arm_h / 2), (.17, .78, arm_h), np.eye(3), col, .05, .9))
    lh = max(z + .20, c.m("lowbackR")[2] - .02); o.append(K.box(c, (lo + .0, y, lh / 2), (.17, .78, lh), np.eye(3), col, .05, .9))
    o.append(K.box(c, (mid, y + .40, (z + .52) / 2), (w + .16, .16, z + .52), np.eye(3), col, .05, .9)); return o


def back_chair(c):
    z = K.seat_z(c); y = c.yaw(); rot = K.Rz(y); f = c.fwd(); hipc = (c.joint("thighL") + c.joint("thighR")) / 2; fa = (c.joint("farmL") + c.joint("farmR") + c.joint("handL") + c.joint("handR")) / 4
    top = min(c.joint("farmL")[2], c.joint("handL")[2], c.joint("farmR")[2], c.joint("handR")[2]) - .045; d = (fa - hipc) @ f; ctr = hipc + f * (d / 2 + .0); ctr[2] = 0; depth = d + .10
    o = [K.box(c, ctr + f * .02 + [0, 0, z - .018], (.32, depth - .04, .036), rot, K.WOOD, .014)] + K.legs(c, ctr, .14, depth * .42, z - .03, rot)
    p = hipc + f * d; L = c.left()
    for x in (-.128, .128): o.append(K.tube(c, [[*(p + L * x)[:2], z - .02], [*(p + L * x)[:2], top]], .013))
    o.append(K.box(c, [*p[:2], top - .055], (.32, .024, .12), rot, K.WOOD, .010))
    for x in (-.064, 0, .064): o.append(K.tube(c, [[*(p + L * x)[:2], z - .01], [*(p + L * x)[:2], top - .08]], .007))
    return o


# ---------------------------------------------------------------- leaning
def wall_behind(c, extra=0.0, mk=("backL", "backR")):
    f = c.fwd(); d = c.sup(f, bones=("spine1", "spine2", "chest", "uarmL", "uarmR", "uarmTL", "uarmTR", "farmL", "farmR", "farmTL", "farmTR")) - .003 - extra; return [K.slab(c, f * d, f)]


pose("lean_shoulder_wall", ONE("tunde", hands=dict(R="soft", L="flat"), feet=dict(L="ball", R="flat")), contacts=crossed("L") + [("ge", "elbowR", "shouldersideR", (1, 0, 0), .035, "w"), ("ge", "hipR", "shouldersideR", (1, 0, 0), .01, "w")], props=lambda c: dict(back=[K.side_wall(c, c.sup((1, 0, 0)) + .004, -1, c.m("shouldersideR")[1])]))
pose("lean_foot_on_wall", ONE("rohan", feet=dict(L="flat", R="air"), hands=dict(L="flat"), depth=dict(thighR=(-.55, .4), shinR=(.75, .8)), w=dict(RIGHT_FOOT=.1)), contacts=pocket("L") + [("ydir", "ballR", "backR", (0, 1, 0), .0, 1.0), ("ydir", "heelR", "backR", (0, 1, 0), .0, .8), ("bdir", "ballR", (0, -1, 0), 1.0), ("ge", "elbowR", "backR", (0, 1, 0), .0), ("ge", "handbackR", "backR", (0, 1, 0), .02)], nocollide=pk("L"), props=lambda c: dict(back=wall_behind(c)))
pose("lean_hand_on_wall", ONE("asha", hands=dict(L="open", R="flat")), contacts=[("dir", "palmL", (1, 0, 0), 1.2), ("dir", "handdirL", (0, 0, 1), .5)] + pocket("R"), nocollide=pk("R"), props=lambda c: dict(back=[K.side_wall(c, c.m("palmL")[0] + .004, 1, c.m("palmL")[1], front=.30)]))
pose("lean_railing_forward", ONE("mei", feet=dict(L="flat", R="toes"), hands=dict(L="relaxed", R="relaxed")), contacts=[("sameaxis", "forearmL", "forearmR", 2, 0.0), ("ydir", "forearmL", "forearmR", (0, 1, 0), 0.0)],
     props=lambda c: dict(front=K.rail(c, (c.m("forearmL") + c.m("forearmR")) / 2 + c.fwd() * .03, c.left(), min(c.m("forearmL")[2], c.m("forearmR")[2]) - .062, 3.0)))
pose("lean_crossed_legs", ONE("rohan", feet=dict(L="flat", R="ball"), hands=dict(L="flat", R="flat")), contacts=pocket("L") + pocket("R") + [("front", "ankleR", "ankleL", .10), ("ge", "elbowR", "backR", (0, 1, 0), .02), ("ge", "elbowL", "backL", (0, 1, 0), .02)], nocollide=pk("L", "R"), props=lambda c: dict(back=wall_behind(c)))
pose("lean_door_frame", ONE("mei", hands=dict(R="open", L="hip"), feet=dict(L="flat", R="ball")), contacts=hip("L") + [("dir", "palmR", (-1, 0, 0), 1.0)],
     props=lambda c: dict(back=door(c)))
pose("lean_pole_swing", ONE("asha", hands=dict(R="grip", L="open"), feet=dict(L="air", R="flat")), contacts=[("dir", "palmR", (-.6, -.6, 0), .5)], props=lambda c: dict(front=[pole(c)]))
pose("lean_table_edge", ONE("tunde", hands=dict(L="grip", R="grip"), feet=dict(L="heel", R="heel")), contacts=[("sameaxis", "palmL", "palmR", 2, 0.0), ("ydir", "palmL", "buttockL", (0, 1, 0), -.02), ("ydir", "palmR", "buttockR", (0, 1, 0), -.02)],
     props=lambda c: dict(front=table_behind(c)))
pose("lean_railing_back", ONE("rohan", hands=dict(L="relaxed", R="relaxed"), depth=dict(uarmL=(.45, .8), uarmR=(.45, .8), farmL=(-.25, .5), farmR=(-.25, .5)), feet=dict(L="flat", R="flat")), contacts=[("sameaxis", "elbowL", "elbowR", 2, 0.0, 1.0)],
     props=lambda c: dict(front=K.rail(c, (c.joint("farmL") + c.joint("farmR")) / 2 - c.fwd() * .01, c.left(), min(c.joint("farmL")[2], c.joint("farmR")[2]) - .062, 3.2)))


def door(c):
    x = c.sup((1, 0, 0), bones=("handR",) + tuple(f"f{i}{j}R" for i in range(1, 6) for j in (1, 2, 3)), cloth=False) - .001; y = c.m("palmR")[1]; col = (.86, .82, .76); wall = (.70, .60, .50); w = 1.02; o = []
    o.append(K.box(c, (x - .045, y, 1.25), (.09, .16, 2.5), np.eye(3), col, .008)); o.append(K.box(c, (x + w + .045, y, 1.25), (.09, .16, 2.5), np.eye(3), col, .008))
    o.append(K.box(c, (x - .09 - 1.5, y + .02, 1.5), (3.0, .10, 3.0), np.eye(3), wall, .002, .9)); o.append(K.box(c, (x + w + .09 + 1.5, y + .02, 1.5), (3.0, .10, 3.0), np.eye(3), wall, .002, .9)); return o


def pole(c):
    p, f, n, a = K.hand_frame(c, "R"); q = p + n * .022 + f * .012; return K.tube(c, [[q[0], q[1], 3.6], [q[0], q[1], 0.0]], .021, K.METAL)


def table_behind(c):
    z = min(c.m("palmL")[2], c.m("palmR")[2]) - .012; f = c.fwd(); e = max(c.m("buttockL") @ f, c.m("buttockR") @ f) - .02; ctr = (c.joint("thighL") + c.joint("thighR")) / 2; ctr = ctr - f * (ctr @ f) + f * (e - .30); return K.table(c, z, ctr, (1.5, .62), c.yaw())


# ---------------------------------------------------------------- walking
pose("walk_toward_camera", ONE("asha", feet=dict(L="flat", R="toes"), w=dict(RIGHT_WRIST=.12, RIGHT_HAND=.03), depth=dict(thighL=(-.30, .6), thighR=(.18, .4), shinR=(.6, .5), farmR=(-.90, 2)), hands=dict(R="loosefist")), contacts=[("ydir", "palmR", "hipR", (1, 0, 0), .0), ("ydir", "palmR", "hipR", (0, 1, 0), .22), ("bdir", "handdirR", (.15, .95, .05), .8), ("bdir", "palmR", (.9, -.1, -.3), .4)])
pose("walk_across", ONE("rohan", feet=dict(L="toes", R="heel")))
pose("walk_look_back", ONE("mei", feet=dict(L="flat", R="toes"), depth=dict(shinR=(-.6, .5), thighR=(-.1, .4), thighL=(.25, .4))))
pose("walk_kerb_step", ONE("tunde", feet=dict(L="flat", R="ball"), ground=dict(L=.13), depth=dict(thighR=(-.25, .5), shinR=(.0, .4))), contacts=[("front", "heelR", "toeL", .02)], props=lambda c: dict(front=[], back=[K.box(c, (0, max(c.m("toeL")[1] - .015, c.m("heelR")[1] + .035) + 1.5, .065), (7, 3.0, .13), np.eye(3), K.PALE, .014, .85)]))
pose("walk_skip", ONE("asha_bun", feet=dict(L="air", R="toes"), hands=dict(R="open")))
pose("walk_hat_hold", ONE("mei", hat=True, feet=dict(L="toes", R="heel"), hands=dict(L=HAT_HAND)), contacts=[("touch", "fingersL", "top", .150), ("dir", "palmL", (.15, -.1, -1), .8)], nocollide=[("handL", "head")], props=lambda c: dict(front=K.hat(c)))
pose("walk_pockets", ONE("tunde", feet=dict(L="flat", R="toes"), hands=dict(L="flat", R="flat"), depth=dict(thighL=(-.25, .5), shinR=(.35, .5))), contacts=pocket("L") + pocket("R"), nocollide=pk("L", "R"))
pose("walk_twirl", ONE("mei", feet=dict(L="air", R="flat"), hands=dict(L="open", R="open")))
pose("walk_coffee_run", ONE("asha", w=dict(LEFT_WRIST=.12, LEFT_HAND=.03), depth=dict(farmL=(-.70, 2)), feet=dict(L="toes", R="heel"), hands=dict(L="loosefist", R="grip")), contacts=[("ydir", "palmL", "hipL", (1, 0, 0), .02), ("ydir", "palmL", "hipL", (0, 1, 0), .16), ("bdir", "handdirL", (-.15, .85, -.45), .8), ("bdir", "palmL", (-.9, -.1, -.3), .4), ("bdir", "palmR", (.9, .2, .1), .7), ("bdir", "handdirR", (.55, .8, .15), .5)], props=lambda c: dict(front=held_cup(c, "R")))
pose("walk_jacket_shoulder", ONE("rohan", feet=dict(L="flat", R="toes"), hands=dict(R="loosefist", L="flat"), depth=dict(thighL=(-.25, .5), shinR=(.4, .5))), contacts=pocket("L") + [("touch", "fingersR", "shoulderR", .055)], nocollide=pk("L"), props=lambda c: dict(front=K.jacket_drape(c, "R")))


def held_cup(c, s, i=0, big=1.0):
    p, f, n, a = K.hand_frame(c, s, i); q = p + n * .036 + f * .022; up = a * .35 + np.array([0, 0, .9]); return K.cup(c, q + up / np.linalg.norm(up) * .012, up / np.linalg.norm(up))


# ---------------------------------------------------------------- floor
from solve import Ry, Rx, Rz
pose("floor_street_squat", ONE("tunde", hands=dict(L="relaxed", R="relaxed"), limit=dict(hpL_y=(-28, 75), hpR_y=(-28, 75))), contacts=[("touch", "forearminL", "kneeL", .035), ("touch", "forearminR", "kneeR", .035)], nocollide=[("handL", "handR")], pitch=7)
pose("floor_low_crouch", ONE("asha_bun", w=dict(LEFT_ANKLE=.4, RIGHT_ANKLE=.4, LEFT_FOOT=.15, RIGHT_FOOT=.15), feet=dict(L="toes", R="toes"), limit=dict(knL=(1, 158), knR=(1, 158), toL=(-65, 12), toR=(-65, 12), anL=(-45, 48), anR=(-45, 48))), contacts=[("at", "heelR", 2, .115), ("at", "heelL", 2, .115), ("at", "buttockR", 2, .15), ("at", "buttockL", 2, .15), ("ge", "toeR", "heelR", (0, 1, 0), .14), ("ge", "toeL", "heelL", (0, 1, 0), .14), ("touch", "forearminR", "kneeR", .032), ("touch", "forearminL", "kneeL", .032)], pitch=7)
pose("floor_one_knee", ONE("rohan", feet=dict(L="toes", R="flat"), limit=dict(toL=(-75, 12), anL=(-40, 40))), contacts=[("at", "shintopL", 2, .012), ("touch", "forearminR", "kneetopR", .032)], pitch=8)
pose("floor_cross_legged", ONE("mei", feet=dict(L="free", R="free"), hands=dict(L="soft", R="soft"), limit=dict(hpL_y=(-28, 80), hpR_y=(-28, 80), hpL_t=(-85, 45), hpR_t=(-85, 45), aiL=(-35, 35), aiR=(-35, 35)), prior=dict(hpL_t=(-40, 20), hpR_t=(-40, 20)), depth=dict(shinL=(-.1, .4), shinR=(-.1, .4))),
     contacts=[("at", "buttockL", 2, .014), ("at", "buttockR", 2, .014), ("at", "ankleL", 2, .055), ("at", "ankleR", 2, .055), ("touch", "palmL", "kneetopL", .022), ("touch", "palmR", "kneetopR", .022), ("front", "ankleR", "ankleL", .09)],
     nocollide=[("shinL", "shinR"), ("footL", "thighR"), ("footR", "thighL"), ("footL", "shinR"), ("footR", "shinL")], pitch=14)
pose("floor_side_lie", ONE("tunde", root=Ry(78), feet=dict(L="free", R="free"), hands=dict(L="soft", R="soft"), prior=dict(sy=(25, 14)), limit=dict(hy=(-60, 60), sy=(-55, 55))),
     contacts=[("at", "elbowtipL", 2, .010), ("at", "hipL", 2, .012), ("touch", "palmL", "templeL", .018), ("face", "palmL", "templeL", .4), ("touch", "palmR", "hipR", .025), ("at", "ankleL", 2, .045), ("at", "kneesideL", 2, .0), ("at", "ballR", 2, 0.0, .8), ("at", "heelR", 2, 0.0, .8)], pitch=12)
pose("floor_feet_up", ONE("mei", root=Ry(80) @ Rz(90), feet=AIR, hands=dict(L="cup", R="cup"), prior=dict(sx=(-26, 10), rx=(0, 12)), limit=dict(sx=(-60, 75), hx=(-75, 45)), above=("kneeL", "kneeR", "belly")),
     contacts=[("at", "elbowtipL", 2, .022), ("at", "elbowtipR", 2, .022), ("at", "kneeL", 2, .016), ("at", "kneeR", 2, .016), ("at", "belly", 2, .015, .5), ("touch", "palmL", "jawL", .015), ("touch", "palmR", "jawR", .015)], pitch=10)
pose("floor_lean_back", ONE("rohan", feet=dict(L="heel", R="flat"), hands=dict(L="open", R="open"), lean_root=.9), contacts=[("at", "palmL", 2, .008), ("at", "palmR", 2, .008), ("dir", "palmL", (0, 0, -1), 1), ("dir", "palmR", (0, 0, -1), 1), ("at", "buttockL", 2, .014), ("at", "buttockR", 2, .014)], pitch=10)
pose("floor_overhead_lie", ONE("asha", feet=AIR, hands=dict(L="soft", R="open")), contacts=[("touch", "palmL", "top", .03, .7), ("sameaxis", "buttockL", "backL", 1, 0.0, .5), ("sameaxis", "heelL", "buttockL", 1, -.02, .5), ("sameaxis", "heelR", "buttockR", 1, -.02, .5), ("sameaxis", "elbowL", "backL", 1, -.02, .5), ("sameaxis", "handbackR", "backR", 1, -.01, .5)], pitch=0, overhead=True, props=lambda c: dict(back=blanket(c)))
pose("floor_sit_on_heels", ONE("mei", feet=dict(L="free", R="free"), hands=dict(L="soft", R="soft"), limit=dict(anL=(-28, 75), anR=(-28, 75), knL=(1, 162), knR=(1, 162))), contacts=[("at", "shintopL", 2, .012), ("at", "shintopR", 2, .012), ("at", "ballL", 2, .06), ("at", "ballR", 2, .06), ("bdir", "ballL", (0, -.35, .95), .7), ("bdir", "ballR", (0, -.35, .95), .7), ("touch", "palmL", "thighL", .022), ("touch", "palmR", "thighR", .022)], pitch=9)

def blanket(c):
    """a fringed rug on floorboards, seen from straight above, with a mug beside it"""
    y = c.floor_y; H, W = c.S.H, c.S.H * c.S.aspect; z = c.camh; rw, rh = W * .80, H * .90; rng = np.random.default_rng(4); o = [K.box(c, (0, y - .002, z), (rw, .016, rh), np.eye(3), (.42, .50, .44), .008, .95)]
    for k in (-1, 1):
        for d, w, col in ((.435, .030, (.80, .76, .66)), (.405, .010, (.80, .76, .66)), (.385, .010, (.62, .30, .18))): o.append(K.box(c, (0, y - .0035, z + k * H * d), (rw + .002, .016, w), np.eye(3), col, .004, .95))
        for x in np.arange(-rw / 2 + .012, rw / 2, .022): o.append(K.tube(c, [[x, y - .001, z + k * (rh / 2 - .004)], [x + rng.normal(0, .004), y + .001, z + k * (rh / 2 + .042 + rng.normal(0, .004))]], [.0045, .0030], (.80, .76, .66), .95, 0, 8))
    b = .150
    for i in range(-6, 7):      # boards run up the picture, each with its own tone and joints
        t = .92 + .16 * rng.random(); cut = z + (rng.random() - .5) * H
        for lo, hi in ((z - H, cut - .001), (cut + .001, z + H)): u = t * (.97 + .06 * rng.random()); o.append(K.box(c, (i * b, y + .0095, (lo + hi) / 2), (b - .003, .007, hi - lo), np.eye(3), (.42 * u, .26 * u, .14 * u), .0012, .6))
    p = np.array([-W * .455, y + .006, z + H * .10]); o += K.mug(c, p + [0, -.046, 0], (0, -1, 0)); o.append(K.lathe(c, p + np.array([0, -.079, 0]), (0, -1, 0), [(0, 0), (.036, 0), (.036, .001), (0, .001)], (.09, .04, .02), .2)); return o


# ---------------------------------------------------------------- portraits (legs are out of frame)
P_ = dict(pitch=3)
pose("port_chin_rest", ONE("tunde_shirt", w=dict(LEFT_WRIST=.45, LEFT_HAND=.1), hands=dict(L="loosefist", R="soft")), contacts=[("touch", "knucklesL", "underchin", .006, 1.8), ("touch", "elbowtipL", "handbackR", .012), ("bdir", "palmL", (-.5, -.75, 0), .4), ("touch", "forearmR", "belly", .085, .5)], nocollide=[("handR", "uarmL"), ("handR", "farmL")], **P_)
pose("port_face_frame", ONE("asha_bun", hair="back", w=dict(LEFT_WRIST=.5, LEFT_HAND=.15, RIGHT_WRIST=.5, RIGHT_HAND=.15), hands=dict(L="soft", R="soft")), contacts=[("touch", "palmL", "jawL", .015, 1.3), ("touch", "palmR", "jawR", .015, 1.3), ("face", "palmL", "jawsideL", .8), ("face", "palmR", "jawsideR", .8), ("bdir", "handdirL", (.42, -.15, 1), 1.1), ("bdir", "handdirR", (-.15, -.15, 1), .9)], **P_)
pose("port_hand_in_hair", ONE("rohan", hands=dict(L="soft")), contacts=[("touch", "fingersL", "crownL", .022), ("face", "palmL", "crownL", .5)], **P_)
pose("port_over_shoulder", ONE("mei", head_yaw_add=-16, look="cam"), **P_)
pose("port_arms_crossed_smile", ONE("tunde", hands=dict(R="soft", L="flat")), contacts=crossed("R"), tries=2, **P_)
pose("port_chin_on_hand", ONE("asha_bun", w=dict(LEFT_WRIST=.25, LEFT_HAND=.05), hands=dict(L="loosefist", R="flat"), depth=dict(farmL=(.05, .3))), contacts=[("touch", "knucklesL", "underchin", .006, 1.8), ("bdir", "palmL", (-.5, -.75, 0), .4), ("sameaxis", "elbowtipL", "elbowtipR", 2, 0.0), ("sameaxis", "elbowtipR", "palmR", 2, 0.0), ("dir", "palmR", (0, 0, -1), .8)],
     props=lambda c: dict(front=K.table(c, min(c.m("elbowtipL")[2], c.m("elbowtipR")[2]) - .008, (.05, c.m("palmR")[1] - .02, 0), (1.7, .62), 0, leg=False) + [K.box(c, (.05, c.m("palmR")[1] + .10, min(c.m("elbowtipL")[2], c.m("elbowtipR")[2]) - .55), (1.60, .30, 1.0), np.eye(3), (.62, .55, .47), .01)] + K.mug(c, (c.m("palmR")[0] + .20, c.m("palmR")[1] + .02, c.m("elbowtipR")[2] + .040))), pitch=7)
pose("port_dreamy_gaze", ONE("mei", hands=dict(L="cup", R="cup")), contacts=[("touch", "palmL", "palmR", .085), ("face", "palmL", "palmR", .8), ("sameaxis", "palmL", "palmR", 2, .012)], nocollide=[("handL", "handR")], props=lambda c: dict(front=two_hand_mug(c)), **P_)
pose("port_collar_adjust", ONE("rohan", w=dict(LEFT_WRIST=.4, LEFT_HAND=.05), hands=dict(L="pinch", R="flat")), contacts=[("touch", "pinchL", "collartipL", .020, 1.5), ("bdir", "palmL", (-.35, -1, .1), .5)] + pocket("R"), nocollide=pk("R"), **P_)
pose("port_shoulder_touch", ONE("asha_bun", hair="back", hands=dict(R="soft")), contacts=[("touch", "palmR", "shoulderL", .022), ("face", "palmR", "shoulderL", .5)], **P_)


def two_hand_mug(c):
    p = (c.m("palmL") + c.m("palmR")) / 2 + (c.n("handdirL") + c.n("handdirR")) * .012; return K.mug(c, p + np.array([0, 0, .008]))


# ---------------------------------------------------------------- selfies
SA = dict(uarmR=(-.86, .8), farmR=(-.89, .8))
pose("selfie_classic", ONE("rohan", depth=SA, hands=dict(R="phone")), **P_)
pose("selfie_peace", ONE("asha", depth=dict(SA, farmL=(-.1, .5)), hands=dict(L="peace", R="phone")), contacts=[("dir", "palmL", (0, -1, .1), .9)], **P_)
pose("selfie_high_angle", ONE("mei", depth=SA, hands=dict(R="phone", L="hip")), contacts=hip("L") + [("dir", "palmR", (.75, .5, 0), .5)], pitch=8, props=lambda c: dict(front=high_phone(c)))
pose("selfie_hand_on_cheek", ONE("asha_shirt", depth=SA, hands=dict(L="flat", R="phone")), contacts=[("touch", "palmL", "jawL", .014), ("face", "palmL", "jawL", .6)], **P_)
pose("selfie_mirror", ONE("asha", w=dict(LEFT_HAND=.1, LEFT_WRIST=.5), hands=dict(L="phone", R="hip")), contacts=hip("R") + [("dir", "palmL", (-.45, .85, 0), .8), ("dir", "handdirL", (-.35, 0, .95), .5), ("touch", "palmL", "chest", .20, .35)], props=lambda c: dict(front=held_phone(c, "L")))
pose("selfie_mirror_two_hands", ONE("mei", tries=2, limit=dict(shL_x=(-120, 5), shR_x=(-120, 5)), depth=dict(farmL=(-.45, .8), farmR=(-.45, .8)), hands=dict(L="phone", R="phone")), contacts=[("touch", "palmL", "chest", .19, .4), ("touch", "palmL", "palmR", .075), ("dir", "palmL", (-.75, .65, 0), .6), ("dir", "palmR", (.75, .65, 0), .6)], nocollide=[("handL", "handR")], props=lambda c: dict(front=held_phone(c, "LR")))
pose("selfie_look_up", ONE("asha_bun", depth=SA, hands=dict(L="soft", R="phone")), contacts=[("touch", "fingersL", "collarL", .018), ("face", "palmL", "collarL", .4)], **P_)
pose("selfie_lean_in", ONE("tunde", depth=SA, hands=dict(L="hip", R="phone")), contacts=hip("L"), **P_)


def held_phone(c, s):
    if s == "LR":
        p = (c.m("palmL") + c.m("palmR")) / 2; return K.phone(c, p + np.array([0, -.004, .012]), (0, .12, 1), (0, -1, .1))
    q, f, n, a = K.hand_frame(c, s); return K.phone(c, q + n * .014 + f * .030 + np.array([0, 0, .012]), (0, .1, 1), (0, -1, .1))


def high_phone(c):
    q, f, n, a = K.hand_frame(c, "R"); return K.phone(c, q + n * .020 + f * .040 + np.array([0, 0, .03]), (.25, .35, 1), (-.25, -1, .25))


# ---------------------------------------------------------------- professional
pose("pro_headshot", ONE("tunde_shirt"), **P_)
pose("pro_arms_crossed", ONE("rohan", hands=dict(L="soft", R="flat")), contacts=crossed("L"), tries=3)
pose("pro_blazer_pocket", ONE("tunde_shirt", hands=dict(L="soft", R="flat")), contacts=pocket("R") + [("touch", "palmL", "belly", .026), ("face", "palmL", "belly", .7), ("bdir", "handdirL", (-1, .1, -.12), .8)], nocollide=pk("R"), tries=4)
pose("pro_desk_edge", ONE("mei", w=dict(LEFT_WRIST=.6, LEFT_HAND=.15), feet=dict(L="air", R="flat"), hands=dict(L="soft", R="flat")), contacts=[("touch", "palmL", "thighR", .024), ("face", "palmL", "thighR", .8), ("sameaxis", "palmR", "buttockR", 2, .0), ("ydir", "palmR", "buttockR", (0, 1, 0), .02, .8), ("dir", "palmR", (0, 0, -1), .8)], props=lambda c: dict(front=desk(c)), pitch=7)
pose("pro_open_palm", ONE("rohan", hands=dict(R="open"), depth=dict(farmR=(-.6, .6))), contacts=[("dir", "palmR", (.1, -.25, 1), .9)], pitch=4)
pose("pro_table_lean", ONE("asha_shirt", hands=dict(L="open", R="open"), depth=dict(uarmL=(-.35, .5), uarmR=(-.35, .5), farmL=(-.25, .4), farmR=(-.25, .4))), contacts=[("sameaxis", "palmL", "palmR", 2, 0.0), ("dir", "palmL", (0, 0, -1), 1.2), ("dir", "palmR", (0, 0, -1), 1.2)],
     props=lambda c: dict(front=K.table(c, min(c.m("palmL")[2], c.m("palmR")[2]) - .006, (0, min(c.m("palmL")[1], c.m("palmR")[1]) - .16, 0), (1.9, .80), 0, leg=False) + [K.box(c, (0, min(c.m("palmL")[1], c.m("palmR")[1]) - .05, min(c.m("palmL")[2], c.m("palmR")[2]) - .55), (1.8, .40, 1.0), np.eye(3), (.62, .55, .47), .01)]), pitch=8)
pose("pro_cuff_adjust", ONE("rohan", hands=dict(R="pinch", L="loosefist")), contacts=[("touch", "pinchR", "wristL", .022), ("front", "handR", "x", 0)][:1] + [("bdir", "palmR", (.3, -1, 0), .4)], nocollide=[("handR", "handL"), ("handR", "farmL")])
pose("pro_folder_hold", ONE("asha_shirt", hands=dict(L="flat")), contacts=[("touch", "palmL", "chest", .055), ("face", "palmL", "chest", .8)], props=lambda c: dict(front=folder_at(c)))


def desk(c):
    z = K.seat_z(c); f = c.fwd(); hipc = (c.joint("thighL") + c.joint("thighR")) / 2; e = hipc @ f + .10; ctr = hipc - f * (hipc @ f) + f * (e - .33); return K.table(c, z, ctr, (1.45, .66), c.yaw())


def folder_at(c):
    q, f, n, a = K.hand_frame(c, "L"); t = K.Rz(c.yaw()); return K.folder(c, q + n * .012 + np.array([0, 0, -.045]) + t @ np.array([.02, 0, 0]), t @ np.array([.08, .10, 1.0]), t @ np.array([0, -1.0, .10]))


# ---------------------------------------------------------------- fun
pose("fun_star_jump", ONE("asha", feet=AIR, hands=dict(L="open", R="open")), lift=.22)
pose("fun_tuck_jump", ONE("tunde", feet=AIR, hands=dict(L="open", R="open"), limit=dict(anL=(-28, 65), anR=(-28, 65))), lift=.42)
pose("fun_twirl", ONE("mei", feet=dict(L="air", R="flat"), hands=dict(L="soft", R="open")))
pose("fun_superhero", ONE("rohan", hands=dict(L="fist", R="fist")), contacts=hip("L", fist=True) + hip("R", fist=True))
pose("fun_disco_point", ONE("tunde", hands=dict(L="point", R="hip"), feet=dict(L="flat", R="ball")), contacts=hip("R"))
pose("fun_laugh_bend", ONE("mei", head_pitch_add=5, wind=np.array([-1.8, 0, .35]), hands=dict(R="soft", L="soft"), lean_root=.75), contacts=[("touch", "palmR", "kneetopR", .022), ("touch", "fingersL", "mouth", .02), ("face", "palmL", "mouth", .4)])
pose("fun_high_kick", ONE("asha_bun", feet=dict(L="flat", R="air"), hands=dict(L="open", R="open"), limit=dict(anR=(-28, 60))))
pose("fun_peace_lean", ONE("mei", hands=dict(L="peace", R="peace"), depth=dict(farmL=(-.1, .5))), contacts=[("dir", "palmL", (0, -1, 0), .9), ("dir", "palmR", (0, -1, 0), .9)])
pose("fun_victory", ONE("rohan", feet=dict(L="air", R="flat"), hands=dict(L="fist", R="fist")))

# ---------------------------------------------------------------- couples (person 0 is the taller one)
A2 = lambda a, b, ka=None, kb=None: [dict(who=a, **(ka or {})), dict(who=b, **(kb or {}))]
pose("couple_side_hug", A2("rohan", "asha", dict(hands=dict(R="flat", L="soft")), dict(hands=dict(L="hip", R="soft"))), dep=[.05, -.05],
     contacts=[("touch", "0:palmL", "1:shoulderL", .024), ("touch", "1:palmR", "0:lowbackR", .035, .6), ("front", "0:hipR", "1:palmR", .06), ("front", "0:hipR", "1:forearmR", .05)] + hip("L", 1) + pocket("R", 0), nocollide=pk("R") + [("0uarmL", "1head"), ("0farmL", "1head"), ("0uarmL", "1torso"), ("1farmR", "0torso"), ("1uarmR", "0torso")], press=.03)
pose("couple_forehead_touch", A2("tunde_shut", "mei_shut", dict(hands=dict(L="soft", R="soft")), dict(hands=dict(L="flat", R="flat"))), contacts=[("touch", "0:forehead", "1:forehead", .004), ("touch", "0:palmR", "1:waistR", .028), ("touch", "0:palmL", "1:lowbackL", .028, .6), ("touch", "1:palmL", "0:upperarmR", .026), ("face", "1:palmL", "0:upperarmR", .6), ("bdir", "1:handdirL", (.2, .75, .6), .4), ("touch", "1:palmR", "0:chestsideL", .024, .6)], press=.03, close=.7, pitch=4)
pose("couple_back_hug", A2("rohan", "mei", dict(hands=dict(L="soft", R="soft")), dict(hands=dict(L="soft", R="soft"))), dep=[.14, -.14], tries=4,
     contacts=[("ge", "1:templeR", "0:templeL", (1, 0, 0), .02, "w"), ("front", "1:palmL", "1:hipL", .08), ("front", "1:palmR", "1:hipR", .08), ("front", "0:palmL", "1:hipR", .06), ("front", "0:palmR", "1:hipL", .06), ("touch", "0:palmR", "1:bellysideL", .024), ("touch", "0:palmL", "1:bellysideR", .05), ("touch", "1:palmL", "0:forearmtopL", .022), ("touch", "1:palmR", "0:forearmtopR", .022)], nocollide=[(a, b) for a in ("0handL", "0handR", "0farmL", "0farmR") for b in ("1handL", "1handR", "1farmL", "1farmR")] + [("handL", "handR"), ("farmL", "handR"), ("farmR", "handL"), ("farmL", "farmR")], press=.04)
pose("couple_walk_hands", A2("tunde", "mei", dict(feet=dict(L="toes", R="heel"), hands=dict(L="soft")), dict(feet=dict(L="toes", R="heel"), hands=dict(R="soft"))), contacts=[("touch", "0:palmL", "1:palmR", .025)], nocollide=[("0handL", "1handR")])
pose("couple_piggyback", A2("asha_bun", "rohan", dict(hair="tidy", feet=AIR, hands=dict(L="soft", R="soft"), limit=dict(hpL_y=(-28, 80), hpR_y=(-28, 80))), dict(hands=dict(L="grip", R="grip"), prior=dict(sx=(14, 8), rx=(8, 6)))), dep=[.12, -.12],
     contacts=[("touch", "0:chest", "1:backL", .03, .5), ("touch", "0:palmR", "1:collarL", .03), ("touch", "0:palmL", "1:collarR", .05), ("touch", "0:forearminR", "1:shoulderR", .045, .8), ("touch", "1:palmL", "0:kneebackL", .035), ("touch", "1:palmR", "0:kneebackR", .035)], nocollide=[("handL", "handR"), ("farmL", "farmR"), ("handL", "farmR"), ("handR", "farmL")], press=.03, tries=2)
pose("couple_dip", A2("rohan", "mei", dict(feet=dict(L="ball", R="flat"), hands=dict(L="soft", R="soft"), lean_root=.5), dict(feet=dict(L="toes", R="flat"), hands=dict(L="relaxed", R="soft"), lean_root=.6, prior=dict(sx=(-15, 12)), limit=dict(sx=(-50, 75)))), contacts=[("touch", "0:palmR", "1:backR", .03), ("touch", "0:palmL", "1:lowbackL", .03, .7), ("touch", "1:palmR", "0:shoulderR", .028, .7)], press=.03, close=.5)
pose("couple_hold_hands_facing", A2("tunde", "asha", dict(hands=dict(L="soft", R="soft")), dict(hands=dict(L="soft", R="soft"))), contacts=[("touch", "0:palmL", "1:palmR", .028), ("touch", "0:palmR", "1:palmL", .028)], nocollide=[("0handL", "1handR"), ("0handR", "1handL")])
pose("couple_sit_lean", A2("rohan", "mei", dict(w=LAP_R, hands=dict(L="soft", R="soft")), dict(w=dict(LAP_R, LEFT_WRIST=.6, LEFT_HAND=.15), hands=dict(L="soft", R="soft"))), contacts=[("touch", "0:palmL", "1:shoulderL", .026)] + on_knee("R", 0) + on_knee("R", 1) + [("touch", "1:palmL", "1:thighR", .024), ("face", "1:palmL", "1:thighR", .8), ("sameaxis", "0:buttockL", "1:buttockR", 2, 0.0)], nocollide=[("0uarmL", "1head"), ("0uarmL", "1torso"), ("0farmL", "1torso"), ("1handL", "1handR")], press=.03,
     props=lambda c: dict(front=K.bench(c, 1.35, z=min(K.seat_z(c, 0), K.seat_z(c, 1)), yaw=0, ctr=(c.joint("thighL", 0) + c.joint("thighR", 1)) / 2)), pitch=8, tries=3)
pose("couple_walk_toward", A2("tunde", "mei", dict(feet=dict(L="toes", R="flat"), hands=dict(L="soft"), depth=dict(thighR=(-.25, .5), shinL=(.5, .5))), dict(feet=dict(R="toes", L="flat"), hands=dict(R="soft"), depth=dict(thighL=(-.25, .5), shinR=(.5, .5)))), contacts=[("touch", "0:palmL", "1:palmR", .025)], nocollide=[("0handL", "1handR")])
pose("couple_cheek_kiss", A2("rohan_shut", "asha_bun", dict(hands=dict(L="soft", R="soft"), head_yaw_add=18, w=dict(NOSE=.3, LEFT_EYE=.2, RIGHT_EYE=.2, LEFT_EAR=.2, RIGHT_EAR=.2)), dict(hair="tidy", hands=dict(L="soft", R="soft"))), contacts=[("touch", "0:mouth", "1:cheeksideR", .014, 1.4), ("touch", "0:palmR", "1:waistR", .028), ("touch", "0:palmL", "1:lowbackL", .028, .5), ("touch", "1:palmL", "0:handbackR", .02, .5)], nocollide=[("1handL", "0handR")], press=.03, pitch=4, tries=2)

# ---------------------------------------------------------------- groups
G_ = lambda *f: [dict(who=w, **k) for w, k in f]
pose("group_arms_around", G_(("asha", dict(hands=dict(L="soft", R="flat"))), ("tunde", dict(hands=dict(L="soft", R="soft"))), ("mei", dict(hands=dict(L="hip", R="soft")))), dep=[-.03, .05, -.03],
     contacts=[("touch", "1:palmR", "0:shoulderR", .026), ("touch", "1:palmL", "2:shoulderL", .026)] + pocket("R", 0) + hip("L", 2) + [("touch", "0:palmL", "1:lowbackR", .035, .4), ("touch", "2:palmR", "1:lowbackL", .035, .4)], nocollide=pk("R") + [("0head", "1uarmR"), ("1uarmL", "2head"), ("0torso", "1uarmR"), ("1uarmL", "2torso"), ("0farmL", "1torso"), ("1torso", "2farmR"), ("0uarmL", "1torso"), ("1torso", "2uarmR")], press=.03)
pose("group_v_formation", G_(("mei", dict(hands=dict(L="flat", R="flat"))), ("rohan", dict(hands=dict(R="soft", L="flat"))), ("asha", dict(hands=dict(L="hip")))), dep=[.55, 0, .55], contacts=pocket("L", 0) + pocket("R", 0) + crossed("R", 1) + hip("L", 2), nocollide=pk("L", "R"), base_fig=1)
pose("group_jump", G_(("asha", dict(feet=AIR, hands=dict(L="open", R="open"))), ("tunde", dict(feet=AIR, hands=dict(L="open", R="open"), limit=dict(anL=(-28, 65), anR=(-28, 65)))), ("mei", dict(feet=AIR, hands=dict(L="open", R="open"), limit=dict(anL=(-28, 65), anR=(-28, 65))))), lift=.32)
pose("group_walk_line", G_(("rohan", dict(feet=dict(L="toes", R="flat"), hands=dict(L="flat", R="flat"))), ("asha", dict(feet=dict(L="flat", R="toes"), hands=dict(R="grip"))), ("tunde", dict(feet=dict(L="toes", R="flat"))), ("mei", dict(feet=dict(L="flat", R="toes"), hands=dict(L="flat", R="loosefist")))),
     contacts=pocket("L", 0) + pocket("R", 0) + pocket("L", 3) + [("bdir", "1:palmR", (.9, .2, .1), .7), ("touch", "3:fingersR", "3:shoulderR", .055)], nocollide=pk("L", "R"), props=lambda c: dict(front=held_cup(c, "R", 1) + K.jacket_drape(c, "R", 3, (.10, .13, .20), .72)))
pose("group_sitting_row", G_(("asha", dict(w=dict(LAP_L, **LAP_R), hands=dict(L="soft", R="soft"))), ("rohan", dict(feet=dict(L="air", R="flat"), hands=dict(L="soft", R="flat"), limit=dict(hpL_y=(-28, 85), hpL_t=(-85, 45)))), ("mei", dict(w=dict(LAP_L, **LAP_R), hands=dict(L="soft", R="soft")))),
     contacts=on_knee("L", 0) + on_knee("R", 0) + on_knee("L", 2) + on_knee("R", 2) + [("touch", "1:ankleL", "1:kneetopR", .055), ("touch", "1:palmL", "1:shinL", .03, .5), ("sameaxis", "1:palmR", "1:buttockR", 2, 0.0), ("sameaxis", "0:buttockL", "1:buttockR", 2, 0.0), ("sameaxis", "1:buttockL", "2:buttockR", 2, 0.0)], nocollide=[("shinL", "thighR"), ("footL", "thighR"), ("shinL", "shinR")],
     props=lambda c: dict(front=K.bench(c, 2.3, z=min(K.seat_z(c, k) for k in range(3)), yaw=0, ctr=(c.joint("thighL", 1) + c.joint("thighR", 1)) / 2)), pitch=8)
pose("group_levels", G_(("asha", dict(hands=dict(L="soft", R="soft"))), ("tunde", dict(hands=dict(L="relaxed", R="relaxed"), limit=dict(hpL_y=(-28, 75), hpR_y=(-28, 75)))), ("mei", dict(hands=dict(L="flat", R="flat")))), dep=[.05, -.25, .15],
     contacts=[("touch", "0:palmL", "0:thighL", .024), ("touch", "0:palmR", "0:thighR", .024), ("touch", "1:forearminL", "1:kneeL", .035), ("touch", "1:forearminR", "1:kneeR", .035)] + pocket("L", 2) + pocket("R", 2), nocollide=pk("L", "R"), props=lambda c: dict(front=K.cube_seat(c, 0, (.46, .46), fwd=.02)), pitch=8)
pose("group_back_to_back", G_(("rohan", dict(hands=dict(R="soft", L="flat"))), ("asha", dict(hands=dict(R="soft", L="flat"))), ("tunde", dict(hands=dict(R="soft", L="flat")))), contacts=crossed("R", 0) + crossed("R", 1) + crossed("L", 2), press=.03)

for k in S.values(): k.setdefault("pitch", 6)
