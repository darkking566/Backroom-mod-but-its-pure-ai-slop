"""Entity 4 brood for Level 5: larva, praetor moth and the scorching moth queen.

Writes, for each: the BoxRig spec (assets/.../monsters/NAME.json, copy in art/monsters/moth_brood/),
a procedural texture and glow layer (384 units painted at 3x), and the spawn egg.
Colours are our own: the wiki page (CC BY-SA 3.0) gives none, and none of its images are used.

Run: py -3 tools/make_moth_brood.py   then   blender -b -P tools/blender_moth_brood.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
ART = ROOT / "art/monsters/moth_brood"

ATLAS, SCALE, TILE = 384, 3, 128  # model units, pixels per unit, units per tile
SLOTS = ["body", "belly", "head", "leg", "spine", "eye", "forewing", "hindwing", "glow"]


def origin_of(region):
    i = SLOTS.index(region)
    return (i % 3) * TILE, (i // 3) * TILE


# ---------------------------------------------------------------- rig helpers

def cube(origin, size, region="body", rot=None, offset=None, at=(0, 0)):
    w, h, d = size
    assert at[0] + 2 * (d + w) <= TILE - 4 and at[1] + d + h <= TILE - 4, f"box UV too large: {size}"
    u, v = origin_of(region)
    c = {"origin_mc": [round(float(x), 3) for x in origin], "size_mc": [round(float(x), 3) for x in size],
         "region": region, "uv_region": [u + at[0], v + at[1]]}
    if rot is not None:
        c["needs_subpart"] = True
        c["subpart_offset_mc"] = [round(float(x), 3) for x in (offset or (0, 0, 0))]
        c["subpart_rot_rad_mc"] = [round(float(x), 4) for x in rot]
    return c


def part(name, parent, pivot, cubes, rest=(0, 0, 0)):
    return {"name": name, "parent": parent, "pivot_mc": [round(float(x), 3) for x in pivot],
            "rest_rot_rad_mc": [round(float(x), 4) for x in rest], "cubes": cubes}


def kf(parts, t, deltas):
    """A full pose: every joint at rest plus the given (rx, ry, rz) turns; "move" shifts the Body joint."""
    unknown = set(deltas) - {p["name"] for p in parts} - {"move"}
    assert not unknown, unknown
    joints = {}
    for p in parts:
        turn = deltas.get(p["name"], (0, 0, 0))
        joints[p["name"]] = {"rot_rad_mc": [round(a + b, 4) for a, b in zip(p["rest_rot_rad_mc"], turn)]}
        if p["name"] == "Body":
            move = deltas.get("move", (0, 0, 0))
            joints["Body"]["pos_mc"] = [round(a + b, 3) for a, b in zip(p["pivot_mc"], move)]
    return {"time_sec": round(float(t), 4), "joints": joints}


def loop(parts, length, pose, n=12):
    """pose(phase 0..2pi) -> deltas; the last key repeats the first."""
    return {"loop": True, "keyframes": [kf(parts, length * i / n, pose(math.tau * (i % n) / n)) for i in range(n + 1)]}


def once(parts, *keys):
    return {"loop": False, "keyframes": [kf(parts, t, deltas) for t, deltas in keys]}


def sides():
    return (("L", -1.0), ("R", 1.0))


def feathered_antenna(parts, side, sx, parent, pivot, length, teeth, rest):
    boxes = [cube((-0.2, -length, -0.2), (0.4, length, 0.4), "leg")]
    for i in range(teeth):
        y = -length + 0.3 + i * (length - 0.8) / teeth
        reach = 0.7 + 1.1 * math.sin(math.pi * (i + 0.7) / (teeth + 0.6))
        boxes.append(cube((-reach, y, -0.1), (reach * 2, 0.25, 0.2), "spine"))
    parts.append(part(f"Antenna_{side}", parent, pivot, boxes, rest))


def wing(parts, name, parent, pivot, sx, w, d, region, rest):
    """A flat membrane; the left one uses its own, mirrored, patch of the wing tile."""
    x = 0 if sx > 0 else -w
    at = (0, 0) if sx > 0 else (0, d + 4)
    parts.append(part(name, parent, pivot, [cube((x, 0, -d * 0.45), (w, 0, d), region, at=at)], rest))


# ---------------------------------------------------------------- larva

def larva_parts():
    parts = []

    def segment(name, parent, pivot, wide, high, long, z0, bristle=3.4):
        boxes = [cube((-wide / 2, -high / 2, z0), (wide, high, long), "body"),
                 cube((-wide / 2 + 0.4, high / 2 - 0.6, z0 + 0.2), (wide - 0.8, 1.0, long - 0.4), "belly")]
        for i, x in enumerate((-wide * 0.3, 0.0, wide * 0.3)):
            lean = x / wide * 1.6
            boxes.append(cube((-0.18, -bristle, -0.18), (0.36, bristle, 0.36), "spine",
                              rot=(-0.25 if i == 1 else 0.2, 0, lean), offset=(x, -high / 2 + 0.2, z0 + long / 2)))
        parts.append(part(name, parent, pivot, boxes))

    segment("Body", "root", (0, 20.6, 0), 4.6, 4.0, 3.0, -1.5)
    segment("Front", "Body", (0, 0.1, -1.4), 4.2, 3.6, 2.6, -2.5)
    segment("Rear", "Body", (0, 0.1, 1.4), 4.2, 3.6, 2.6, -0.1)
    segment("Tail", "Rear", (0, 0.3, 2.4), 3.2, 2.8, 2.4, -0.1, 2.6)
    parts.append(part("Head", "Front", (0, 0.2, -2.4), [
        cube((-1.6, -1.5, -2.2), (3.2, 3.0, 2.4), "head"),
        cube((-1.45, -0.9, -2.35), (0.7, 0.7, 0.4), "eye"),
        cube((0.75, -0.9, -2.35), (0.7, 0.7, 0.4), "eye"),
    ]))
    for side, sx in sides():
        parts.append(part(f"Jaw_{side}", "Head", (sx * 0.8, 0.8, -2.0), [
            cube((-0.35, -0.35, -1.5), (0.7, 0.7, 1.6), "leg"),
            cube((-0.25 - sx * 0.4, -0.25, -1.7), (0.5, 0.5, 0.5), "spine"),
        ]))
        for seg, z in (("Front", -1.2), ("Body", 0.0), ("Rear", 1.2), ("Tail", 1.0)):
            y = {"Front": 1.4, "Body": 1.6, "Rear": 1.5, "Tail": 1.0}[seg]
            parts.append(part(f"Leg_{seg}_{side}", seg, (sx * (1.4 if seg == "Tail" else 1.9), y, z), [
                cube((-0.4, 0, -0.4), (0.8, 1.9 if seg != "Tail" else 2.0, 0.8), "leg"),
            ], rest=(0, 0, -sx * 0.35)))
    return parts


def larva_clips(p):
    def idle(a):
        return {"Front": (0.04 * math.sin(a), 0, 0), "Head": (0.12 * math.sin(a * 2), 0.14 * math.sin(a), 0),
                "Jaw_L": (0, 0.22 * max(0, math.sin(a * 4)), 0), "Jaw_R": (0, -0.22 * max(0, math.sin(a * 4)), 0)}

    def walk(a):
        d = {"Front": (0.14 * math.sin(a + 1.2), 0, 0), "Rear": (0.14 * math.sin(a - 1.2), 0, 0),
             "Tail": (0.2 * math.sin(a - 2.4), 0, 0), "move": (0, -0.35 * max(0, math.sin(a)), 0)}
        for i, seg in enumerate(("Front", "Body", "Rear", "Tail")):
            for side, sx in sides():
                d[f"Leg_{seg}_{side}"] = (0.55 * math.sin(a - i * 1.3 + (0 if sx > 0 else math.pi)), 0, 0)
        return d

    curled = {"Front": (1.35, 0, 0), "Head": (1.2, 0, 0), "Rear": (-1.35, 0, 0), "Tail": (-1.4, 0, 0),
              "move": (0, -0.6, 0)}
    return {
        "idle": loop(p, 1.6, idle),
        "walk": loop(p, 0.8, walk),
        "sleep": loop(p, 4.0, lambda a: {"Head": (0.45, 0, 0), "Front": (0.18 + 0.05 * math.sin(a), 0, 0),
                                          "move": (0, 0.5 + 0.12 * math.sin(a), 0)}),
        "curl": loop(p, 1.2, lambda a: {k: tuple(x + 0.02 * math.sin(a) for x in v) for k, v in curled.items()}),
        "bite": once(p, (0, {}), (0.15, {"Front": (-0.55, 0, 0), "Head": (-0.5, 0, 0), "Jaw_L": (0, 0.7, 0), "Jaw_R": (0, -0.7, 0)}),
                     (0.3, {"Front": (0.35, 0, 0), "Head": (0.35, 0, 0), "Jaw_L": (0, -0.25, 0), "Jaw_R": (0, 0.25, 0), "move": (0, 0, -1.4)}),
                     (0.55, {})),
    }


# ---------------------------------------------------------------- praetor

def praetor_parts():
    parts = [part("Body", "root", (0, 16.1, 0.5), [
        cube((-2.2, -1.8, -2.0), (4.4, 3.6, 4.0), "body"),
        cube((-1.6, 1.4, -1.5), (3.2, 1.0, 3.0), "belly"),
    ])]
    parts.append(part("Abdomen", "Body", (0, 0.6, 1.6), [
        cube((-2.0, -1.6, 0), (4.0, 3.6, 3.2), "belly"),
        cube((-1.6, -1.2, 3.0), (3.2, 3.0, 2.8), "body"),
        cube((-1.0, -0.7, 5.6), (2.0, 2.0, 2.2), "belly"),
        cube((-0.4, -0.2, 7.6), (0.8, 0.8, 1.6), "spine"),
    ], rest=(-0.45, 0, 0)))
    parts.append(part("Thorax", "Body", (0, -1.4, -0.6), [
        cube((-2.0, -5.4, -1.8), (4.0, 5.6, 3.6), "body"),
        cube((-2.6, -5.8, -1.4), (5.2, 2.2, 3.2), "head"),
        cube((-1.5, -4.2, -2.2), (3.0, 3.6, 0.6), "belly"),
    ], rest=(0.12, 0, 0)))
    parts.append(part("Head", "Thorax", (0, -5.6, -0.5), [
        cube((-1.7, -2.8, -2.0), (3.4, 3.0, 3.2), "head"),
        cube((-2.2, -2.3, -2.1), (1.4, 1.7, 1.5), "eye"),
        cube((0.8, -2.3, -2.1), (1.4, 1.7, 1.5), "eye"),
        cube((-0.35, -3.15, -1.2), (0.7, 0.45, 0.7), "eye"),
    ], rest=(-0.05, 0, 0)))
    for side, sx in sides():
        parts.append(part(f"Jaw_{side}", "Head", (sx * 0.8, -0.1, -1.8), [
            cube((-0.35, -0.2, -0.9), (0.7, 1.4, 0.9), "leg"),
            cube((-0.25 - sx * 0.45, 0.9, -1.1), (0.5, 0.9, 0.5), "spine"),
        ]))
        feathered_antenna(parts, side, sx, "Head", (sx * 0.9, -2.6, -0.8), 5.0, 6, (0.35, 0, sx * 0.55))
        # Half-degenerate wings: small and ragged, only good for spreading pheromone.
        wing(parts, f"Wing_{side}", "Thorax", (sx * 1.2, -4.6, 1.9), sx, 9, 7, "forewing",
             (-1.15, -sx * 0.35, -sx * 0.45))
        # Two pairs of striking limbs on the upright thorax.
        for name, py, spread, lift in (("ArmHigh", -4.4, 1.25, -0.55), ("ArmLow", -2.2, 0.85, -0.35)):
            parts.append(part(f"{name}_{side}", "Thorax", (sx * 2.0, py, -0.8), [
                cube((-0.55, 0, -0.55), (1.1, 5.0, 1.1), "leg"),
                cube((-0.7, 4.4, -0.7), (1.4, 1.2, 1.4), "body"),
            ], rest=(lift, 0, -sx * spread)))
            parts.append(part(f"{name}Tip_{side}", f"{name}_{side}", (0, 5.0, 0), [
                cube((-0.4, 0, -0.4), (0.8, 5.0, 0.8), "leg"),
                cube((-0.18, 4.6, -0.55), (0.36, 1.8, 0.36), "spine"),
            ], rest=(-1.0, 0, sx * 0.55)))
        # Two pairs of walking limbs.
        for name, pz, swing in (("LegFore", -1.4, 0.6), ("LegHind", 1.4, -0.6)):
            parts.append(part(f"{name}_{side}", "Body", (sx * 2.0, 0.2, pz), [
                cube((-0.6, 0, -0.6), (1.2, 5.0, 1.2), "leg"),
                cube((-0.75, 4.4, -0.75), (1.5, 1.2, 1.5), "body"),
            ], rest=(0, sx * swing, -sx * 1.9)))
            parts.append(part(f"{name}Tip_{side}", f"{name}_{side}", (0, 5.0, 0), [
                cube((-0.45, 0, -0.45), (0.9, 10.8, 0.9), "leg"),
                cube((-0.25, 10.2, -0.8), (0.5, 0.7, 1.4), "spine"),
            ], rest=(0, 0, sx * 1.65)))
    return parts


def praetor_clips(p):
    def arms(high_x, low_x, tip_x, spread=0.0):
        d = {}
        for side, sx in sides():
            d[f"ArmHigh_{side}"] = (high_x, 0, -sx * spread)
            d[f"ArmLow_{side}"] = (low_x, 0, -sx * spread)
            d[f"ArmHighTip_{side}"] = (tip_x, 0, 0)
            d[f"ArmLowTip_{side}"] = (tip_x, 0, 0)
        return d

    def flutter(amount):
        return {f"Wing_{s}": (0, 0, -sx * amount) for s, sx in sides()}

    def idle(a):
        d = {"Thorax": (0.04 * math.sin(a), 0, 0), "Abdomen": (0.07 * math.sin(a + 1), 0, 0),
             "Head": (0, 0.2 * math.sin(a), 0.06 * math.sin(a * 2))}
        d.update(arms(0.07 * math.sin(a), -0.07 * math.sin(a), 0.1 * math.sin(a + 0.8)))
        for s, sx in sides():
            d[f"Antenna_{s}"] = (0.1 * math.sin(a * 2 + sx), 0, 0.08 * math.sin(a))
        return d

    def walk(a):
        d = {"move": (0, -0.4 * abs(math.sin(a)), 0), "Abdomen": (0.1 * math.sin(a * 2), 0.12 * math.sin(a), 0)}
        for name, base in (("LegFore", 0.0), ("LegHind", math.pi)):
            for s, sx in sides():
                ph = a + base + (0 if sx > 0 else math.pi)
                d[f"{name}_{s}"] = (0, sx * 0.35 * math.sin(ph), sx * 0.22 * max(0, math.cos(ph)))
        d.update(arms(0.12 * math.sin(a), -0.12 * math.sin(a), 0.1 * math.cos(a)))
        return d

    def warn(a):
        d = {"Thorax": (-0.3, 0, 0), "Head": (-0.25, 0, 0.12 * math.sin(a * 3)), "move": (0, -0.8, 0.4),
             "Jaw_L": (0, 0.5, 0), "Jaw_R": (0, -0.5, 0)}
        d.update(arms(-1.2 + 0.1 * math.sin(a * 2), -0.7, 0.5, 0.35))
        d.update(flutter(0.55 * math.sin(a * 6)))
        return d

    strike_up = {"Thorax": (-0.35, 0, 0), "move": (0, -0.5, 0.8), **arms(-1.7, -1.2, 0.9, 0.2)}
    strike_down = {"Thorax": (0.5, 0, 0), "Head": (0.2, 0, 0), "move": (0, 0.6, -1.6), **arms(-0.45, -0.3, -0.7, -0.45)}
    cast = {"Thorax": (-0.45, 0, 0), "Head": (-0.35, 0, 0), "Abdomen": (-0.3, 0, 0), **arms(-0.3, -0.1, 0.4, 0.5)}
    return {
        "idle": loop(p, 2.4, idle),
        "walk": loop(p, 0.8, walk),
        "warn": loop(p, 1.0, warn),
        "strike": once(p, (0, {}), (0.4, strike_up), (0.55, strike_down), (0.9, {})),
        "spray": once(p, (0, {}), (0.35, {"Thorax": (-0.3, 0, 0), "Head": (-0.4, 0, 0), "Jaw_L": (0, 0.6, 0), "Jaw_R": (0, -0.6, 0)}),
                      (0.55, {"Thorax": (0.3, 0, 0), "Head": (0.35, 0, 0), "Jaw_L": (0, 0.8, 0), "Jaw_R": (0, -0.8, 0), "move": (0, 0, -0.8)}),
                      (1.0, {})),
        "pheromone": once(p, (0, {}), *[(0.3 + i * 0.12, {**cast, **flutter(0.9 if i % 2 else -0.5)}) for i in range(10)],
                          (1.6, {})),
    }


# ---------------------------------------------------------------- queen

def queen_parts():
    parts = [part("Body", "root", (0, 16.0, -1.0), [
        cube((-3.8, -3.4, -4.0), (7.6, 6.8, 7.4), "body"),
        cube((-4.3, -4.2, -3.2), (8.6, 1.8, 5.6), "head"),
        cube((-3.0, 2.8, -3.0), (6.0, 1.4, 5.6), "belly"),
        cube((-0.8, -4.9, -2.0), (1.6, 1.0, 3.6), "glow"),
    ])]
    parts.append(part("Neck", "Body", (0, -1.0, -3.8), [cube((-2.4, -2.2, -1.8), (4.8, 4.4, 2.2), "head")]))
    parts.append(part("Head", "Neck", (0, -0.6, -1.6), [
        cube((-2.8, -2.8, -3.6), (5.6, 5.0, 3.8), "head"),
        cube((-3.4, -1.9, -3.4), (1.8, 2.4, 2.2), "eye"),
        cube((1.6, -1.9, -3.4), (1.8, 2.4, 2.2), "eye"),
        cube((-2.2, -4.2, -2.4), (0.8, 1.6, 0.8), "spine"),
        cube((-0.4, -4.8, -2.2), (0.8, 2.2, 0.8), "spine"),
        cube((1.4, -4.2, -2.4), (0.8, 1.6, 0.8), "spine"),
    ]))
    # The brood chamber: a long segmented abdomen with glowing seams.
    parts.append(part("Abdomen", "Body", (0, 0.2, 3.2), [
        cube((-4.2, -3.4, 0), (8.4, 7.4, 4.6), "belly"),
        cube((-3.9, -3.1, 4.4), (7.8, 6.8, 0.8), "glow"),
    ], rest=(-0.08, 0, 0)))
    parts.append(part("AbdomenMid", "Abdomen", (0, 0.2, 5.0), [
        cube((-4.6, -3.6, 0), (9.2, 7.8, 5.0), "belly"),
        cube((-3.8, -2.9, 4.8), (7.6, 6.4, 0.8), "glow"),
    ], rest=(-0.06, 0, 0)))
    parts.append(part("AbdomenTip", "AbdomenMid", (0, 0.2, 5.4), [
        cube((-3.4, -2.8, 0), (6.8, 5.8, 3.6), "body"),
        cube((-2.0, -1.6, 3.4), (4.0, 3.4, 2.4), "belly"),
        cube((-0.8, -0.6, 5.6), (1.6, 1.6, 2.4), "spine"),
    ], rest=(-0.1, 0, 0)))
    for side, sx in sides():
        parts.append(part(f"Jaw_{side}", "Head", (sx * 1.4, 1.4, -3.4), [
            cube((-0.6, -0.4, -2.0), (1.2, 1.2, 2.2), "leg"),
            cube((-0.35 - sx * 0.7, -0.2, -2.5), (0.7, 0.8, 0.9), "spine"),
        ]))
        feathered_antenna(parts, side, sx, "Head", (sx * 1.6, -2.6, -2.0), 11.0, 12, (0.75, 0, sx * 0.65))
        wing(parts, f"ForeWing_{side}", "Body", (sx * 3.6, -3.8, -1.6), sx, 21, 18, "forewing",
             (-0.12, -sx * 0.28, -sx * 0.38))
        wing(parts, f"HindWing_{side}", "Body", (sx * 3.4, -3.0, 2.2), sx, 17, 15, "hindwing",
             (-0.08, -sx * 0.6, -sx * 0.2))
        for name, pz, swing in (("LegFore", -2.8, 0.75), ("LegMid", -0.2, 0.0), ("LegHind", 2.4, -0.75)):
            parts.append(part(f"{name}_{side}", "Body", (sx * 3.4, 1.6, pz), [
                cube((-0.8, 0, -0.8), (1.6, 5.2, 1.6), "leg"),
                cube((-1.0, 4.4, -1.0), (2.0, 1.6, 2.0), "body"),
            ], rest=(0, sx * swing, -sx * 1.85)))
            parts.append(part(f"{name}Tip_{side}", f"{name}_{side}", (0, 5.2, 0), [
                cube((-0.55, 0, -0.55), (1.1, 8.0, 1.1), "leg"),
                cube((-0.35, 7.4, -1.0), (0.7, 0.8, 1.8), "spine"),
            ], rest=(0, 0, sx * 1.55)))
    return parts


def queen_clips(p):
    def wings(angle, sweep=0.0, hind=0.75):
        d = {}
        for s, sx in sides():
            d[f"ForeWing_{s}"] = (0, -sx * sweep, -sx * angle)
            d[f"HindWing_{s}"] = (0, -sx * sweep, -sx * angle * hind)
        return d

    def idle(a):
        d = {"Abdomen": (0.05 * math.sin(a), 0, 0), "AbdomenMid": (0.07 * math.sin(a - 0.8), 0, 0),
             "AbdomenTip": (0.09 * math.sin(a - 1.6), 0, 0), "Head": (0.05 * math.sin(a), 0.14 * math.sin(a), 0),
             "move": (0, 0.3 * math.sin(a), 0), **wings(0.1 * math.sin(a))}
        for s, sx in sides():
            d[f"Antenna_{s}"] = (0.12 * math.sin(a + sx), 0, 0.1 * math.sin(a * 2))
        return d

    def walk(a):
        d = {"move": (0, -0.5 * abs(math.sin(a)), 0), "Abdomen": (0, 0.08 * math.sin(a), 0),
             "AbdomenMid": (0, 0.1 * math.sin(a - 1), 0), **wings(0.18 * math.sin(a * 2))}
        for i, name in enumerate(("LegFore", "LegMid", "LegHind")):
            for s, sx in sides():
                ph = a + (i % 2) * math.pi + (0 if sx > 0 else math.pi)
                d[f"{name}_{s}"] = (0, sx * 0.3 * math.sin(ph), sx * 0.2 * max(0, math.cos(ph)))
        return d

    rear = {"Body": (-0.45, 0, 0), "Neck": (0.2, 0, 0), "move": (0, -2.0, 1.5), "Jaw_L": (0, 0.5, 0),
            "Jaw_R": (0, -0.5, 0), **wings(0.75, -0.15)}
    dive = {"Body": (0.25, 0, 0), "Head": (0.2, 0, 0), "move": (0, -3.0, -2.0), **wings(-0.35, 0.55)}
    brood = {"Body": (0.12, 0, 0), "Abdomen": (0.3, 0, 0), "AbdomenMid": (0.35, 0, 0), "AbdomenTip": (0.4, 0, 0),
             "Head": (-0.35, 0, 0), **wings(0.35)}
    return {
        "idle": loop(p, 3.0, idle),
        "walk": loop(p, 1.2, walk),
        "bite": once(p, (0, {}), (0.2, {"Head": (-0.4, 0, 0), "Jaw_L": (0, 0.8, 0), "Jaw_R": (0, -0.8, 0)}),
                     (0.4, {"Head": (0.4, 0, 0), "Neck": (0.2, 0, 0), "Jaw_L": (0, -0.2, 0), "Jaw_R": (0, 0.2, 0), "move": (0, 0, -2.0)}),
                     (0.7, {})),
        "spray": once(p, (0, {}), (0.4, {"Body": (-0.3, 0, 0), "Head": (-0.4, 0, 0), "Jaw_L": (0, 0.7, 0), "Jaw_R": (0, -0.7, 0), **wings(0.4)}),
                      (0.65, {"Body": (0.15, 0, 0), "Head": (0.35, 0, 0), "Jaw_L": (0, 0.9, 0), "Jaw_R": (0, -0.9, 0), "move": (0, 0, -1.5)}),
                      (1.1, {})),
        "charge": once(p, (0, {}), (0.45, rear), (0.9, {**rear, **wings(1.0, -0.2)}), (1.15, dive), (1.5, dive), (2.0, {})),
        "summon": once(p, (0, {}), (0.4, brood), (0.8, {**brood, "Abdomen": (0.45, 0, 0)}), (1.2, brood), (1.7, {})),
        "heatwave": once(p, (0, {}), (0.35, {**rear, **wings(0.95)}), (0.6, {**rear, **wings(-0.4)}),
                         (0.8, {**rear, **wings(0.95)}), (1.0, {**dive, **wings(-0.55)}), (1.5, {})),
    }


# ---------------------------------------------------------------- textures

PALETTES = {
    # region: (dark, light, grain)
    "moth_larva": {"body": ((150, 128, 84), (224, 207, 158), "ring"), "belly": ((186, 168, 128), (236, 224, 190), "ring"),
                   "head": ((92, 44, 20), (172, 96, 42), "plate"), "leg": ((60, 36, 20), (128, 82, 46), "plate"),
                   "spine": ((34, 22, 16), (116, 84, 52), "fur"), "eye": ((8, 6, 6), (150, 40, 30), "eye"),
                   "forewing": ((60, 50, 40), (110, 94, 70), "fur"), "hindwing": ((60, 50, 40), (110, 94, 70), "fur"),
                   "glow": ((120, 60, 20), (240, 160, 60), "ember")},
    "praetor_moth": {"body": ((28, 12, 14), (96, 40, 36), "plate"), "belly": ((60, 30, 22), (142, 88, 52), "ring"),
                     "head": ((20, 10, 14), (82, 30, 34), "fur"), "leg": ((18, 12, 14), (74, 46, 40), "plate"),
                     "spine": ((120, 82, 44), (212, 170, 104), "fur"), "eye": ((60, 0, 0), (255, 62, 40), "eye"),
                     "forewing": ((70, 34, 26), (176, 112, 58), "wing"), "hindwing": ((70, 34, 26), (176, 112, 58), "wing"),
                     "glow": ((120, 40, 20), (255, 140, 50), "ember")},
    "moth_queen": {"body": ((16, 10, 10), (70, 40, 32), "plate"), "belly": ((38, 18, 14), (150, 62, 26), "ember"),
                   "head": ((24, 16, 14), (96, 62, 44), "fur"), "leg": ((14, 10, 10), (66, 40, 30), "plate"),
                   "spine": ((150, 78, 28), (255, 184, 90), "fur"), "eye": ((90, 20, 0), (255, 176, 40), "eye"),
                   "forewing": ((46, 24, 20), (158, 70, 34), "wing"), "hindwing": ((60, 26, 18), (190, 84, 32), "wing"),
                   "glow": ((150, 40, 6), (255, 190, 60), "ember")},
}


def tile(seed, dark, light, grain):
    rng = random.Random(seed)
    n = TILE * SCALE
    img = Image.new("RGBA", (n, n))
    px = img.load()
    cells = [[rng.random() for _ in range(n // 4 + 2)] for _ in range(n // 4 + 2)]
    for y in range(n):
        for x in range(n):
            blotch = cells[y // 4][x // 4] * 0.35 + cells[y // 24][x // 24] * 0.35
            t = 0.15 + blotch + rng.random() * 0.15
            if grain == "ring":
                t += 0.22 * math.sin(y * math.tau / 9) - (0.35 if y % 18 < 2 else 0)
            elif grain == "plate":
                t += 0.3 if (x + y // 7 * 5) % 13 == 0 else 0
                t -= 0.3 if y % 7 == 0 else 0
            elif grain == "fur":
                t += cells[y // 12][x // 2 % (n // 4)] * 0.45 - 0.2
            elif grain == "ember":
                crack = abs(math.sin(x * 0.11 + 3 * math.sin(y * 0.05)) + math.sin(y * 0.13 + 2 * math.sin(x * 0.07)))
                t = 0.9 + rng.random() * 0.1 if crack < 0.16 else t * 0.45
            elif grain == "eye":
                t = 0.15 + (0.8 if (x % 6 in (2, 3) and y % 6 in (2, 3)) else 0.35 * (x % 6 != 0 and y % 6 != 0))
            t = min(1.0, max(0.0, t))
            px[x, y] = tuple(int(a + (b - a) * t) for a, b in zip(dark, light)) + (255,)
    return img


def paint_wing(base, w, d, seed, glow_spot):
    """One membrane, root at u=0, v=0 the trailing edge: scalloped outline, veins and a Saturnia eye spot."""
    rng = random.Random(seed)
    W, D = w * SCALE, d * SCALE
    mask = Image.new("L", (W, D), 0)
    outline = [(0.0, 0.62), (0.18, 0.86), (0.55, 0.98), (0.86, 1.0), (1.0, 0.86), (0.93, 0.62), (0.97, 0.50),
               (0.82, 0.38), (0.84, 0.22), (0.66, 0.18), (0.58, 0.02), (0.40, 0.12), (0.24, 0.04), (0.14, 0.26), (0.0, 0.40)]
    ImageDraw.Draw(mask).polygon([(x * (W - 1), y * (D - 1)) for x, y in outline], fill=255)
    face = base.crop((0, 0, W, D)).copy()
    draw = ImageDraw.Draw(face)
    for ex, ey in outline[1:-1]:
        draw.line([(0, D * 0.5), (ex * W * 0.96, ey * D * 0.96)], fill=(26, 12, 10, 255), width=1)
    cx, cy, r = W * 0.6, D * 0.56, min(W, D) * 0.17
    for scale, colour in ((1.0, (222, 168, 92, 255)), (0.78, (20, 8, 8, 255)), (0.46, glow_spot), (0.2, (12, 4, 4, 255))):
        draw.ellipse([cx - r * scale, cy - r * scale, cx + r * scale, cy + r * scale], fill=colour)
    for _ in range(W * D // 60):  # frayed holes along the outer half
        x, y = rng.randrange(W // 2, W), rng.randrange(D)
        if mask.getpixel((x, y)) and (x > W * 0.86 or y < D * 0.14):
            mask.putpixel((x, y), 0)
    face.putalpha(mask)
    return face


def build_texture(name, parts):
    palette = PALETTES[name]
    atlas = Image.new("RGBA", (ATLAS * SCALE, ATLAS * SCALE), (0, 0, 0, 0))
    glow = Image.new("RGBA", atlas.size, (0, 0, 0, 0))
    for i, region in enumerate(SLOTS):
        dark, light, grain = palette[region]
        art = tile(i * 97 + len(name), dark, light, grain)
        u, v = origin_of(region)
        if region.endswith("wing"):
            done = set()
            for p in parts:
                for c in p["cubes"]:
                    if c["region"] != region or tuple(c["uv_region"]) in done:
                        continue
                    done.add(tuple(c["uv_region"]))
                    w, _, d = (int(x) for x in c["size_mc"])
                    face = paint_wing(art, w, d, i, (232, 96, 30, 255))
                    if p["name"].endswith("_L"):
                        face = face.transpose(Image.FLIP_LEFT_RIGHT)
                    cu, cv = c["uv_region"]
                    for k in (0, 1):  # both faces of the flat box
                        atlas.paste(face, ((cu + d + k * w) * SCALE, cv * SCALE))
            continue
        atlas.paste(art, (u * SCALE, v * SCALE))
        if region in ("eye", "glow") or (name == "moth_queen" and region == "belly"):
            lit = art.copy()
            data = [(r, g, b, 255) if r > 150 else (0, 0, 0, 0) for r, g, b, _ in (lit.getpixel((x, y)) for y in range(lit.height) for x in range(lit.width))]
            lit.putdata(data)
            glow.paste(lit, (u * SCALE, v * SCALE))
    for folder in (ASSETS / "textures/entity", ART):
        folder.mkdir(parents=True, exist_ok=True)
        atlas.save(folder / f"{name}.png", optimize=True)
    glow.save(ASSETS / f"textures/entity/{name}_eyes.png", optimize=True)


def spawn_egg(name, shell, spot):
    rng = random.Random(len(name))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    inside = {(x, y) for y in range(16) for x in range(16)
              if ((x + 0.5 - 8) / (5.3 * (0.72 + 0.28 * min(1.0, (y - 1) / 14 * 1.6)))) ** 2 + ((y + 0.5 - 8.6) / 6.9) ** 2 <= 1}
    for x, y in inside:
        edge = any((x + a, y + b) not in inside for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        colour = tuple(c // 2 for c in shell) if edge else spot if rng.random() < 0.18 else shell
        img.putpixel((x, y), colour + (255,))
    folder = ASSETS / "textures/item/monsters"
    folder.mkdir(parents=True, exist_ok=True)
    img.save(folder / f"{name}_spawn_egg.png", optimize=True)
    write_json(ASSETS / f"models/item/monsters/{name}_spawn_egg.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": f"noclip_backrooms:item/monsters/{name}_spawn_egg"}})
    write_json(ASSETS / f"items/{name}_spawn_egg.json",
               {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/monsters/{name}_spawn_egg"}})


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf8")


# ---------------------------------------------------------------- self check

def lowest_point(parts):
    """Forward kinematics of the rest pose (MC applies Rz * Ry * Rx); returns the largest y, i.e. the lowest point."""
    def turn(p, r):
        x, y, z = p
        y, z = y * math.cos(r[0]) - z * math.sin(r[0]), y * math.sin(r[0]) + z * math.cos(r[0])
        x, z = x * math.cos(r[1]) + z * math.sin(r[1]), -x * math.sin(r[1]) + z * math.cos(r[1])
        x, y = x * math.cos(r[2]) - y * math.sin(r[2]), x * math.sin(r[2]) + y * math.cos(r[2])
        return x, y, z

    by_name = {p["name"]: p for p in parts}
    low = -1e9
    for p in parts:
        for c in p["cubes"]:
            (ox, oy, oz), (w, h, d) = c["origin_mc"], c["size_mc"]
            for i in range(8):
                pt = (ox + w * (i & 1), oy + h * (i >> 1 & 1), oz + d * (i >> 2 & 1))
                if c.get("needs_subpart"):
                    pt = tuple(a + b for a, b in zip(turn(pt, c["subpart_rot_rad_mc"]), c["subpart_offset_mc"]))
                joint = p
                while joint:
                    pt = tuple(a + b for a, b in zip(turn(pt, joint["rest_rot_rad_mc"]), joint["pivot_mc"]))
                    joint = by_name.get(joint["parent"])
                low = max(low, pt[1])
    return low


BROOD = {
    "moth_larva": (larva_parts, larva_clips, "幼蛾", "Death Moth Larva", (214, 196, 148), (92, 52, 28)),
    "praetor_moth": (praetor_parts, praetor_clips, "禁衛蛾", "Praetor Death Moth", (74, 28, 30), (224, 150, 80)),
    "moth_queen": (queen_parts, queen_clips, "焦熱母蛾女皇", "Scorching Moth Queen", (38, 20, 18), (255, 132, 36)),
}


def main():
    for name, (parts_of, clips_of, zh, en, shell, spot) in BROOD.items():
        parts = parts_of()
        low = lowest_point(parts)
        assert 22.8 <= low <= 25.0, f"{name}: feet not on the ground (lowest y = {low:.2f}, ground = 24)"
        clips = clips_of(parts)
        build_texture(name, parts)
        spec = {"entity_id": f"noclip_backrooms:{name}", "display_name_zh_tw": zh, "display_name_en_us": en,
                "texture_atlas": {"file": f"{name}.png", "width": ATLAS, "height": ATLAS},
                "parts": parts, "animations": clips}
        for path in (ASSETS / f"monsters/{name}.json", ART / f"{name}_minecraft_spec.json"):
            write_json(path, spec)
        spawn_egg(name, shell, spot)
        print(f"{name}: {len(parts)} joints, {sum(len(p['cubes']) for p in parts)} boxes, "
              f"clips {list(clips)}, lowest y {low:.2f}")


if __name__ == "__main__":
    main()
