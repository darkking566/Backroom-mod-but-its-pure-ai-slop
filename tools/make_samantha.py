"""Generates Entity 26 ("Samantha" / 薩曼莎) 512x512 texture atlas + emissive green-eye glow layer,
Route A BoxRig spec (23 articulated joints, petite tuxedo cat, serrated teeth, 6 smooth 24fps clips),
and 16x16 spawn egg assets.

Pure Python + Pillow (no numpy required).
Run: py -3 tools/make_samantha.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
ART = ROOT / "art/monsters/samantha"
SPEC_OUT = ASSETS / "monsters/samantha.json"
ART_SPEC_OUT = ART / "samantha_minecraft_spec.json"
TEX_DIR = ASSETS / "textures/entity"

ATLAS_W = 512
ATLAS_H = 512
TILE_SIZE = 152
REGIONS = {
    "fur_black": (8, 8, TILE_SIZE, TILE_SIZE),
    "fur_white": (180, 8, TILE_SIZE, TILE_SIZE),
    "fur_patch": (352, 8, TILE_SIZE, TILE_SIZE),
    "eye_green": (8, 180, TILE_SIZE, TILE_SIZE),
    "teeth_serrated": (180, 180, TILE_SIZE, TILE_SIZE),
    "skin_pink": (352, 180, TILE_SIZE, TILE_SIZE),
    "inner_mouth": (8, 352, TILE_SIZE, TILE_SIZE),
    "whisker": (180, 352, TILE_SIZE, TILE_SIZE),
    "claw_dark": (352, 352, TILE_SIZE, TILE_SIZE),
}


def clamp_u8(v):
    return 0 if v < 0 else (255 if v > 255 else int(round(v)))


def lerp_rgb(c0, c1, t):
    t = max(0.0, min(1.0, t))
    return (
        clamp_u8(c0[0] + (c1[0] - c0[0]) * t),
        clamp_u8(c0[1] + (c1[1] - c0[1]) * t),
        clamp_u8(c0[2] + (c1[2] - c0[2]) * t),
    )


def make_fur_tile(seed, base_rgb, hi_rgb, patch=False):
    rng = random.Random(seed)
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE))
    px = img.load()
    ph1 = rng.uniform(0.0, math.tau)
    ph2 = rng.uniform(0.0, math.tau)
    col_bias = [rng.uniform(-0.20, 0.20) for _ in range(TILE_SIZE)]
    for y in range(TILE_SIZE):
        ny = y / TILE_SIZE
        for x in range(TILE_SIZE):
            nx = x / TILE_SIZE
            macro = math.sin(x * 0.08 + ph1) * 0.20 + math.cos(y * 0.11 + ph2) * 0.20
            strand = math.sin(x * 0.58 + math.sin(y * 0.14) * 1.4) * 0.16
            fine = rng.uniform(-0.12, 0.12)
            t = 0.5 + macro * 0.35 + strand + col_bias[x] * 0.45 + fine
            if patch:
                # Organic black-and-white tuxedo coat saddle / flank transition
                wave = 0.48 + 0.16 * math.sin(nx * math.tau * 1.5 + ph1) + 0.08 * math.cos(ny * math.tau * 2.0)
                if ny + strand * 0.06 > wave:
                    px[x, y] = lerp_rgb((218, 216, 212), (247, 245, 241), t)
                else:
                    px[x, y] = lerp_rgb((16, 16, 20), (42, 42, 48), t)
            else:
                px[x, y] = lerp_rgb(base_rgb, hi_rgb, t)
    return img


def make_eye_green_tile(seed):
    """Luminous emerald-green cat eye iris with subtle radial shimmer."""
    rng = random.Random(seed)
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE))
    px = img.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            fine = rng.uniform(-0.08, 0.08)
            shimmer = math.sin(x * 0.22) * math.cos(y * 0.22) * 0.16
            px[x, y] = lerp_rgb((52, 224, 108), (168, 255, 178), 0.58 + shimmer + fine)
    return img


def make_teeth_tile(seed):
    """Ivory-bone serrated tooth enamel texture."""
    rng = random.Random(seed)
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE))
    px = img.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            fine = rng.uniform(-0.06, 0.06)
            streak = math.sin(x * 0.35) * 0.10
            px[x, y] = lerp_rgb((224, 220, 206), (252, 250, 242), 0.65 + streak + fine)
    return img


def make_simple_tile(seed, base_rgb, hi_rgb, streak=False):
    rng = random.Random(seed)
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE))
    px = img.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            fine = rng.uniform(-0.14, 0.14)
            wave = math.sin(x * 0.24 + y * 0.08) * 0.22 if streak else math.sin(x * 0.12) * math.cos(y * 0.12) * 0.22
            px[x, y] = lerp_rgb(base_rgb, hi_rgb, 0.5 + wave + fine)
    return img


def build_textures():
    TEX_DIR.mkdir(parents=True, exist_ok=True)
    ART.mkdir(parents=True, exist_ok=True)

    tiles = {
        "fur_black": make_fur_tile(2601, (16, 16, 20), (42, 42, 48)),
        "fur_white": make_fur_tile(2602, (216, 214, 210), (248, 246, 242)),
        "fur_patch": make_fur_tile(2603, (16, 16, 20), (42, 42, 48), patch=True),
        "eye_green": make_eye_green_tile(2604),
        "teeth_serrated": make_teeth_tile(2605),
        "skin_pink": make_simple_tile(2606, (182, 118, 126), (224, 162, 168)),
        "inner_mouth": make_simple_tile(2607, (98, 30, 40), (146, 52, 62)),
        "whisker": make_simple_tile(2608, (206, 208, 214), (246, 248, 252), streak=True),
        "claw_dark": make_simple_tile(2609, (32, 30, 34), (74, 70, 76), streak=True),
    }

    atlas = Image.new("RGBA", (ATLAS_W, ATLAS_H), (16, 16, 20, 255))
    for name, (u, v, _w, _h) in REGIONS.items():
        atlas.paste(tiles[name].convert("RGBA"), (u, v))
    atlas.save(TEX_DIR / "samantha.png", optimize=True)
    atlas.save(ART / "samantha.png", optimize=True)

    # Emissive glow layer: ONLY green eyes glow softly in darkness; slit pupils remain dark (alpha 0)
    glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    eu, ev, _, _ = REGIONS["eye_green"]
    eye_src = tiles["eye_green"].convert("RGBA")
    epx = eye_src.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            r, g, b, _ = epx[x, y]
            if g < 90:
                epx[x, y] = (0, 0, 0, 0)
            else:
                epx[x, y] = (clamp_u8(r * 0.90), clamp_u8(g), clamp_u8(b * 0.90), 215)
    glow.paste(eye_src, (eu, ev))
    glow.save(TEX_DIR / "samantha_glow.png", optimize=True)
    glow.save(ART / "samantha_glow.png", optimize=True)


def cube(origin, size, region="fur_black", rot=None, offset=None):
    u, v, _, _ = REGIONS[region]
    w, h, d = size
    assert 2 * (d + w) <= 144 and (d + h) <= 144, f"Box UV too large for tile: {size}"
    c = {
        "origin_mc": [round(float(x), 3) for x in origin],
        "size_mc": [round(float(x), 3) for x in size],
        "region": region,
        "uv_region": [u + 4, v + 4],
    }
    if rot is not None:
        c["needs_subpart"] = True
        c["subpart_offset_mc"] = [round(float(x), 3) for x in (offset or (0.0, 0.0, 0.0))]
        c["subpart_rot_rad_mc"] = [round(float(x), 4) for x in rot]
    return c


def part(name, parent, pivot, cubes, rest=(0.0, 0.0, 0.0)):
    return {
        "name": name,
        "parent": parent,
        "pivot_mc": [round(float(x), 3) for x in pivot],
        "rest_rot_rad_mc": [round(float(x), 4) for x in rest],
        "cubes": cubes,
    }


def build_parts():
    """23-joint petite tuxedo cat rig, cleanly grounded at y=24.0."""
    parts = []

    # 1. Pelvis (root at y=19.6 so HindLeg + HindFoot touch y=24.0 cleanly)
    parts.append(part("Pelvis", "root", (0.0, 19.6, 2.2), [
        cube((-1.65, -1.35, -1.6), (3.3, 2.35, 3.3), "fur_black"),
        cube((-1.25, 0.55, -1.3), (2.5, 0.80, 2.8), "fur_white"),
    ]))

    # 2. SpineMid (supple waist with black/white bicolor sides + white belly)
    parts.append(part("SpineMid", "Pelvis", (0.0, -0.1, -1.6), [
        cube((-1.55, -1.35, -2.5), (3.1, 2.30, 2.7), "fur_patch"),
        cube((-1.15, 0.55, -2.3), (2.3, 0.75, 2.4), "fur_white"),
    ]))

    # 3. Hackles_Back (tucked inside SpineMid in calm states; rises rooted in spine during bristle_hiss)
    parts.append(part("Hackles_Back", "SpineMid", (0.0, -1.05, -1.1), [
        cube((-0.55, -0.35, -1.1), (1.1, 0.90, 2.2), "fur_black"),
        cube((-0.32, -0.60, -0.6), (0.64, 0.80, 1.3), "fur_black"),
    ]))

    # 4. Chest (shoulders + prominent crisp white chest bib)
    parts.append(part("Chest", "SpineMid", (0.0, 0.1, -2.6), [
        cube((-1.65, -1.45, -2.4), (3.3, 2.55, 2.6), "fur_black"),
        cube((-1.15, -0.35, -2.55), (2.3, 1.75, 0.9), "fur_white"),
        cube((-1.20, 0.65, -2.2), (2.4, 0.75, 2.2), "fur_white"),
    ]))

    # 5. Hackles_Neck (tucked at base of neck; flares rooted in shoulders in bristle_hiss)
    parts.append(part("Hackles_Neck", "Chest", (0.0, -1.15, -1.0), [
        cube((-0.70, -0.35, -0.8), (1.4, 0.85, 1.6), "fur_black"),
    ]))

    # 6. Neck
    parts.append(part("Neck", "Chest", (0.0, -0.5, -2.2), [
        cube((-1.05, -1.15, -1.1), (2.1, 1.95, 1.8), "fur_black"),
        cube((-0.80, -0.55, -1.2), (1.6, 1.35, 0.7), "fur_white"),
    ], rest=(-0.08, 0.0, 0.0)))

    # 7. Head (petite tuxedo skull: black crown/mask, white lower cheeks, glowing emerald slit eyes)
    parts.append(part("Head", "Neck", (0.0, -0.7, -0.8), [
        cube((-1.75, -1.65, -2.1), (3.5, 2.25, 2.7), "fur_black"),
        cube((-1.80, -0.05, -1.95), (3.6, 1.05, 2.4), "fur_white"),
        cube((-1.40, -1.85, -1.65), (2.8, 0.45, 2.0), "fur_black"),
        # Expressive luminous emerald-green cat eyes + crisp vertical slit pupils on front face
        cube((-1.42, -0.94, -2.20), (0.90, 0.78, 0.26), "eye_green"),
        cube((-1.06, -0.88, -2.24), (0.20, 0.66, 0.10), "fur_black"),
        cube((0.52, -0.94, -2.20), (0.90, 0.78, 0.26), "eye_green"),
        cube((0.86, -0.88, -2.24), (0.20, 0.66, 0.10), "fur_black"),
    ], rest=(0.08, 0.0, 0.0)))

    # 8. Snout (short white muzzle, pink nose, whiskers, upper serrated fangs)
    parts.append(part("Snout", "Head", (0.0, 0.2, -2.2), [
        cube((-1.05, -0.45, -1.05), (2.1, 1.05, 1.25), "fur_white"),
        # Tiny dusty-pink nose
        cube((-0.36, -0.42, -1.20), (0.72, 0.42, 0.28), "skin_pink"),
        # Upper serrated teeth (two long canines + jagged inner incisors)
        cube((-0.82, 0.52, -0.98), (0.24, 0.34, 0.24), "teeth_serrated"),
        cube((-0.36, 0.52, -1.02), (0.20, 0.24, 0.20), "teeth_serrated"),
        cube((-0.10, 0.52, -1.02), (0.20, 0.24, 0.20), "teeth_serrated"),
        cube((0.16, 0.52, -1.02), (0.20, 0.24, 0.20), "teeth_serrated"),
        cube((0.58, 0.52, -0.98), (0.24, 0.34, 0.24), "teeth_serrated"),
        # Splayed cat whiskers
        cube((-2.35, -0.10, -0.65), (1.35, 0.12, 0.12), "whisker", rot=(0.0, 0.22, -0.08)),
        cube((-2.25, 0.20, -0.55), (1.25, 0.12, 0.12), "whisker", rot=(0.0, 0.12, 0.10)),
        cube((1.00, -0.10, -0.65), (1.35, 0.12, 0.12), "whisker", rot=(0.0, -0.22, 0.08)),
        cube((1.00, 0.20, -0.55), (1.25, 0.12, 0.12), "whisker", rot=(0.0, -0.12, -0.10)),
    ]))

    # 9. Jaw (hinged white chin + dark oral interior + lower serrated teeth)
    parts.append(part("Jaw", "Head", (0.0, 0.9, -1.7), [
        cube((-0.90, -0.05, -1.35), (1.8, 0.55, 1.55), "fur_white"),
        cube((-0.72, -0.16, -1.25), (1.44, 0.26, 1.35), "inner_mouth"),
        cube((-0.70, -0.34, -1.28), (0.22, 0.28, 0.22), "teeth_serrated"),
        cube((-0.24, -0.30, -1.30), (0.18, 0.22, 0.20), "teeth_serrated"),
        cube((0.06, -0.30, -1.30), (0.18, 0.22, 0.20), "teeth_serrated"),
        cube((0.48, -0.34, -1.28), (0.22, 0.28, 0.22), "teeth_serrated"),
    ]))

    # 10-11. Ears (pointed feline triangles: black outer + pink inner)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        ex = -0.55 if sx < 0 else -0.45
        parts.append(part(f"Ear_{side}", "Head", (sx * 1.15, -1.65, -0.35), [
            cube((ex, -1.15, -0.30), (1.0, 1.25, 0.65), "fur_black"),
            cube((ex + 0.18, -1.65, -0.20), (0.64, 0.65, 0.45), "fur_black"),
            cube((ex + 0.20, -1.05, -0.36), (0.60, 0.90, 0.24), "skin_pink"),
        ], rest=(-0.10, sx * 0.18, sx * 0.16)))

    # 12-15. Front Legs & White-Socked Paws (Chest world y = 19.6; Leg +0.6 -> 20.2; Paw +3.1 -> 23.3; h=0.7 -> 24.0)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"FrontLeg_{side}", "Chest", (sx * 1.12, 0.6, -1.35), [
            cube((-0.52, -0.30, -0.55), (1.04, 3.45, 1.10), "fur_black"),
        ]))
        parts.append(part(f"FrontPaw_{side}", f"FrontLeg_{side}", (0.0, 3.1, 0.0), [
            cube((-0.55, 0.0, -0.95), (1.10, 0.70, 1.35), "fur_white"),
            cube((-0.44, 0.42, -0.82), (0.88, 0.28, 0.90), "skin_pink"),
            cube((-0.42, 0.22, -1.24), (0.20, 0.40, 0.34), "claw_dark"),
            cube((-0.10, 0.22, -1.28), (0.20, 0.40, 0.36), "claw_dark"),
            cube((0.22, 0.22, -1.24), (0.20, 0.40, 0.34), "claw_dark"),
        ]))

    # 16-19. Hind Legs & White-Tipped Feet (Pelvis world y = 19.6; Leg +0.6 -> 20.2; Foot +3.0 -> 23.2; h=0.8 -> 24.0)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"HindLeg_{side}", "Pelvis", (sx * 1.25, 0.6, 0.35), [
            cube((-0.65, -0.45, -0.85), (1.30, 3.55, 1.65), "fur_black"),
        ]))
        parts.append(part(f"HindFoot_{side}", f"HindLeg_{side}", (0.0, 3.0, -0.15), [
            cube((-0.56, 0.0, -1.25), (1.12, 0.80, 1.75), "fur_white"),
            cube((-0.42, 0.25, -1.52), (0.20, 0.45, 0.34), "claw_dark"),
            cube((-0.10, 0.25, -1.56), (0.20, 0.45, 0.38), "claw_dark"),
            cube((0.22, 0.25, -1.52), (0.20, 0.45, 0.34), "claw_dark"),
        ]))

    # 20-23. 4-Segment Slender Tuxedo Tail (black base -> crisp white tip)
    parts.append(part("Tail_1", "Pelvis", (0.0, -0.4, 1.65), [
        cube((-0.44, -0.44, -0.15), (0.88, 0.88, 2.7), "fur_black"),
    ], rest=(0.35, 0.0, 0.0)))
    parts.append(part("Tail_2", "Tail_1", (0.0, 0.0, 2.45), [
        cube((-0.40, -0.40, -0.15), (0.80, 0.80, 2.6), "fur_black"),
    ], rest=(0.25, 0.0, 0.0)))
    parts.append(part("Tail_3", "Tail_2", (0.0, 0.0, 2.35), [
        cube((-0.36, -0.36, -0.10), (0.72, 0.72, 2.5), "fur_black"),
    ], rest=(-0.18, 0.0, 0.0)))
    parts.append(part("Tail_4", "Tail_3", (0.0, 0.0, 2.30), [
        cube((-0.34, -0.34, -0.10), (0.68, 0.68, 2.3), "fur_white"),
    ], rest=(-0.22, 0.0, 0.0)))

    assert len(parts) == 23, f"Expected 23 parts, got {len(parts)}"
    return parts


def pose_template():
    joints = {}
    for p in build_parts():
        entry = {"rot_rad_mc": list(p["rest_rot_rad_mc"])}
        if p["name"] in ("Pelvis", "Hackles_Back", "Hackles_Neck"):
            entry["pos_mc"] = list(p["pivot_mc"])
        joints[p["name"]] = entry
    return joints


def kf(time_sec, overrides):
    pose = pose_template()
    for name, vals in overrides.items():
        if "rot" in vals:
            pose[name]["rot_rad_mc"] = [round(float(x), 4) for x in vals["rot"]]
        if "pos" in vals:
            pose[name]["pos_mc"] = [round(float(x), 3) for x in vals["pos"]]
    return {"time_sec": round(float(time_sec), 4), "joints": pose}


def sit_base_pose():
    """Shared upright sitting cat base pose (grounded neatly on y=24.0)."""
    return {
        "Pelvis": {"pos": (0.0, 22.4, 2.4), "rot": (-0.54, 0.0, 0.0)},
        "SpineMid": {"rot": (-0.14, 0.0, 0.0)},
        "Chest": {"rot": (-0.10, 0.0, 0.0)},
        "Neck": {"rot": (0.50, 0.0, 0.0)},
        "Head": {"rot": (0.16, 0.0, 0.0)},
        "FrontLeg_L": {"rot": (0.76, 0.0, -0.05)},
        "FrontPaw_L": {"rot": (0.02, 0.0, 0.0)},
        "FrontLeg_R": {"rot": (0.76, 0.0, 0.05)},
        "FrontPaw_R": {"rot": (0.02, 0.0, 0.0)},
        "HindLeg_L": {"rot": (-0.75, 0.14, -0.12)},
        "HindFoot_L": {"rot": (1.29, 0.0, 0.0)},
        "HindLeg_R": {"rot": (-0.75, -0.14, 0.12)},
        "HindFoot_R": {"rot": (1.29, 0.0, 0.0)},
    }


def merge_pose(base, extra):
    out = {k: dict(v) for k, v in base.items()}
    for k, v in extra.items():
        if k in out:
            merged = dict(out[k])
            merged.update(v)
            out[k] = merged
        else:
            out[k] = dict(v)
    return out


def build_animations():
    # 1. lie_groom (2.8s loop): lying loaf pose, lifting right paw clearly in front of muzzle to lick it
    groom_frames = []
    for i in range(9):
        t = i * (2.8 / 8.0)
        ph = (i / 8.0) * math.tau
        lick = 0.5 + 0.5 * math.sin(ph * 2.0)
        sway = math.sin(ph)
        groom_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 21.5 + 0.06 * sway, 2.3), "rot": (0.05, 0.0, 0.0)},
            "SpineMid": {"rot": (0.04, -0.08, 0.0)},
            "Chest": {"rot": (-0.16, -0.10, 0.04)},
            "Neck": {"rot": (0.14 + 0.10 * lick, -0.16, -0.06)},
            "Head": {"rot": (0.18 + 0.16 * lick, -0.18, -0.10)},
            "Jaw": {"rot": (0.12 * lick, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.08, -0.20, 0.18 + 0.06 * lick)},
            "Ear_R": {"rot": (-0.08, 0.20, -0.18 - 0.06 * lick)},
            "FrontLeg_L": {"rot": (-1.35, 0.10, -0.08)},
            "FrontPaw_L": {"rot": (1.35, 0.0, 0.0)},
            "FrontLeg_R": {"rot": (-1.18 - 0.18 * lick, -0.26, -0.22)},
            "FrontPaw_R": {"rot": (-0.30 - 0.12 * lick, 0.18, 0.16)},
            "HindLeg_L": {"rot": (-1.35, 0.22, -0.14)},
            "HindFoot_L": {"rot": (1.28, 0.0, 0.0)},
            "HindLeg_R": {"rot": (-1.35, -0.22, 0.14)},
            "HindFoot_R": {"rot": (1.28, 0.0, 0.0)},
            "Tail_1": {"rot": (0.12, 0.42 + 0.10 * sway, 0.0)},
            "Tail_2": {"rot": (0.06, 0.48 + 0.12 * sway, 0.0)},
            "Tail_3": {"rot": (0.04, 0.42 + 0.10 * sway, 0.0)},
            "Tail_4": {"rot": (0.02, 0.35 + 0.10 * sway, 0.0)},
        }))

    # 2. sit_stare (2.4s loop): sitting upright, staring upward with eerie uncanny poise
    sit_base = sit_base_pose()
    stare_frames = []
    for i in range(9):
        t = i * (2.4 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        stare_frames.append(kf(t, merge_pose(sit_base, {
            "Pelvis": {"pos": (0.0, 22.4 + 0.05 * s, 2.4), "rot": (-0.54, 0.0, 0.0)},
            "Neck": {"rot": (0.50 + 0.04 * s, 0.04 * c, 0.0)},
            "Head": {"rot": (0.14 + 0.05 * c, 0.08 * s, 0.05 * c)},
            "Ear_L": {"rot": (-0.05 + 0.08 * max(0.0, s), -0.15, 0.14)},
            "Ear_R": {"rot": (-0.05 + 0.08 * max(0.0, -s), 0.15, -0.14)},
            "Tail_1": {"rot": (0.52, 0.25 + 0.14 * s, 0.0)},
            "Tail_2": {"rot": (0.06, 0.32 + 0.16 * s, 0.0)},
            "Tail_3": {"rot": (0.12, 0.28 + 0.18 * c, 0.0)},
            "Tail_4": {"rot": (0.16, 0.22 + 0.20 * c, 0.0)},
        })))

    # 3. tail_thump (1.4s loop): tense stare, ears angled back, deliberate tail slap warning
    thump_frames = []
    for i in range(9):
        t = i * (1.4 / 8.0)
        ph = (i / 8.0) * math.tau
        # Asymmetric slap: slow rise, sharp snap down onto floor
        lift = max(0.0, math.sin(ph)) ** 0.7
        slap = 0.56 - 0.65 * lift
        thump_frames.append(kf(t, merge_pose(sit_base, {
            "Chest": {"rot": (-0.10, 0.0, 0.0)},
            "Head": {"rot": (0.14, 0.0, 0.05 * math.sin(ph))},
            "Jaw": {"rot": (0.12, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.35, -0.45, 0.42)},
            "Ear_R": {"rot": (-0.35, 0.45, -0.42)},
            "Tail_1": {"rot": (slap, 0.12 * math.cos(ph), 0.0)},
            "Tail_2": {"rot": (0.28 * lift - 0.12, 0.16 * math.cos(ph), 0.0)},
            "Tail_3": {"rot": (0.24 * lift - 0.06, 0.10 * math.cos(ph), 0.0)},
            "Tail_4": {"rot": (0.20 * lift - 0.04, 0.08 * math.cos(ph), 0.0)},
        })))

    # 4. bristle_hiss (1.2s loop): arched Halloween-cat back, flared hackles (rooted!), pinned ears, open serrated jaw
    bristle_frames = []
    for i in range(9):
        t = i * (1.2 / 8.0)
        ph = (i / 8.0) * math.tau
        hiss_pulse = 0.5 + 0.5 * math.sin(ph * 2.0)
        bristle_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 19.2 - 0.12 * hiss_pulse, 2.4), "rot": (-0.28, 0.0, 0.0)},
            "SpineMid": {"rot": (0.36, 0.0, 0.0)},
            "Hackles_Back": {"pos": (0.0, -1.62, -1.1), "rot": (-0.22, 0.0, 0.0)},
            "Chest": {"rot": (0.26, 0.0, 0.0)},
            "Hackles_Neck": {"pos": (0.0, -1.68, -1.0), "rot": (-0.28, 0.0, 0.0)},
            "Neck": {"rot": (-0.34, 0.0, 0.0)},
            "Head": {"rot": (-0.12 + 0.06 * hiss_pulse, 0.04 * math.sin(ph), 0.0)},
            "Jaw": {"rot": (0.58 + 0.12 * hiss_pulse, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.52, -0.68, 0.72)},
            "Ear_R": {"rot": (-0.52, 0.68, -0.72)},
            "FrontLeg_L": {"rot": (-0.22, 0.0, -0.14)},
            "FrontPaw_L": {"rot": (0.20, 0.0, 0.0)},
            "FrontLeg_R": {"rot": (-0.22, 0.0, 0.14)},
            "FrontPaw_R": {"rot": (0.20, 0.0, 0.0)},
            "HindLeg_L": {"rot": (0.20, 0.0, -0.12)},
            "HindFoot_L": {"rot": (0.08, 0.0, 0.0)},
            "HindLeg_R": {"rot": (0.20, 0.0, 0.12)},
            "HindFoot_R": {"rot": (0.08, 0.0, 0.0)},
            "Tail_1": {"rot": (1.18, 0.06 * math.sin(ph), 0.0)},
            "Tail_2": {"rot": (0.38, -0.06 * math.sin(ph), 0.0)},
            "Tail_3": {"rot": (0.14, 0.05 * math.cos(ph), 0.0)},
            "Tail_4": {"rot": (0.08, 0.04 * math.cos(ph), 0.0)},
        }))

    # 5. talk_read (1.8s non-loop): uncanny sitting speech/psychic reading exposing serrated teeth
    talk_frames = []
    talk_steps = [
        (0.0, 0.04, 0.0),
        (0.22, 0.34, -0.08),
        (0.45, 0.12, 0.06),
        (0.72, 0.42, -0.10),
        (0.98, 0.14, 0.08),
        (1.25, 0.36, -0.05),
        (1.52, 0.18, 0.04),
        (1.80, 0.04, 0.0),
    ]
    for t, jaw_open, head_tilt in talk_steps:
        talk_frames.append(kf(t, merge_pose(sit_base, {
            "Neck": {"rot": (0.48, head_tilt * 0.4, head_tilt * 0.5)},
            "Head": {"rot": (0.12, head_tilt * 0.7, head_tilt)},
            "Jaw": {"rot": (jaw_open, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.06, -0.14, 0.12 + jaw_open * 0.12)},
            "Ear_R": {"rot": (-0.06, 0.14, -0.12 - jaw_open * 0.12)},
            "Tail_1": {"rot": (0.52, 0.22, 0.0)},
            "Tail_2": {"rot": (0.10, 0.28, 0.0)},
            "Tail_3": {"rot": (0.16, 0.26, 0.0)},
            "Tail_4": {"rot": (0.20, 0.20, 0.0)},
        })))

    # 6. scratch_lunge (0.9s non-loop): sudden ferocious claw swipe + serrated bite
    scratch_frames = [
        kf(0.0, merge_pose(sit_base, {})),
        kf(0.16, {
            "Pelvis": {"pos": (0.0, 19.8, 2.8), "rot": (-0.18, 0.0, 0.0)},
            "SpineMid": {"rot": (0.22, 0.0, 0.0)},
            "Hackles_Back": {"pos": (0.0, -1.60, -1.1)},
            "Chest": {"rot": (-0.28, 0.0, 0.0)},
            "Hackles_Neck": {"pos": (0.0, -1.65, -1.0)},
            "Head": {"rot": (-0.12, 0.0, 0.0)},
            "Jaw": {"rot": (0.64, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.50, -0.65, 0.68)},
            "Ear_R": {"rot": (-0.50, 0.65, -0.68)},
            "FrontLeg_R": {"rot": (-1.35, -0.25, 0.22)},
            "FrontPaw_R": {"rot": (0.35, 0.0, 0.0)},
            "Tail_1": {"rot": (1.05, 0.0, 0.0)},
        }),
        kf(0.36, {
            "Pelvis": {"pos": (0.0, 18.8, 0.8), "rot": (0.14, 0.0, 0.0)},
            "SpineMid": {"rot": (-0.12, -0.14, 0.0)},
            "Hackles_Back": {"pos": (0.0, -1.62, -1.1)},
            "Chest": {"rot": (-0.22, 0.16, 0.0)},
            "Hackles_Neck": {"pos": (0.0, -1.68, -1.0)},
            "Head": {"rot": (0.18, 0.0, 0.08)},
            "Jaw": {"rot": (0.72, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.55, -0.70, 0.72)},
            "Ear_R": {"rot": (-0.55, 0.70, -0.72)},
            "FrontLeg_R": {"rot": (-0.55, 0.22, -0.15)},
            "FrontPaw_R": {"rot": (0.55, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-1.25, 0.22, -0.18)},
            "FrontPaw_L": {"rot": (0.30, 0.0, 0.0)},
            "Tail_1": {"rot": (1.15, 0.16, 0.0)},
        }),
        kf(0.62, {
            "Pelvis": {"pos": (0.0, 19.4, 1.8), "rot": (-0.10, 0.0, 0.0)},
            "SpineMid": {"rot": (0.18, 0.10, 0.0)},
            "Hackles_Back": {"pos": (0.0, -1.60, -1.1)},
            "Chest": {"rot": (0.10, -0.10, 0.0)},
            "Hackles_Neck": {"pos": (0.0, -1.65, -1.0)},
            "Head": {"rot": (0.06, 0.0, -0.06)},
            "Jaw": {"rot": (0.48, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-0.52, -0.18, 0.12)},
            "FrontPaw_L": {"rot": (0.50, 0.0, 0.0)},
            "Tail_1": {"rot": (0.95, -0.18, 0.0)},
        }),
        kf(0.90, merge_pose(sit_base, {})),
    ]

    return {
        "lie_groom": {"loop": True, "keyframes": groom_frames},
        "sit_stare": {"loop": True, "keyframes": stare_frames},
        "tail_thump": {"loop": True, "keyframes": thump_frames},
        "bristle_hiss": {"loop": True, "keyframes": bristle_frames},
        "talk_read": {"loop": False, "keyframes": talk_frames},
        "scratch_lunge": {"loop": False, "keyframes": scratch_frames},
    }


def spawn_egg():
    """16x16 tuxedo-cat spawn egg: sleek black crown, crisp white chest bib, emerald green eyes."""
    rng = random.Random(2626)
    fur_black = (22, 22, 28)
    fur_mid = (40, 40, 48)
    fur_white = (242, 240, 236)
    white_shade = (212, 210, 206)
    green_eye = (76, 240, 118)
    nose_pink = (214, 146, 154)
    outline = (10, 10, 14)

    inside = set()
    for y in range(16):
        for x in range(16):
            t = (y - 1) / 14.0
            rx = 5.1 * (0.68 + 0.32 * min(1.0, t * 1.5))
            if ((x + 0.5 - 8) / rx) ** 2 + ((y + 0.5 - 8.6) / 6.7) ** 2 <= 1:
                inside.add((x, y))

    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y in inside:
        edge = any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            col = outline
        elif y >= 10 or (y >= 8 and 6 <= x <= 9):
            col = white_shade if (x + y) % 5 == 0 else fur_white
        else:
            col = fur_mid if (x + y + rng.randrange(2)) % 4 == 0 and y < 7 else fur_black
        image.putpixel((x, y), col + (255,))

    # Cat ear tips on top of egg
    for ex, ey in ((4, 3), (5, 2), (10, 2), (11, 3)):
        image.putpixel((ex, ey), fur_black + (255,))
    # Glowing emerald cat eyes & tiny pink nose
    for ex, ey in ((6, 7), (9, 7)):
        image.putpixel((ex, ey), green_eye + (255,))
    image.putpixel((7, 9), nose_pink + (255,))
    image.putpixel((8, 9), nose_pink + (255,))

    folder = ASSETS / "textures/item/monsters"
    folder.mkdir(parents=True, exist_ok=True)
    image.save(folder / "samantha_spawn_egg.png", optimize=True)

    m_path = ASSETS / "models/item/monsters/samantha_spawn_egg.json"
    m_path.parent.mkdir(parents=True, exist_ok=True)
    m_path.write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "noclip_backrooms:item/monsters/samantha_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")

    i_path = ASSETS / "items/samantha_spawn_egg.json"
    i_path.parent.mkdir(parents=True, exist_ok=True)
    i_path.write_text(json.dumps({
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/samantha_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")


def main():
    build_textures()
    spec = {
        "entity_id": "noclip_backrooms:samantha",
        "display_name_zh_tw": "薩曼莎",
        "display_name_en_us": "Samantha",
        "texture_atlas": {
            "file": "samantha.png",
            "width": ATLAS_W,
            "height": ATLAS_H,
            "regions": {k: {"u": v[0], "v": v[1], "w": v[2], "h": v[3]} for k, v in REGIONS.items()},
        },
        "parts": build_parts(),
        "animations": build_animations(),
    }
    text = json.dumps(spec, indent=2, ensure_ascii=False) + "\n"
    SPEC_OUT.parent.mkdir(parents=True, exist_ok=True)
    SPEC_OUT.write_text(text, encoding="utf8")
    ART.mkdir(parents=True, exist_ok=True)
    ART_SPEC_OUT.write_text(text, encoding="utf8")
    spawn_egg()
    parts = spec["parts"]
    cubes = sum(len(p["cubes"]) for p in parts)
    print(f"Samantha: {len(parts)} joints, {cubes} cubes, {len(spec['animations'])} animations -> {SPEC_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
