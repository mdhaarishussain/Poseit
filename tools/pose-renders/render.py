"""Blender (bpy, Cycles CPU) stage: materials, light, camera, and the two passes (people with alpha, backdrop)."""
import math, time
import numpy as np
import bpy
from PIL import Image
import hair as hair_mod
from dress import normals
from body import BI

SRGB = lambda c: tuple(c)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"; c = sc.cycles; c.device = "CPU"
    c.use_denoising = True; c.denoiser = "OPENIMAGEDENOISE"; c.denoising_input_passes = "RGB_ALBEDO_NORMAL"; c.denoising_prefilter = "FAST"
    c.max_bounces = 5; c.diffuse_bounces = 3; c.glossy_bounces = 2; c.transmission_bounces = 2; c.transparent_max_bounces = 4
    c.use_adaptive_sampling = True; c.adaptive_threshold = 0.03; c.caustics_reflective = False; c.caustics_refractive = False
    c.sample_clamp_indirect = 3.0
    sc.cycles_curves.shape = "RIBBONS"
    sc.view_settings.view_transform = "Khronos PBR Neutral"
    sc.render.image_settings.file_format = "PNG"; sc.render.image_settings.color_mode = "RGBA"; sc.render.film_transparent = True
    sc.render.threads_mode = "AUTO"
    return sc


def mat(name, color=(.8, .8, .8), rough=.6, spec=.4, attr=None, sss=0, sheen=0, coat=0, bump=None, metal=0, alpha=1):
    m = bpy.data.materials.new(name); m.use_nodes = True; nt = m.node_tree; p = nt.nodes["Principled BSDF"]
    p.inputs["Base Color"].default_value = (*color, 1); p.inputs["Roughness"].default_value = rough; p.inputs["Specular IOR Level"].default_value = spec; p.inputs["Metallic"].default_value = metal
    if sss:
        p.inputs["Subsurface Weight"].default_value = sss; p.inputs["Subsurface Radius"].default_value = (1.0, .35, .2); p.inputs["Subsurface Scale"].default_value = 0.012
    if sheen: p.inputs["Sheen Weight"].default_value = sheen; p.inputs["Sheen Roughness"].default_value = .5
    if coat: p.inputs["Coat Weight"].default_value = coat; p.inputs["Coat Roughness"].default_value = .03
    if attr:
        a = nt.nodes.new("ShaderNodeVertexColor"); a.layer_name = attr; nt.links.new(a.outputs["Color"], p.inputs["Base Color"])
    if bump:
        sc_, st, kind = bump; tc = nt.nodes.new("ShaderNodeTexCoord")
        if kind == "noise":
            t = nt.nodes.new("ShaderNodeTexNoise"); t.inputs["Scale"].default_value = sc_; t.inputs["Detail"].default_value = 3
        else:
            t = nt.nodes.new("ShaderNodeTexWave"); t.inputs["Scale"].default_value = sc_; t.bands_direction = kind
        nt.links.new(tc.outputs["Object"], t.inputs["Vector"])
        b = nt.nodes.new("ShaderNodeBump"); b.inputs["Strength"].default_value = st; b.inputs["Distance"].default_value = .002
        nt.links.new(t.outputs["Fac" if "Fac" in t.outputs else 0], b.inputs["Height"]); nt.links.new(b.outputs["Normal"], p.inputs["Normal"])
    return m


def mesh(name, v, F, material, subsurf=0, thick=0, smooth=True, colors=None, attrs=None, offset=-1):
    me = bpy.data.meshes.new(name); me.from_pydata(np.asarray(v).tolist(), [], [list(map(int, f)) for f in F]); me.update()
    me.polygons.foreach_set("use_smooth", [smooth] * len(me.polygons)); me.materials.append(material)
    if colors is not None:
        a = me.color_attributes.new("Col", "FLOAT_COLOR", "POINT"); a.data.foreach_set("color", np.concatenate([colors, np.ones((len(colors), 1))], 1).astype(np.float32).ravel())
    for k, x in (attrs or {}).items():
        a = me.attributes.new(k, "FLOAT", "POINT"); a.data.foreach_set("value", np.asarray(x, np.float32))
    o = bpy.data.objects.new(name, me); bpy.context.scene.collection.objects.link(o)
    if thick:
        m = o.modifiers.new("t", "SOLIDIFY"); m.thickness = thick; m.offset = offset
    if subsurf:
        m = o.modifiers.new("s", "SUBSURF"); m.levels = m.render_levels = subsurf
    return o


def strands(name, P, R, material):
    n, k = P.shape[:2]; c = bpy.data.hair_curves.new(name); c.add_curves([k] * n)
    c.attributes["position"].data.foreach_set("vector", P.astype(np.float32).ravel())
    a = c.attributes.get("radius") or c.attributes.new("radius", "FLOAT", "POINT"); a.data.foreach_set("value", R.astype(np.float32).ravel())
    r = c.attributes.new("rnd", "FLOAT", "CURVE"); r.data.foreach_set("value", np.random.default_rng(1).random(n).astype(np.float32))
    c.materials.append(material); o = bpy.data.objects.new(name, c); bpy.context.scene.collection.objects.link(o); return o


def hair_mat(name, color):
    m = mat(name, color, rough=.42, spec=.45); nt = m.node_tree; p = nt.nodes["Principled BSDF"]
    a = nt.nodes.new("ShaderNodeAttribute"); a.attribute_name = "rnd"; r = nt.nodes.new("ShaderNodeValToRGB"); e = r.color_ramp.elements
    c = np.array(color); e[0].color = (*(c * .55), 1); e[1].color = (*(c * 2.1 + .006), 1); nt.links.new(a.outputs["Fac"], r.inputs["Fac"]); nt.links.new(r.outputs["Color"], p.inputs["Base Color"])
    return m


def eye_mat(name, iris):
    m = mat(name, (.8, .78, .75), rough=.25, spec=.5, coat=1.0); nt = m.node_tree; p = nt.nodes["Principled BSDF"]
    a = nt.nodes.new("ShaderNodeAttribute"); a.attribute_name = "ang"; d = nt.nodes.new("ShaderNodeMath"); d.operation = "DIVIDE"; d.inputs[1].default_value = 90
    r = nt.nodes.new("ShaderNodeValToRGB"); cr = r.color_ramp; I = np.array(iris)
    stops = [(0, (.004, .004, .004)), (13.5 / 90, (.004, .004, .004)), (15 / 90, tuple(I * .8)), (25 / 90, tuple(I * 1.9 + .01)), (30.5 / 90, tuple(I * .45)), (33.5 / 90, (.62, .58, .55)), (45 / 90, (.80, .77, .74)), (1, (.72, .60, .56))]
    while len(cr.elements) < len(stops): cr.elements.new(0.5)
    for e, (pos, c) in zip(sorted(cr.elements, key=lambda e: e.position), stops): pass
    for i, (pos, c) in enumerate(stops): cr.elements[i].position = pos if i else 0
    for i, (pos, c) in enumerate(stops): cr.elements[i].position = pos; cr.elements[i].color = (*c, 1)
    nt.links.new(a.outputs["Fac"], d.inputs[0]); nt.links.new(d.outputs[0], r.inputs["Fac"]); nt.links.new(r.outputs["Color"], p.inputs["Base Color"])
    return m


def under_hat(P, hp):
    """presses the hair above a hat's brim into the crown (same frame as props.hat)"""
    e = (P.b.eyes["L"] + P.b.eyes["R"]) / 2; base = P.head(np.array([[0, e[1] + .080, e[2] + .056]]))[0]; up = P.head(np.array([[0, .16, 1.0]]))[0] - P.head(np.zeros((1, 3)))[0]; up /= np.linalg.norm(up); s = P.sc * 1.156
    d = hp - base; h = d @ up; r = d - h[..., None] * up; n = np.linalg.norm(r, axis=-1); k = np.clip(h / (.006 * s) + 1.5, 0, 1)      # 0 below the brim, 1 above
    r = r * (1 - k * (1 - np.minimum(1, .080 * s / np.maximum(n, 1e-6))))[..., None]; return base + r + np.minimum(h, .080 * s)[..., None] * up


def add_person(P, look=None, hair_px=80, wind=None, hair=None, style=None, gravity=np.array([0, 0, -1.0]), plane=None):
    """P: person3d.Posed. hair_px: rough head width in pixels, sets strand count and thickness."""
    b, d, sp, n = P.b, P.d, P.b.spec, P.b.name; objs = []; sc = P.sc
    sk, lip = np.array(sp["skin"]), np.array(sp["lip"]); M = d["masks"]
    col = np.repeat(sk[None], 13380, 0); warm = sk * np.array([1.12, .80, .72])
    mix = lambda a, c, w: a * (1 - w[:, None]) + np.asarray(c) * w[:, None]
    col = mix(col, warm, M["blush"] * .55); col = mix(col, warm, M["nose"] * .35); col = mix(col, sk * np.array([.86, .72, .68]), M["lid"] * .35); col = mix(col, lip, M["lips"] * .85)
    H = hair_mod.Head(b, b.F); capm = H.scalp(b.rest[:13380], -0.004) & (b.W[:13380, BI["head"]] + b.W[:13380, BI["neck"]] > .9)
    col[capm] = np.array(sp["hair"]) * 1.2 + (sk * .12 if sp["hairstyle"] in ("crop",) else 0)
    skinF = [f for f in d["skinF"] if not any(P.hidden[i] for i in f)]; used = np.unique([i for f in skinF for i in f]); rm = -np.ones(13380, int); rm[used] = np.arange(len(used))
    objs.append(mesh(n + "_skin", P.skin[used], [[rm[i] for i in f] for f in skinF], mat(n + "_skin", rough=.52, spec=.38, attr="Col", sss=.35), subsurf=1, colors=col[used]))
    cl = lambda k, c, **kw: mat(n + k, c, rough=.88, spec=.18, sheen=.12, **kw)
    kn = sp["top"] == "knit"
    objs.append(mesh(n + "_bottom", P.cloth["bottom"], d["bottom"]["F"], cl("_b", sp["bottom_color"], bump=(260, .12, "noise")), subsurf=1, thick=.0025 * sc))
    objs.append(mesh(n + "_top", P.cloth["top"], d["top"]["F"], cl("_t", sp["top_color"], bump=(220, .22, "noise") if kn else (320, .10, "noise")), subsurf=1, thick=(.0045 if kn else .003) * sc))
    tc, bc = np.array(sp["top_color"]), np.array(sp["bottom_color"]); trim = dict(top=mat(n + "_tt", tuple(tc * .86), rough=.9, spec=.15), bottom=mat(n + "_bt", tuple(bc * .82), rough=.9, spec=.15), topline=mat(n + "_tl", tuple(tc * .60), rough=.9, spec=.1), bottomline=mat(n + "_bl", tuple(bc * .55), rough=.9, spec=.1), button=mat(n + "_bu", tuple(sp.get("button", (.75, .70, .62))), rough=.35, spec=.5), lace=mat(n + "_la", tuple(np.array(sp["shoe_color"]) * .72 + .03), rough=.8))
    for k, v, F in P.trims(): objs.append(mesh(n + "_trim", v, F, trim[k]))
    mu, ms = mat(n + "_shoe", sp["shoe_color"], rough=.55, spec=.35), mat(n + "_sole", (.88, .87, .84), rough=.6)
    for k, v, F in P.shoes: objs.append(mesh(n + "_" + k, v, F, mu if k == "upper" else ms, subsurf=1))
    em = eye_mat(n + "_eye", sp["iris"])
    for v, F, ang in P.eyes(look): objs.append(mesh(n + "_eye", v, F, em, attrs=dict(ang=ang)))
    dark = mat(n + "_lash", (.012, .008, .007), rough=.7)
    for v, F in P.lashes(): objs.append(mesh(n + "_lash", v, F, dark))
    hm = hair_mat(n + "_hair", sp["hair"]); bp, br = P.brows(); objs.append(strands(n + "_brow", bp, br, hm))
    sty = style or sp["hairstyle"]; bv, bn = P.covered()
    base = {"crop": 15000, "short_quiff": 17000, "bob": 14000, "bun": 14000, "fan": 20000, "long_wavy": 16000}[sty]; k = float(np.clip(hair_px / 90, .75, 2.0)); cnt = int(base * k)
    hp, hr = hair_mod.grow(b, b.F, sty, P.head, bv, bn, cnt, wind=wind, detail=1.35 / k ** .8, gravity=gravity, fall=hair, plane=plane)
    if P.fig.spec.get("hat"): hp = under_hat(P, hp)
    objs.append(strands(n + "_hair", hp, hr, hm))
    for o in objs: o["person"] = 1
    return objs


def camera(cam, camh, res_short=720):
    c = bpy.data.cameras.new("cam"); o = bpy.data.objects.new("cam", c); s = bpy.context.scene; s.collection.objects.link(o); s.camera = o
    pos = np.array([0, 0, camh]) - cam.fwd * cam.D; o.location = pos; o.rotation_euler = (math.pi / 2 - cam.pitch * math.pi / 180, 0, 0)
    c.sensor_fit = "VERTICAL"; c.sensor_height = 24; c.lens = 24 * cam.D / cam.H; c.clip_end = 100
    a = cam.aspect; w, h = (res_short, round(res_short / a)) if a <= 1 else (round(res_short * a), res_short)
    s.render.resolution_x, s.render.resolution_y = int(w), int(h); s.render.resolution_percentage = 100
    return o


def area(name, loc, target, size, energy, color=(1, 1, 1)):
    l = bpy.data.lights.new(name, "AREA"); l.shape = "DISK"; l.size = size; l.energy = energy; l.color = color
    o = bpy.data.objects.new(name, l); bpy.context.scene.collection.objects.link(o); o.location = loc
    d = np.asarray(target, float) - np.asarray(loc, float); from mathutils import Vector
    o.rotation_euler = Vector(d).to_track_quat("-Z", "Y").to_euler(); return o


def studio(cam, camh, center, tint=(.80, .74, .67), floor_z=0.0, overhead=None):
    """soft warm studio; returns the backdrop object (floor curving up into a wall)."""
    s = bpy.context.scene; H = cam.H; cx, cy, cz = center
    w = bpy.data.worlds.new("w"); s.world = w; w.use_nodes = True; bg = w.node_tree.nodes["Background"]; bg.inputs[0].default_value = (.93, .95, 1, 1); bg.inputs[1].default_value = .42
    k = (H / 2.0) ** 2
    if overhead is not None: area("key", (cx - .9 * H, cy - 2.6 * H, cz + 1.0 * H), center, 1.9 * H, 260 * k, (1, .955, .90))
    else: area("key", (cx - 1.7 * H, cy - 2.0 * H, cz + 1.55 * H), center, 1.5 * H, 245 * k, (1, .955, .90))
    area("fill", (cx + 2.2 * H, cy - 1.7 * H, cz + .35 * H), center, 2.2 * H, 70 * k, (.90, .95, 1))
    area("rim", (cx + 1.2 * H, cy + 1.9 * H, cz + 1.3 * H), center, .9 * H, 150 * k, (1, .97, .93))
    # floor + sweep
    ys = [-6, 1.2]; prof = [(-8.0, 0)] + [(2.2, 0)] + [(2.2 + 1.6 * math.sin(a), 1.6 - 1.6 * math.cos(a)) for a in np.linspace(.1, math.pi / 2, 14)] + [(3.8, 9)]
    if overhead is not None:     # the person lies on this plane and the camera looks straight at it
        return mesh("backdrop", [(-9, overhead, -9), (9, overhead, -9), (9, overhead, 9), (-9, overhead, 9)], [(0, 1, 2, 3)], mat("backdrop", tint, rough=.95, spec=.1))
    V = []; F = []; q = H / 1.85
    for y, z in prof: V += [(-12 * q + cx, y * q + cy, z * q + floor_z), (12 * q + cx, y * q + cy, z * q + floor_z)]
    for i in range(len(prof) - 1): F.append([2 * i, 2 * i + 1, 2 * i + 3, 2 * i + 2])
    o = mesh("backdrop", V, F, mat("backdrop", tint, rough=.95, spec=.1)); return o


def render_layers(people, backdrop, out, samples=48, bg_samples=24, props_front=(), props_back=()):
    """people (+ props that belong to them) on alpha; backdrop with their shadows; composite. Returns (full, cut) PIL images."""
    s = bpy.context.scene; t = time.time()
    for o in [backdrop] + list(props_back): o.is_holdout = True      # floor and walls hide what is behind them, but stay transparent
    s.cycles.samples = samples; s.render.filepath = out + "_cut.png"; bpy.ops.render.render(write_still=True); t1 = time.time()
    for o in [backdrop] + list(props_back): o.is_holdout = False
    for o in list(people) + list(props_front): o.visible_camera = False
    s.render.film_transparent = False; s.cycles.samples = bg_samples; rp = s.render.resolution_percentage
    s.render.resolution_percentage = max(50, rp // 2) if rp >= 100 else rp
    s.render.filepath = out + "_bg.png"; bpy.ops.render.render(write_still=True)
    s.render.resolution_percentage = rp; s.render.film_transparent = True
    for o in list(people) + list(props_front): o.visible_camera = True
    cut = Image.open(out + "_cut.png").convert("RGBA"); bg = Image.open(out + "_bg.png").convert("RGB").resize(cut.size, Image.LANCZOS).convert("RGBA")
    full = Image.alpha_composite(bg, cut).convert("RGB")
    return full, cut, (t1 - t, time.time() - t1)
