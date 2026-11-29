"""The camcorder (meg_camcorder) and the instant camera (meg_camera) as 3D items.

Modelled after no particular maker: a 1990s shoulder-less camcorder and a wedge-shaped instant camera, with M.E.G.
labels. Detail is geometry (rings, buttons, vents, lettering), so it stays crisp; the 128x128 texture is a sheet of
sixteen surfaces (colour, grain, wear), each part mapped inside its own square, with labPBR _n and _s beside it.

Writes models/item_mesh/<name>.obj, textures/item_mesh/<name>*.png, models/item/mesh/<name>.json (how it is held)
and items/<name>.json; with a preview folder, a render of each.

Run from the repository root:  blender -b --python tools/make_camera_models.py -- [preview_dir]
"""
import json
import math
import os
import sys
from pathlib import Path

import bpy
import numpy as np
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
PREVIEW = Path(sys.argv[sys.argv.index("--") + 1]).resolve() if "--" in sys.argv else None
D90 = math.pi / 2
CELL, GRID = 32, 4

# name: (sRGB colour, smoothness 0..1, f0 0..255 (>=230 = metal), grain, edge wear)
SURFACES = {
    "body": ((48, 49, 54), 0.35, 12, 7, 18),
    "dark": ((24, 24, 27), 0.25, 10, 5, 10),
    "rubber": ((18, 18, 19), 0.10, 8, 9, 0),
    "silver": ((158, 160, 164), 0.62, 230, 6, 22),
    "chrome": ((205, 208, 212), 0.85, 230, 3, 10),
    "glass": ((22, 34, 52), 0.95, 25, 2, 0),
    "glint": ((120, 168, 200), 0.95, 25, 2, 0),
    "red": ((176, 36, 30), 0.55, 12, 5, 14),
    "white": ((226, 222, 208), 0.30, 10, 5, 16),
    "cream": ((206, 196, 170), 0.35, 10, 7, 26),
    "yellow": ((222, 174, 44), 0.40, 10, 6, 20),
    "orange": ((206, 104, 36), 0.40, 10, 6, 18),
    "teal": ((52, 128, 124), 0.40, 10, 6, 16),
    "flash": ((214, 220, 224), 0.88, 40, 14, 0),
    "ink": ((34, 36, 42), 0.20, 8, 3, 0),
    "lamp": ((90, 220, 120), 0.70, 12, 3, 0),
}
ORDER = list(SURFACES)
MATS = {}


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    MATS.clear()
    for key in ORDER:
        MATS[key] = bpy.data.materials.new(key)


def finish(o, m, bevel=0.0, segments=2, smooth=True):
    o.data.materials.clear()
    o.data.materials.append(MATS[m])
    if bevel > 0:
        b = o.modifiers.new("Bevel", "BEVEL")
        b.width = bevel
        b.segments = segments
    if smooth:
        for other in bpy.context.selected_objects:
            other.select_set(False)
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
        bpy.ops.object.shade_smooth_by_angle(angle=math.radians(42))
    return o


def box(loc, size, m, bevel=0.008, rot=(0, 0, 0), segments=2):
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=loc, rotation=rot)
    o = bpy.context.active_object
    o.scale = size
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    return finish(o, m, min(bevel, min(size) * 0.45), segments)


def cyl(loc, r, depth, m, axis="y", verts=24, bevel=0.004, r2=None):
    rot = {"x": (0, D90, 0), "y": (-D90, 0, 0), "z": (0, 0, 0)}[axis]
    if r2 is None:
        bpy.ops.mesh.primitive_cylinder_add(vertices=verts, radius=r, depth=depth, location=loc, rotation=rot)
    else:
        bpy.ops.mesh.primitive_cone_add(vertices=verts, radius1=r, radius2=r2, depth=depth, location=loc, rotation=rot)
    return finish(bpy.context.active_object, m, min(bevel, depth * 0.4), 1)


def ring(loc, major, minor, m, axis="y", segs=28):
    rot = {"x": (0, D90, 0), "y": (-D90, 0, 0), "z": (0, 0, 0)}[axis]
    bpy.ops.mesh.primitive_torus_add(major_segments=segs, minor_segments=6, major_radius=major, minor_radius=minor,
                                     location=loc, rotation=rot)
    return finish(bpy.context.active_object, m)


def prism(name, side, width, m, bevel=0.015):
    """A solid with the (y, z) outline `side`, `width` across x."""
    n = len(side)
    verts = [(x, y, z) for x in (-width / 2, width / 2) for y, z in side]
    faces = [list(range(n))[::-1], list(range(n, 2 * n))]
    faces += [[i, (i + 1) % n, n + (i + 1) % n, n + i] for i in range(n)]
    me = bpy.data.meshes.new(name)
    me.from_pydata(verts, [], faces)
    me.update()
    o = bpy.data.objects.new(name, me)
    bpy.context.scene.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    for other in bpy.context.selected_objects:
        other.select_set(False)
    o.select_set(True)
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.mesh.normals_make_consistent(inside=False)
    bpy.ops.object.mode_set(mode="OBJECT")
    return finish(o, m, bevel, 3)


def text(words, loc, size, m, facing):
    """Raised lettering, reading correctly to someone looking at that side of the item."""
    curve = bpy.data.curves.new(words, "FONT")
    curve.body = words
    curve.size = size
    curve.align_x = "CENTER"
    curve.align_y = "CENTER"
    curve.extrude = 0.002
    curve.resolution_u = 2
    o = bpy.data.objects.new(words, curve)
    bpy.context.scene.collection.objects.link(o)
    o.location = loc
    # +x side, -x side, front (+y), back (-y), top.
    o.rotation_euler = {"right": (D90, 0, D90), "left": (D90, 0, -D90), "front": (D90, 0, math.pi),
                        "back": (D90, 0, 0), "top": (0, 0, 0)}[facing]
    o.data.materials.append(MATS[m])
    return o


def strap(points, width, thick, m):
    """A band through the (x, y, z) points, its flat side facing x."""
    for a, b in zip(points, points[1:]):
        a, b = Vector(a), Vector(b)
        d = b - a
        o = box(tuple((a + b) / 2), (thick, d.length + thick, width), m, 0.004, segments=1)
        o.rotation_euler = d.to_track_quat("Y", "Z").to_euler()


# ------------------------------------------------------------------------------------------------ the two cameras
# Blender axes here: +y is where the lens looks, +z up, +x the holder's right.

def camcorder():
    # The body: the tape housing, a shade narrower at the nose.
    prism("shell", [(-0.27, -0.14), (0.17, -0.14), (0.22, -0.09), (0.22, 0.10), (0.15, 0.15), (-0.23, 0.15),
                    (-0.27, 0.11)], 0.22, "body", 0.028)
    box((0, -0.02, -0.155), (0.18, 0.40, 0.04), "dark", 0.012)
    box((0, -0.02, -0.182), (0.09, 0.12, 0.016), "silver", 0.004)
    cyl((0, -0.02, -0.193), 0.016, 0.008, "dark", "z", 12)

    # Lens: barrel, focus ring with its ribs, hood and coated glass.
    lz = 0.005
    cyl((0.0, 0.245, lz), 0.105, 0.07, "dark")
    cyl((0.0, 0.31, lz), 0.098, 0.07, "rubber")
    for i in range(28):
        a = i / 28 * math.tau
        box((math.cos(a) * 0.099, 0.31, lz + math.sin(a) * 0.099), (0.008, 0.058, 0.008), "dark", 0.002,
            rot=(0, -a, 0), segments=1)
    ring((0, 0.275, lz), 0.102, 0.006, "chrome")
    cyl((0.0, 0.365, lz), 0.094, 0.045, "body", r2=0.115)
    ring((0, 0.388, lz), 0.108, 0.009, "dark")
    ring((0, 0.384, lz), 0.084, 0.006, "silver")
    cyl((0, 0.382, lz), 0.078, 0.014, "dark")
    cyl((0, 0.391, lz), 0.064, 0.008, "glass")
    ring((0, 0.396, lz), 0.043, 0.0025, "glint")
    cyl((-0.022, 0.397, lz + 0.026), 0.011, 0.002, "glint", verts=12, bevel=0)
    cyl((0.018, 0.397, lz - 0.020), 0.005, 0.002, "white", verts=10, bevel=0)
    text("6x ZOOM", (0, 0.19, 0.2035), 0.021, "white", "top")

    # Microphone over the lens, with its grille, and the recording lamp.
    box((0, 0.20, 0.175), (0.12, 0.11, 0.055), "dark", 0.018)
    for i in range(5):
        box((0, 0.257, 0.155 + i * 0.010), (0.10, 0.006, 0.0045), "silver", 0.001, segments=1)
    cyl((0.083, 0.218, 0.095), 0.014, 0.012, "red", verts=14)
    ring((0.083, 0.223, 0.095), 0.015, 0.003, "chrome", segs=16)

    # Carrying handle along the top, with an accessory shoe.
    for y in (-0.16, 0.08):
        box((0, y, 0.175), (0.045, 0.045, 0.06), "body", 0.010)
    box((0, -0.04, 0.213), (0.055, 0.29, 0.034), "body", 0.014)
    box((0, -0.04, 0.234), (0.036, 0.20, 0.010), "rubber", 0.004)
    box((0, 0.065, 0.236), (0.040, 0.050, 0.012), "silver", 0.002)
    for x in (-0.017, 0.017):
        box((x, 0.065, 0.246), (0.008, 0.050, 0.006), "chrome", 0.001, segments=1)

    # Viewfinder tube down the left side, with the rubber eyecup at the back.
    box((-0.125, -0.05, 0.155), (0.04, 0.10, 0.03), "dark", 0.008)
    cyl((-0.152, -0.10, 0.175), 0.048, 0.25, "body")
    ring((-0.152, 0.02, 0.175), 0.048, 0.006, "silver")
    cyl((-0.152, -0.235, 0.175), 0.056, 0.035, "dark")
    cyl((-0.152, -0.27, 0.175), 0.055, 0.045, "rubber", r2=0.066)
    ring((-0.152, -0.29, 0.175), 0.050, 0.012, "rubber")
    cyl((-0.152, -0.283, 0.175), 0.034, 0.006, "glass")

    # Battery pack clipped on the back.
    box((0.0, -0.305, -0.02), (0.17, 0.075, 0.19), "dark", 0.016)
    for i in range(4):
        box((0.0, -0.345, -0.08 + i * 0.022), (0.12, 0.006, 0.008), "rubber", 0.002, segments=1)
    text("NP-77  6V", (0, -0.344, 0.04), 0.022, "white", "back")
    box((0.05, -0.346, 0.068), (0.016, 0.004, 0.008), "lamp", 0.001, segments=1)

    # Right side: the hand grip with its strap, the zoom rocker and the shutter.
    box((0.145, -0.02, -0.035), (0.085, 0.32, 0.19), "dark", 0.038, segments=4)
    box((0.15, 0.05, 0.072), (0.055, 0.085, 0.020), "silver", 0.007)
    box((0.15, 0.072, 0.086), (0.040, 0.028, 0.012), "dark", 0.004)
    box((0.15, 0.028, 0.086), (0.040, 0.028, 0.012), "dark", 0.004)
    text("W    T", (0.15, 0.05, 0.095), 0.016, "white", "top")
    cyl((0.15, -0.085, 0.066), 0.024, 0.016, "silver", "z", 18)
    cyl((0.15, -0.085, 0.077), 0.016, 0.012, "red", "z", 18)
    strap([(0.17, 0.125, -0.03), (0.215, 0.09, -0.03), (0.228, -0.03, -0.03), (0.215, -0.15, -0.03),
           (0.17, -0.18, -0.03)], 0.105, 0.016, "rubber")
    box((0.233, -0.02, -0.03), (0.012, 0.15, 0.112), "body", 0.006)
    text("M.E.G.", (0.241, -0.02, -0.03), 0.034, "yellow", "right")
    for y in (0.125, -0.18):
        box((0.185, y, -0.03), (0.018, 0.02, 0.12), "chrome", 0.004)

    # Left side: the cassette door with its window and reels, the transport keys and the lettering.
    box((-0.114, -0.04, 0.0), (0.012, 0.30, 0.20), "body", 0.008)
    box((-0.122, -0.04, 0.025), (0.006, 0.19, 0.085), "glass", 0.004)
    for y in (-0.09, 0.01):
        ring((-0.126, y, 0.025), 0.024, 0.004, "silver", "x", 18)
        cyl((-0.126, y, 0.025), 0.007, 0.004, "white", "x", 10, bevel=0)
        for a in range(3):
            t = a / 3 * math.tau
            box((-0.126, y + math.cos(t) * 0.013, 0.025 + math.sin(t) * 0.013), (0.003, 0.006, 0.006), "white", 0.001, segments=1)
    text("Video8   HI-FI", (-0.126, -0.04, 0.085), 0.021, "silver", "left")
    for i, m in enumerate(("silver", "silver", "silver", "silver", "red")):
        box((-0.122, -0.13 + i * 0.044, -0.058), (0.012, 0.032, 0.020), m, 0.004)
    text("REW PLAY FF STOP REC", (-0.122, -0.042, -0.083), 0.0135, "white", "left")
    text("M.E.G. FIELD UNIT 03", (-0.122, -0.04, -0.113), 0.019, "yellow", "left")
    for i in range(6):
        box((-0.113, 0.135 + i * 0.011, -0.07), (0.006, 0.005, 0.07), "rubber", 0.001, segments=1)

    # Screws and a taped asset number: it is issued equipment.
    for y, z in ((0.095, 0.085), (-0.175, 0.085), (0.095, -0.09), (-0.175, -0.09)):
        cyl((-0.121, y, z), 0.007, 0.004, "chrome", "x", 10, bevel=0)
    box((0.112, -0.20, 0.095), (0.004, 0.085, 0.035), "white", 0.001, segments=1)
    text("MEG-0398", (0.1155, -0.20, 0.095), 0.015, "ink", "right")


def instant_camera():
    # The wedge: a deep film chamber below, leaning back to a shallow top.
    prism("shell", [(-0.15, -0.20), (0.17, -0.20), (0.17, -0.09), (0.095, 0.02), (0.075, 0.185), (-0.11, 0.185),
                    (-0.15, 0.10)], 0.54, "cream", 0.030)
    box((0, 0.012, -0.212), (0.52, 0.31, 0.030), "dark", 0.010)
    # The film door and the slot the print comes out of.
    box((0, 0.172, -0.145), (0.46, 0.035, 0.105), "body", 0.014)
    box((0, 0.192, -0.128), (0.37, 0.012, 0.016), "rubber", 0.003)
    box((0, 0.196, -0.119), (0.39, 0.008, 0.005), "chrome", 0.001, segments=1)
    text("600  INSTANT FILM", (0, 0.191, -0.168), 0.022, "white", "front")

    # Lens turret.
    box((0.0, 0.105, 0.025), (0.235, 0.075, 0.215), "dark", 0.040, segments=4)
    cyl((0, 0.155, 0.02), 0.090, 0.040, "body")
    ring((0, 0.176, 0.02), 0.080, 0.008, "silver")
    cyl((0, 0.178, 0.02), 0.066, 0.022, "rubber")
    ring((0, 0.191, 0.02), 0.052, 0.007, "chrome")
    cyl((0, 0.190, 0.02), 0.043, 0.012, "glass")
    ring((0, 0.197, 0.02), 0.028, 0.002, "glint")
    cyl((-0.015, 0.198, 0.037), 0.008, 0.002, "glint", verts=10, bevel=0)
    text("116mm  f/11", (0, 0.1455, 0.119), 0.017, "white", "front")

    # Flash, top right as seen from the front, and the viewfinder window top left.
    box((-0.165, 0.080, 0.118), (0.150, 0.040, 0.100), "dark", 0.012)
    box((-0.165, 0.101, 0.118), (0.124, 0.010, 0.074), "flash", 0.004)
    for i in range(7):
        box((-0.165, 0.1065, 0.087 + i * 0.0105), (0.120, 0.003, 0.0025), "silver", 0.0008, segments=1)
    box((0.175, 0.078, 0.128), (0.105, 0.040, 0.080), "dark", 0.012)
    box((0.175, 0.100, 0.128), (0.066, 0.008, 0.045), "glass", 0.004)
    box((0.158, 0.105, 0.139), (0.014, 0.002, 0.009), "glint", 0.0005, segments=1)
    # How far forward the sloping lower face is at height z: what sits on it goes just proud of that.
    def face(z):
        return 0.17 - (min(max(z, -0.09), 0.02) + 0.09) / 0.11 * 0.075

    # Light sensor, shutter button, exposure slider.
    cyl((0.175, 0.098, 0.040), 0.020, 0.012, "glass", verts=16)
    ring((0.175, 0.103, 0.040), 0.021, 0.003, "silver", segs=18)
    cyl((-0.195, face(-0.045) + 0.006, -0.045), 0.040, 0.030, "silver")
    cyl((-0.195, face(-0.045) + 0.024, -0.045), 0.030, 0.024, "red")
    box((0.19, face(-0.045) + 0.006, -0.045), (0.075, 0.016, 0.014), "rubber", 0.002)
    box((0.205, face(-0.045) + 0.016, -0.045), (0.016, 0.012, 0.030), "silver", 0.003)
    text("-  +", (0.19, face(-0.083) + 0.006, -0.075), 0.026, "ink", "front")

    # M.E.G.'s stripes over the top, and the name over the lens.
    for x, m in ((-0.060, "teal"), (-0.020, "yellow"), (0.020, "orange")):
        box((x, -0.018, 0.186), (0.032, 0.17, 0.006), m, 0.001, segments=1)
    text("M.E.G.", (0.0, 0.081, 0.158), 0.032, "ink", "front")

    # Back: the eyepiece, the film counter and a taped label.
    cyl((0.175, -0.145, 0.095), 0.045, 0.045, "rubber")
    ring((0.175, -0.170, 0.095), 0.034, 0.010, "rubber", segs=20)
    cyl((0.175, -0.168, 0.095), 0.022, 0.004, "glass", verts=16)
    box((0.04, -0.150, 0.075), (0.085, 0.012, 0.050), "dark", 0.004)
    text("08", (0.04, -0.158, 0.075), 0.034, "orange", "back")
    box((-0.10, -0.152, -0.07), (0.23, 0.004, 0.07), "white", 0.001, segments=1)
    text("M.E.G. EVIDENCE\nMEG-0117", (-0.10, -0.1555, -0.07), 0.022, "ink", "back")

    # Top: the eject lever; sides: strap lugs and the strap.
    box((0.10, -0.03, 0.192), (0.11, 0.07, 0.018), "dark", 0.006)
    for i in range(4):
        box((0.065 + i * 0.022, -0.03, 0.203), (0.007, 0.055, 0.005), "silver", 0.001, segments=1)
    for x in (-0.278, 0.278):
        box((x, -0.02, 0.085), (0.018, 0.045, 0.030), "chrome", 0.004)
    strap([(0.285, -0.02, 0.085), (0.315, -0.02, 0.00), (0.318, -0.02, -0.13), (0.30, -0.02, -0.19),
           (0.285, -0.02, -0.12), (0.29, -0.02, 0.07)], 0.030, 0.010, "rubber")


# ------------------------------------------------------------------------------------------------ texture and export

def sheet(name):
    """The sixteen surfaces as colour, normal (flat) and specular (labPBR) images; rows run bottom-up as Blender's do."""
    size = CELL * GRID
    rng = np.random.default_rng(7)
    colour = np.ones((size, size, 4), dtype=np.float32)
    specular = np.ones((size, size, 4), dtype=np.float32)
    normal = np.ones((size, size, 4), dtype=np.float32)
    normal[..., 0] = normal[..., 1] = 128 / 255
    for i, key in enumerate(ORDER):
        rgb, smooth, f0, grain, wear = SURFACES[key]
        cy, cx = divmod(i, GRID)
        tile = np.array(rgb, dtype=np.float32) + rng.normal(0, grain / 2, (CELL, CELL, 1))
        # Light falls off a little towards the bottom of every part, and its edges are rubbed pale.
        tile += np.linspace(-7, 7, CELL, dtype=np.float32)[:, None, None]
        yy, xx = np.mgrid[0:CELL, 0:CELL]
        edge = np.minimum(np.minimum(xx, CELL - 1 - xx), np.minimum(yy, CELL - 1 - yy))
        rubbed = (edge < 4) & (rng.random((CELL, CELL)) < 0.35)
        tile[rubbed] += wear
        for _ in range(3 if wear else 0):
            x, y, n = rng.integers(2, CELL - 8), rng.integers(2, CELL - 2), rng.integers(3, 7)
            tile[y, x:x + n] += wear * 0.8
        area = (slice(cy * CELL, (cy + 1) * CELL), slice(cx * CELL, (cx + 1) * CELL))
        colour[area][..., :3] = np.clip(tile / 255, 0, 1)
        specular[area][..., 0] = smooth
        specular[area][..., 1] = f0 / 255
        specular[area][..., 2] = 0
        # labPBR: alpha 255 means "not glowing".
        specular[area][..., 3] = 1
    folder = ASSETS / "textures/item_mesh"
    folder.mkdir(parents=True, exist_ok=True)
    out = None
    for suffix, pixels, alpha in (("", colour, False), ("_n", normal, True), ("_s", specular, True)):
        image = bpy.data.images.new(name + suffix, size, size, alpha=alpha)
        if suffix:
            image.colorspace_settings.name = "Non-Color"
        image.alpha_mode = "CHANNEL_PACKED"
        image.pixels[:] = pixels.ravel()
        image.filepath_raw = str(folder / f"{name}{suffix}.png")
        image.file_format = "PNG"
        image.save()
        out = out or image
    return out


def join_and_map():
    """One mesh, each face mapped into its surface's square by where it sits on the item."""
    scene = bpy.context.scene
    for o in scene.objects:
        o.select_set(o.type in {"MESH", "FONT"})
    bpy.context.view_layer.objects.active = next(o for o in scene.objects if o.type == "MESH")
    bpy.ops.object.convert(target="MESH")
    bpy.ops.object.join()
    obj = bpy.context.view_layer.objects.active
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    me = obj.data
    while me.uv_layers:
        me.uv_layers.remove(me.uv_layers[0])
    uv = me.uv_layers.new(name="UVMap")
    co = [v.co.copy() for v in me.vertices]
    low = Vector([min(c[a] for c in co) for a in range(3)])
    high = Vector([max(c[a] for c in co) for a in range(3)])
    span = [max(high[a] - low[a], 1e-6) for a in range(3)]
    for poly in me.polygons:
        cell = ORDER.index(me.materials[poly.material_index].name)
        cy, cx = divmod(cell, GRID)
        axis = max(range(3), key=lambda a: abs(poly.normal[a]))
        u_axis, v_axis = [(1, 2), (0, 2), (0, 1)][axis]
        for loop in poly.loop_indices:
            c = me.vertices[me.loops[loop].vertex_index].co
            u = (c[u_axis] - low[u_axis]) / span[u_axis]
            v = (c[v_axis] - low[v_axis]) / span[v_axis]
            uv.data[loop].uv = ((cx + 0.04 + 0.92 * u) / GRID, (cy + 0.04 + 0.92 * v) / GRID)
    return obj, low, high


def export(name, display):
    obj, low, high = join_and_map()
    # Into the item's own block: centred on (0.5, 0.5, 0.5) once the OBJ has y up and the lens to -z.
    centre = (low + high) / 2
    for v in obj.data.vertices:
        v.co += Vector((0.5, -0.5, 0.5)) - centre
    models = ASSETS / "models/item_mesh"
    models.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.obj_export(filepath=str(models / f"{name}.obj"), export_selected_objects=True, export_uv=True,
                          export_normals=True, export_materials=False, export_triangulated_mesh=True,
                          forward_axis="NEGATIVE_Z", up_axis="Y", apply_modifiers=True)
    texture = sheet(name)
    obj.data.calc_loop_triangles()
    print("MODEL", name, "triangles", len(obj.data.loop_triangles), "size", tuple(round(v, 3) for v in high - low))
    write_json(ASSETS / "models/item/mesh" / f"{name}.json", {"gui_light": "front",
               "textures": {"particle": "minecraft:block/gray_concrete"}, "display": display})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {
        "type": "minecraft:special", "base": f"noclip_backrooms:item/mesh/{name}",
        "model": {"type": "noclip_backrooms:mesh", "mesh": f"noclip_backrooms:models/item_mesh/{name}.obj",
                  "texture": f"noclip_backrooms:textures/item_mesh/{name}.png"}}})
    if PREVIEW:
        preview(obj, texture, name)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf8")


def preview(obj, texture, name):
    """Studio renders from the front-left and the back-right, with the game's texture."""
    scene = bpy.context.scene
    for key, mat in MATS.items():
        _, smooth, f0, _, _ = SURFACES[key]
        mat.use_nodes = True
        nodes, links = mat.node_tree.nodes, mat.node_tree.links
        bsdf = next(n for n in nodes if n.type == "BSDF_PRINCIPLED")
        bsdf.inputs["Roughness"].default_value = max(0.05, 1 - smooth)
        bsdf.inputs["Metallic"].default_value = 1.0 if f0 >= 230 else 0.0
        tex = nodes.new("ShaderNodeTexImage")
        tex.image = texture
        links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    centre = Vector((0.5, -0.5, 0.5))
    bpy.ops.mesh.primitive_plane_add(size=8, location=(0.5, -0.5, 0.5 - obj.dimensions.z / 2 - 0.02))
    floor = bpy.context.active_object
    paper = bpy.data.materials.new("floor")
    paper.use_nodes = True
    next(n for n in paper.node_tree.nodes if n.type == "BSDF_PRINCIPLED").inputs["Base Color"].default_value = (0.16, 0.13, 0.07, 1)
    floor.data.materials.append(paper)
    for loc, energy, colour in (((1.4, 0.5, 1.9), 28, (1.0, 0.93, 0.80)), ((-0.9, -0.2, 1.2), 12, (0.80, 0.86, 1.0)),
                                ((0.3, -1.8, 1.5), 16, (1.0, 0.95, 0.85))):
        data = bpy.data.lights.new("light", "AREA")
        data.energy, data.size, data.color = energy, 0.7, colour
        light = bpy.data.objects.new("light", data)
        light.location = loc
        light.rotation_euler = (centre - light.location).to_track_quat("-Z", "Y").to_euler()
        scene.collection.objects.link(light)
    world = bpy.data.worlds.new("w")
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs["Color"].default_value = (0.12, 0.11, 0.09, 1)
    scene.world = world
    cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam"))
    cam.data.lens = 80
    scene.collection.objects.link(cam)
    scene.camera = cam
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 48
    scene.cycles.use_denoising = True
    scene.render.resolution_x, scene.render.resolution_y = 800, 600
    PREVIEW.mkdir(parents=True, exist_ok=True)
    for view, direction in (("front_left", (-0.75, 0.85, 0.45)), ("front_right", (0.8, 0.8, 0.4)),
                            ("back", (0.45, -0.95, 0.5))):
        cam.location = centre + Vector(direction).normalized() * 2.15
        cam.rotation_euler = (centre - cam.location).to_track_quat("-Z", "Y").to_euler()
        scene.render.filepath = str(PREVIEW / f"{name}_{view}.png")
        bpy.ops.render.render(write_still=True)


def pose(rotation, translation, scale):
    return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}


def display(gui_scale, hand_scale):
    # In the hand the lens points away (model -z) and the holder sees the back; in the slot the lens shows.
    return {
        "gui": pose([22, 140, 0], [0, 0, 0], gui_scale),
        "ground": pose([0, 0, 0], [0, 3, 0], 0.55),
        "fixed": pose([0, 0, 0], [0, 0, 0], 1.0),
        "head": pose([0, 0, 0], [0, 12, 0], 0.8),
        # A quarter turn about x: the lens forward and the top up in a hanging arm.
        "thirdperson_righthand": pose([90, 0, 0], [0, 2.5, 0.5], hand_scale),
        "thirdperson_lefthand": pose([90, 0, 0], [0, 2.5, 0.5], hand_scale),
        "firstperson_righthand": pose([2, 8, 0], [0.5, 4, 0], hand_scale),
        "firstperson_lefthand": pose([2, -8, 0], [0.5, 4, 0], hand_scale),
    }


for model_name, build, gui, hand in (("meg_camcorder", camcorder, 1.2, 0.62), ("meg_camera", instant_camera, 1.25, 0.55)):
    reset()
    build()
    export(model_name, display(gui, hand))
