"""Generates Entity 24 ("Death Rat" / 屍鼠) 512x512 texture atlases (common, hairless, trapper + glow layer),
Route A BoxRig spec (23 articulated joints, sculpted boxes, 6 smooth 24fps clips),
and 16x16 spawn egg assets.

Pure Python + Pillow (no numpy required).
Run: py -3 tools/make_death_rat.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
ART = ROOT / "art/monsters/death_rat"
SPEC_OUT = ASSETS / "monsters/death_rat.json"
ART_SPEC_OUT = ART / "death_rat_minecraft_spec.json"
TEX_DIR = ASSETS / "textures/entity"

ATLAS_W = 512
ATLAS_H = 512
TILE_SIZE = 152
REGIONS = {
    "fur_body": (8, 8, TILE_SIZE, TILE_SIZE),
    "fur_belly": (180, 8, TILE_SIZE, TILE_SIZE),
    "skin_pink": (352, 8, TILE_SIZE, TILE_SIZE),
    "tail_rings": (8, 180, TILE_SIZE, TILE_SIZE),
    "horn_brown": (180, 180, TILE_SIZE, TILE_SIZE),
    "horn_tip": (352, 180, TILE_SIZE, TILE_SIZE),
    "eye": (8, 352, TILE_SIZE, TILE_SIZE),
    "inner_mouth": (180, 352, TILE_SIZE, TILE_SIZE),
    "claw_dark": (352, 352, TILE_SIZE, TILE_SIZE),
}


def clamp_u8(v):
    return 0 if v < 0 else (255 if v > 255 else int(round(v)))


def make_tile(
    seed,
    base_rgb,
    delta_rgb,
    fur=False,
    skin=False,
    ringed=False,
    keratin=False,
    glow_tip=False,
    rodent_eye=False,
    mouth=False,
):
    rng = random.Random(seed)
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE))
    px = img.load()
    ph1 = rng.uniform(0.0, math.tau)
    ph2 = rng.uniform(0.0, math.tau)
    col_bias = [rng.uniform(-0.22, 0.22) for _ in range(TILE_SIZE)]
    row_bias = [rng.uniform(-0.18, 0.18) for _ in range(TILE_SIZE)]

    for y in range(TILE_SIZE):
        ny = y / TILE_SIZE
        for x in range(TILE_SIZE):
            nx = x / TILE_SIZE
            macro = (
                math.sin(x * 0.08 + ph1) * 0.24
                + math.cos(y * 0.10 + ph2) * 0.24
                + math.sin((x + y) * 0.055) * 0.16
            )
            fine = rng.uniform(-0.14, 0.14)
            t = 0.5 + macro * 0.35 + fine

            if fur:
                # Coarse, matted rodent hair strands running lengthwise
                strand = math.sin(x * 0.52 + math.sin(y * 0.15) * 1.8) * 0.16
                clump = math.sin(y * 0.19 + col_bias[x] * 3.0) * 0.12
                t += strand + clump + col_bias[x] * 0.55
            elif skin:
                # Wrinkled bare rodent skin with subtle pores and creases
                crease = math.sin(y * 0.26 + math.sin(x * 0.12) * 1.4) * 0.18
                pore = -0.18 if ((x * 7 + y * 13) % 29 == 0) else 0.0
                t += crease + pore + row_bias[y] * 0.4
            elif ringed:
                # Annulated scaly rat tail rings
                ring_y = (y % 10) / 10.0
                ridge = math.sin(ring_y * math.pi) * 0.34 - 0.12
                scale_x = math.sin(x * 0.65 + (y // 10) * 1.2) * 0.10
                t += ridge + scale_x + row_bias[y] * 0.25
            elif keratin:
                # Gnarled ridged brown horn keratin
                ridge = math.sin(y * 0.38 + math.sin(x * 0.18) * 1.1) * 0.22
                grain = col_bias[x] * 0.65
                t += ridge + grain
            elif glow_tip:
                # Intense crimson glowing horn-tip gradient with hot vein core
                cx = abs(nx - 0.5) * 2.0
                cy = abs(ny - 0.5) * 2.0
                core = max(0.0, 1.0 - (cx * 0.55 + cy * 0.55))
                pulse = 0.10 * math.sin(x * 0.3) * math.cos(y * 0.3)
                t = 0.38 + core * 0.58 + pulse + fine * 0.25
            elif rodent_eye:
                # Beady obsidian rodent eye with unsettling crimson iris glint
                cx = (x - TILE_SIZE * 0.5) / (TILE_SIZE * 0.5)
                cy = (y - TILE_SIZE * 0.5) / (TILE_SIZE * 0.5)
                r = math.hypot(cx, cy)
                if r < 0.45:
                    t = 0.06 + fine * 0.08
                elif r < 0.78:
                    t = 0.82 + math.sin(math.atan2(cy, cx) * 12.0) * 0.10
                else:
                    t = 0.28 + fine * 0.15
                if math.hypot(cx + 0.22, cy + 0.22) < 0.12:
                    t = 1.0
            elif mouth:
                # Dark fleshy gums with pale bone/tooth edge streaks
                t = 0.35 + math.sin(y * 0.25) * 0.15 + fine * 0.4

            t = max(0.0, min(1.0, t))
            r_c = clamp_u8(base_rgb[0] + (delta_rgb[0] - base_rgb[0]) * t)
            g_c = clamp_u8(base_rgb[1] + (delta_rgb[1] - base_rgb[1]) * t)
            b_c = clamp_u8(base_rgb[2] + (delta_rgb[2] - base_rgb[2]) * t)
            px[x, y] = (r_c, g_c, b_c)
    return img


def build_variant_atlas(variant):
    if variant == "common":
        seed_off = 2400
        tiles = {
            "fur_body": make_tile(seed_off + 1, (16, 15, 18), (44, 41, 46), fur=True),
            "fur_belly": make_tile(seed_off + 2, (36, 33, 36), (72, 66, 70), fur=True),
            "skin_pink": make_tile(seed_off + 3, (112, 74, 78), (168, 114, 118), skin=True),
            "tail_rings": make_tile(seed_off + 4, (82, 58, 62), (132, 92, 96), ringed=True),
            "horn_brown": make_tile(seed_off + 5, (58, 34, 18), (112, 68, 36), keratin=True),
            "horn_tip": make_tile(seed_off + 6, (132, 14, 18), (255, 58, 42), glow_tip=True),
            "eye": make_tile(seed_off + 7, (10, 8, 10), (225, 42, 38), rodent_eye=True),
            "inner_mouth": make_tile(seed_off + 8, (88, 28, 34), (176, 158, 134), mouth=True),
            "claw_dark": make_tile(seed_off + 9, (32, 28, 28), (78, 70, 66), keratin=True),
        }
    elif variant == "hairless":
        # Level 2 heat-adapted hairless Death Rat: bare wrinkled grey-pink hide, scorched horns
        seed_off = 2500
        tiles = {
            "fur_body": make_tile(seed_off + 1, (116, 86, 86), (174, 132, 128), skin=True),
            "fur_belly": make_tile(seed_off + 2, (142, 106, 102), (196, 152, 144), skin=True),
            "skin_pink": make_tile(seed_off + 3, (138, 84, 86), (198, 128, 126), skin=True),
            "tail_rings": make_tile(seed_off + 4, (110, 74, 74), (164, 112, 108), ringed=True),
            "horn_brown": make_tile(seed_off + 5, (48, 26, 16), (94, 52, 28), keratin=True),
            "horn_tip": make_tile(seed_off + 6, (165, 22, 12), (255, 88, 36), glow_tip=True),
            "eye": make_tile(seed_off + 7, (12, 8, 8), (240, 62, 32), rodent_eye=True),
            "inner_mouth": make_tile(seed_off + 8, (96, 30, 34), (188, 168, 142), mouth=True),
            "claw_dark": make_tile(seed_off + 9, (38, 30, 28), (88, 72, 68), keratin=True),
        }
    else:
        # Rare cunning Trapper variant: soot-black scarred coat, heavier umber horns, bright crimson tips
        seed_off = 2600
        tiles = {
            "fur_body": make_tile(seed_off + 1, (10, 10, 13), (34, 30, 36), fur=True),
            "fur_belly": make_tile(seed_off + 2, (28, 22, 24), (58, 44, 48), fur=True),
            "skin_pink": make_tile(seed_off + 3, (92, 56, 60), (144, 90, 94), skin=True),
            "tail_rings": make_tile(seed_off + 4, (64, 44, 48), (108, 72, 76), ringed=True),
            "horn_brown": make_tile(seed_off + 5, (46, 24, 14), (92, 48, 26), keratin=True),
            "horn_tip": make_tile(seed_off + 6, (168, 12, 20), (255, 42, 48), glow_tip=True),
            "eye": make_tile(seed_off + 7, (8, 6, 8), (255, 36, 40), rodent_eye=True),
            "inner_mouth": make_tile(seed_off + 8, (82, 22, 28), (180, 162, 138), mouth=True),
            "claw_dark": make_tile(seed_off + 9, (24, 20, 22), (66, 56, 56), keratin=True),
        }

    atlas = Image.new("RGBA", (ATLAS_W, ATLAS_H), (14, 12, 14, 255))
    for name, (u, v, _w, _h) in REGIONS.items():
        atlas.paste(tiles[name].convert("RGBA"), (u, v))
    return atlas, tiles


def build_textures():
    TEX_DIR.mkdir(parents=True, exist_ok=True)
    ART.mkdir(parents=True, exist_ok=True)

    common_atlas, common_tiles = build_variant_atlas("common")
    common_atlas.save(TEX_DIR / "death_rat.png", optimize=True)
    common_atlas.save(ART / "death_rat.png", optimize=True)

    hairless_atlas, _ = build_variant_atlas("hairless")
    hairless_atlas.save(TEX_DIR / "death_rat_hairless.png", optimize=True)
    hairless_atlas.save(ART / "death_rat_hairless.png", optimize=True)

    trapper_atlas, _ = build_variant_atlas("trapper")
    trapper_atlas.save(TEX_DIR / "death_rat_trapper.png", optimize=True)

    # Emissive glow layer: bright red glowing horn tips + faint crimson eye glint
    glow = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    hu, hv, _, _ = REGIONS["horn_tip"]
    tip_src = common_tiles["horn_tip"].convert("RGBA")
    tpx = tip_src.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            r, g, b, _ = tpx[x, y]
            tpx[x, y] = (clamp_u8(r * 1.05), clamp_u8(g * 0.72), clamp_u8(b * 0.72), 255)
    glow.paste(tip_src, (hu, hv))

    eu, ev, _, _ = REGIONS["eye"]
    eye_src = common_tiles["eye"].convert("RGBA")
    epx = eye_src.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            r, g, b, _ = epx[x, y]
            if r < 90:
                epx[x, y] = (0, 0, 0, 0)
            else:
                epx[x, y] = (clamp_u8(r * 0.85), clamp_u8(g * 0.45), clamp_u8(b * 0.45), 210)
    glow.paste(eye_src, (eu, ev))

    glow.save(TEX_DIR / "death_rat_glow.png", optimize=True)
    glow.save(ART / "death_rat_glow.png", optimize=True)


def cube(origin, size, region="fur_body", rot=None, offset=None):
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
    parts = []

    # 1. Pelvis (root at y=19.8 so HindFoot bottom sits cleanly at y=24.0)
    parts.append(part("Pelvis", "root", (0.0, 19.8, 2.5), [
        cube((-2.35, -1.9, -2.0), (4.7, 3.6, 4.4), "fur_body"),
        cube((-1.95, 0.8, -1.7), (3.9, 1.15, 3.7), "fur_belly"),
        cube((-1.65, -2.25, -1.3), (3.3, 0.75, 3.2), "fur_body"),
    ]))

    # 2. SpineMid (arched rodent lower-mid torso)
    parts.append(part("SpineMid", "Pelvis", (0.0, -0.2, -1.8), [
        cube((-2.15, -2.25, -3.1), (4.3, 3.85, 3.4), "fur_body"),
        cube((-1.75, 0.75, -2.85), (3.5, 1.05, 3.0), "fur_belly"),
        cube((-1.45, -2.65, -2.6), (2.9, 0.75, 2.6), "fur_body"),
    ]))

    # 3. Chest (world y = 19.9, shoulders and ribcage)
    parts.append(part("Chest", "SpineMid", (0.0, 0.3, -2.9), [
        cube((-1.95, -1.95, -3.1), (3.9, 3.45, 3.3), "fur_body"),
        cube((-1.55, 0.65, -2.85), (3.1, 1.0, 2.9), "fur_belly"),
        cube((-1.40, -2.25, -2.3), (2.8, 0.65, 2.2), "fur_body"),
    ]))

    # 4. Neck
    parts.append(part("Neck", "Chest", (0.0, -0.45, -2.9), [
        cube((-1.45, -1.25, -1.7), (2.9, 2.55, 2.0), "fur_body"),
        cube((-1.10, 0.65, -1.55), (2.2, 0.75, 1.65), "fur_belly"),
    ], rest=(-0.06, 0.0, 0.0)))

    # 5. Head (long rodent cranium + cheek tufts + dark crimson-glint eyes)
    parts.append(part("Head", "Neck", (0.0, -0.3, -1.5), [
        cube((-1.75, -1.55, -2.7), (3.5, 2.75, 2.9), "fur_body"),
        cube((-1.95, -0.45, -2.2), (3.9, 1.55, 2.2), "fur_body"),
        cube((-1.35, -1.80, -2.2), (2.7, 0.55, 2.2), "fur_body"),
        # Beady eyes
        cube((-1.88, -0.95, -2.15), (0.28, 0.75, 0.80), "eye"),
        cube((1.60, -0.95, -2.15), (0.28, 0.75, 0.80), "eye"),
    ], rest=(0.10, 0.0, 0.0)))

    # 6. Snout (tapered muzzle, pink twitching nose, whisker bars, upper incisors)
    parts.append(part("Snout", "Head", (0.0, -0.15, -2.6), [
        cube((-1.15, -0.75, -1.95), (2.3, 1.45, 2.15), "fur_body"),
        cube((-0.78, -0.55, -2.85), (1.56, 1.05, 1.15), "fur_body"),
        cube((-0.46, -0.45, -3.22), (0.92, 0.65, 0.50), "skin_pink"),
        # Upper bucktooth incisors
        cube((-0.42, 0.42, -2.75), (0.34, 0.48, 0.28), "inner_mouth"),
        cube((0.08, 0.42, -2.75), (0.34, 0.48, 0.28), "inner_mouth"),
        # Whisker tufts
        cube((-2.15, -0.10, -2.20), (1.10, 0.14, 0.16), "claw_dark", rot=(0.0, 0.26, -0.08)),
        cube((-2.05, 0.22, -2.05), (1.00, 0.14, 0.16), "claw_dark", rot=(0.0, 0.14, 0.10)),
        cube((1.05, -0.10, -2.20), (1.10, 0.14, 0.16), "claw_dark", rot=(0.0, -0.26, 0.08)),
        cube((1.05, 0.22, -2.05), (1.00, 0.14, 0.16), "claw_dark", rot=(0.0, -0.14, -0.10)),
    ]))

    # 7. Jaw (hinged lower mandible + teeth)
    parts.append(part("Jaw", "Head", (0.0, 0.65, -2.2), [
        cube((-0.90, -0.10, -2.10), (1.80, 0.68, 2.25), "fur_belly"),
        cube((-0.65, -0.18, -1.95), (1.30, 0.30, 1.80), "inner_mouth"),
        cube((-0.34, -0.42, -2.02), (0.28, 0.35, 0.24), "inner_mouth"),
        cube((0.06, -0.42, -2.02), (0.28, 0.35, 0.24), "inner_mouth"),
    ]))

    # 8-9. Ears (large rounded papery rat ears, angled slightly outward)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        ex = -1.15 if sx < 0 else -0.15
        parts.append(part(f"Ear_{side}", "Head", (sx * 1.45, -1.35, -0.45), [
            cube((ex, -1.55, -0.30), (1.30, 1.65, 0.42), "skin_pink"),
            cube((ex + 0.15, -1.35, -0.12), (1.00, 1.25, 0.30), "fur_body"),
        ], rest=(-0.18, sx * 0.24, sx * 0.30)))

    # 10-11. Signature Strange Brown Horns with Glowing Red Tips!
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"Horn_{side}", "Head", (sx * 0.88, -1.55, -1.45), [
            # Sturdy gnarled brown base
            cube((-0.44, -1.55, -0.44), (0.88, 1.75, 0.88), "horn_brown"),
            # Mid curved brown segment (overlaps cleanly with base)
            cube((-0.34, -1.50, -0.34), (0.68, 1.70, 0.68), "horn_brown",
                 rot=(0.34, 0.0, sx * 0.16), offset=(sx * 0.10, -1.35, -0.04)),
            # Tapered glowing crimson horn tip
            cube((-0.26, -1.30, -0.26), (0.52, 1.45, 0.52), "horn_tip",
                 rot=(0.58, 0.0, sx * 0.24), offset=(sx * 0.28, -2.55, -0.48)),
        ], rest=(0.12, sx * 0.10, sx * 0.22)))

    # 12-15. Front Legs & Claws (Chest world y = 19.9; Leg at +0.7 -> 20.6; Paw at +2.5 -> 23.1; box h=0.9 -> 24.0)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"FrontLeg_{side}", "Chest", (sx * 1.42, 0.7, -1.45), [
            cube((-0.58, -0.35, -0.65), (1.16, 2.95, 1.30), "fur_body"),
        ]))
        parts.append(part(f"FrontPaw_{side}", f"FrontLeg_{side}", (0.0, 2.5, 0.0), [
            cube((-0.55, 0.0, -1.15), (1.10, 0.90, 1.55), "skin_pink"),
            cube((-0.48, 0.25, -1.65), (0.24, 0.55, 0.60), "claw_dark"),
            cube((-0.12, 0.25, -1.72), (0.24, 0.55, 0.68), "claw_dark"),
            cube((0.24, 0.25, -1.65), (0.24, 0.55, 0.60), "claw_dark"),
        ]))

    # 16-19. Hind Legs & Long Feet (Pelvis world y = 19.8; Leg at +0.7 -> 20.5; Foot at +2.4 -> 22.9; box h=1.1 -> 24.0)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"HindLeg_{side}", "Pelvis", (sx * 1.72, 0.7, 0.35), [
            cube((-0.80, -0.65, -1.05), (1.60, 3.20, 2.15), "fur_body"),
        ]))
        parts.append(part(f"HindFoot_{side}", f"HindLeg_{side}", (0.0, 2.4, -0.25), [
            cube((-0.65, 0.0, -1.75), (1.30, 1.10, 2.40), "skin_pink"),
            cube((-0.58, 0.35, -2.35), (0.28, 0.65, 0.72), "claw_dark"),
            cube((-0.14, 0.35, -2.42), (0.28, 0.65, 0.78), "claw_dark"),
            cube((0.30, 0.35, -2.35), (0.28, 0.65, 0.72), "claw_dark"),
        ]))

    # 20-23. 4-Segment Long Ringed Rodent Tail (arched gently above floor y=24.0)
    parts.append(part("Tail_1", "Pelvis", (0.0, -0.25, 2.2), [
        cube((-0.68, -0.68, -0.2), (1.36, 1.36, 3.6), "tail_rings"),
    ], rest=(0.24, 0.0, 0.0)))
    parts.append(part("Tail_2", "Tail_1", (0.0, 0.0, 3.25), [
        cube((-0.52, -0.52, -0.15), (1.04, 1.04, 3.5), "tail_rings"),
    ], rest=(0.14, 0.0, 0.0)))
    parts.append(part("Tail_3", "Tail_2", (0.0, 0.0, 3.20), [
        cube((-0.38, -0.38, -0.15), (0.76, 0.76, 3.4), "tail_rings"),
    ], rest=(-0.10, 0.0, 0.0)))
    parts.append(part("Tail_4", "Tail_3", (0.0, 0.0, 3.10), [
        cube((-0.26, -0.26, -0.10), (0.52, 0.52, 3.2), "tail_rings"),
    ], rest=(-0.18, 0.0, 0.0)))

    return parts


def pose_template():
    joints = {}
    for p in build_parts():
        entry = {"rot_rad_mc": list(p["rest_rot_rad_mc"])}
        if p["name"] == "Pelvis":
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


def build_animations():
    # 1. idle_sniff (2.0s loop): breathing, nose twitch, ear flick, gentle tail sway
    idle_frames = []
    for i in range(9):
        t = i * (2.0 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        twitch = math.sin(ph * 3.0)
        idle_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 19.8 + 0.12 * s, 2.5), "rot": (0.02 * s, 0.0, 0.0)},
            "SpineMid": {"rot": (0.04 * s, 0.02 * c, 0.0)},
            "Chest": {"rot": (-0.04 * s, 0.0, 0.0)},
            "Neck": {"rot": (-0.06 + 0.05 * s, 0.06 * c, 0.0)},
            "Head": {"rot": (0.10 + 0.08 * twitch, 0.10 * s, 0.04 * c)},
            "Snout": {"rot": (0.10 * math.sin(ph * 4.0), 0.05 * twitch, 0.0)},
            "Jaw": {"rot": (0.04 + 0.04 * max(0.0, twitch), 0.0, 0.0)},
            "Ear_L": {"rot": (-0.18 + 0.12 * max(0.0, twitch), -0.28, 0.34 + 0.10 * s)},
            "Ear_R": {"rot": (-0.18 + 0.12 * max(0.0, -twitch), 0.28, -0.34 - 0.10 * s)},
            "Tail_1": {"rot": (0.24 + 0.04 * c, 0.14 * s, 0.0)},
            "Tail_2": {"rot": (0.14, 0.18 * s, 0.0)},
            "Tail_3": {"rot": (-0.10, 0.16 * c, 0.0)},
            "Tail_4": {"rot": (-0.18, 0.14 * c, 0.0)},
        }))

    # 2. scurry_run (0.64s loop): fast low-slung bounding rodent gallop
    scurry_frames = []
    for i in range(9):
        t = i * (0.64 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        scurry_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 19.6 - 0.55 * abs(s), 2.5 + 0.35 * c), "rot": (-0.16 * s, 0.06 * c, 0.0)},
            "SpineMid": {"rot": (0.26 * s, -0.10 * c, 0.0)},
            "Chest": {"rot": (0.16 * s, 0.08 * c, 0.0)},
            "Neck": {"rot": (-0.12 - 0.10 * s, 0.0, 0.0)},
            "Head": {"rot": (0.06 + 0.08 * c, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-0.75 * s - 0.15, 0.0, -0.06)},
            "FrontPaw_L": {"rot": (0.45 * max(0.0, s), 0.0, 0.0)},
            "FrontLeg_R": {"rot": (-0.75 * math.sin(ph + 0.7) - 0.15, 0.0, 0.06)},
            "FrontPaw_R": {"rot": (0.45 * max(0.0, math.sin(ph + 0.7)), 0.0, 0.0)},
            "HindLeg_L": {"rot": (0.78 * s, 0.0, -0.06)},
            "HindFoot_L": {"rot": (-0.40 * min(0.0, s), 0.0, 0.0)},
            "HindLeg_R": {"rot": (0.78 * math.sin(ph + 0.65), 0.0, 0.06)},
            "HindFoot_R": {"rot": (-0.40 * min(0.0, math.sin(ph + 0.65)), 0.0, 0.0)},
            "Tail_1": {"rot": (0.36 + 0.06 * s, 0.24 * c, 0.0)},
            "Tail_2": {"rot": (0.18, 0.28 * s, 0.0)},
            "Tail_3": {"rot": (-0.06, -0.26 * s, 0.0)},
            "Tail_4": {"rot": (-0.12, -0.24 * c, 0.0)},
        }))

    # 3. screech_event (1.4s non-loop): rears up onto hind legs, arches back, opens jaw wide to shriek
    screech_frames = [
        kf(0.0, {}),
        kf(0.22, {
            "Pelvis": {"pos": (0.0, 19.9, 2.8), "rot": (-0.32, 0.0, 0.0)},
            "SpineMid": {"rot": (-0.20, 0.0, 0.0)},
            "Chest": {"rot": (-0.16, 0.0, 0.0)},
            "Neck": {"rot": (-0.14, 0.0, 0.0)},
            "Head": {"rot": (-0.10, 0.0, 0.0)},
            "Jaw": {"rot": (0.58, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-0.35, 0.0, -0.22)},
            "FrontLeg_R": {"rot": (-0.35, 0.0, 0.22)},
            "HindLeg_L": {"rot": (0.30, 0.0, 0.0)},
            "HindLeg_R": {"rot": (0.30, 0.0, 0.0)},
            "Tail_1": {"rot": (0.64, 0.0, 0.0)},
            "Tail_2": {"rot": (0.24, 0.0, 0.0)},
        }),
        kf(0.55, {
            "Pelvis": {"pos": (0.0, 19.8, 2.9), "rot": (-0.42, 0.05, 0.0)},
            "SpineMid": {"rot": (-0.24, -0.05, 0.0)},
            "Chest": {"rot": (-0.18, 0.0, 0.0)},
            "Neck": {"rot": (-0.14, 0.06, 0.0)},
            "Head": {"rot": (-0.12, 0.08, -0.08)},
            "Jaw": {"rot": (0.82, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.42, -0.40, -0.45)},
            "Ear_R": {"rot": (-0.42, 0.40, 0.45)},
            "FrontLeg_L": {"rot": (-0.48, 0.0, -0.35)},
            "FrontPaw_L": {"rot": (0.35, 0.0, 0.0)},
            "FrontLeg_R": {"rot": (-0.48, 0.0, 0.35)},
            "FrontPaw_R": {"rot": (0.35, 0.0, 0.0)},
            "HindLeg_L": {"rot": (0.40, 0.0, -0.06)},
            "HindLeg_R": {"rot": (0.40, 0.0, 0.06)},
            "Tail_1": {"rot": (0.76, 0.14, 0.0)},
            "Tail_2": {"rot": (0.28, -0.18, 0.0)},
            "Tail_3": {"rot": (-0.12, -0.16, 0.0)},
        }),
        kf(0.95, {
            "Pelvis": {"pos": (0.0, 19.85, 2.85), "rot": (-0.38, -0.05, 0.0)},
            "SpineMid": {"rot": (-0.22, 0.05, 0.0)},
            "Chest": {"rot": (-0.16, 0.0, 0.0)},
            "Neck": {"rot": (-0.12, -0.06, 0.0)},
            "Head": {"rot": (-0.10, -0.08, 0.08)},
            "Jaw": {"rot": (0.74, 0.0, 0.0)},
            "Ear_L": {"rot": (-0.38, -0.36, -0.42)},
            "Ear_R": {"rot": (-0.38, 0.36, 0.42)},
            "FrontLeg_L": {"rot": (-0.44, 0.0, -0.32)},
            "FrontLeg_R": {"rot": (-0.44, 0.0, 0.32)},
            "HindLeg_L": {"rot": (0.36, 0.0, -0.05)},
            "HindLeg_R": {"rot": (0.36, 0.0, 0.05)},
            "Tail_1": {"rot": (0.72, -0.14, 0.0)},
            "Tail_2": {"rot": (0.26, 0.18, 0.0)},
        }),
        kf(1.40, {}),
    ]

    # 4. lunge_bite (0.85s non-loop): coils back, snaps forward with wide jaws, recovers
    lunge_frames = [
        kf(0.0, {}),
        kf(0.18, {
            "Pelvis": {"pos": (0.0, 20.3, 3.6), "rot": (0.16, 0.0, 0.0)},
            "SpineMid": {"rot": (0.22, 0.0, 0.0)},
            "Chest": {"rot": (0.12, 0.0, 0.0)},
            "Head": {"rot": (-0.10, 0.0, 0.0)},
            "Jaw": {"rot": (0.52, 0.0, 0.0)},
            "HindLeg_L": {"rot": (-0.38, 0.0, 0.0)},
            "HindLeg_R": {"rot": (-0.38, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (0.25, 0.0, -0.18)},
            "FrontLeg_R": {"rot": (0.25, 0.0, 0.18)},
        }),
        kf(0.40, {
            "Pelvis": {"pos": (0.0, 17.6, -1.2), "rot": (-0.18, 0.0, 0.0)},
            "SpineMid": {"rot": (-0.12, 0.0, 0.0)},
            "Chest": {"rot": (0.05, 0.0, 0.0)},
            "Head": {"rot": (0.12, 0.0, 0.0)},
            "Jaw": {"rot": (0.78, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-0.88, 0.0, -0.14)},
            "FrontLeg_R": {"rot": (-0.88, 0.0, 0.14)},
            "HindLeg_L": {"rot": (0.75, 0.0, 0.0)},
            "HindLeg_R": {"rot": (0.75, 0.0, 0.0)},
            "Tail_1": {"rot": (0.12, 0.0, 0.0)},
        }),
        kf(0.56, {
            "Pelvis": {"pos": (0.0, 18.9, 0.6), "rot": (0.06, 0.0, 0.0)},
            "Head": {"rot": (0.24, 0.0, 0.0)},
            "Jaw": {"rot": (0.05, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-0.35, 0.0, -0.10)},
            "FrontLeg_R": {"rot": (-0.35, 0.0, 0.10)},
        }),
        kf(0.85, {}),
    ]

    # 5. trap_dig (1.2s non-loop): crouches low, scrapes floor rapidly while glancing around
    trap_frames = [
        kf(0.0, {}),
        kf(0.25, {
            "Pelvis": {"pos": (0.0, 20.3, 2.7), "rot": (0.10, 0.0, 0.0)},
            "SpineMid": {"rot": (0.22, 0.0, 0.0)},
            "Chest": {"rot": (0.24, 0.0, 0.0)},
            "Head": {"rot": (0.30, -0.22, 0.0)},
            "FrontLeg_L": {"rot": (-0.75, 0.0, -0.16)},
            "FrontPaw_L": {"rot": (0.45, 0.0, 0.0)},
            "FrontLeg_R": {"rot": (0.25, 0.0, 0.12)},
            "Tail_1": {"rot": (0.18, 0.18, 0.0)},
        }),
        kf(0.52, {
            "Pelvis": {"pos": (0.0, 20.4, 2.7), "rot": (0.12, 0.0, 0.0)},
            "SpineMid": {"rot": (0.24, 0.0, 0.0)},
            "Chest": {"rot": (0.28, 0.0, 0.0)},
            "Head": {"rot": (0.26, 0.25, 0.06)},
            "FrontLeg_L": {"rot": (0.30, 0.0, -0.12)},
            "FrontLeg_R": {"rot": (-0.80, 0.0, 0.16)},
            "FrontPaw_R": {"rot": (0.48, 0.0, 0.0)},
            "Tail_1": {"rot": (0.18, -0.20, 0.0)},
        }),
        kf(0.82, {
            "Pelvis": {"pos": (0.0, 20.2, 2.65), "rot": (0.08, 0.0, 0.0)},
            "SpineMid": {"rot": (0.20, 0.0, 0.0)},
            "Chest": {"rot": (0.22, 0.0, 0.0)},
            "Head": {"rot": (0.28, -0.18, -0.05)},
            "FrontLeg_L": {"rot": (-0.70, 0.0, -0.16)},
            "FrontLeg_R": {"rot": (0.20, 0.0, 0.12)},
        }),
        kf(1.20, {}),
    ]

    # 6. eat_gnaw (1.2s loop): sits hunched over food, rapid jaw nibbling + front paw holding
    eat_frames = []
    for i in range(9):
        t = i * (1.2 / 8.0)
        ph = (i / 8.0) * math.tau
        gnaw = 0.5 + 0.5 * math.sin(ph * 3.0)
        eat_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 20.0, 2.6), "rot": (-0.16, 0.0, 0.0)},
            "SpineMid": {"rot": (0.18, 0.0, 0.0)},
            "Chest": {"rot": (0.20, 0.0, 0.0)},
            "Neck": {"rot": (0.14 + 0.08 * gnaw, 0.0, 0.0)},
            "Head": {"rot": (0.28 + 0.14 * gnaw, 0.04 * math.sin(ph), 0.0)},
            "Jaw": {"rot": (0.06 + 0.36 * gnaw, 0.0, 0.0)},
            "FrontLeg_L": {"rot": (-0.48 + 0.10 * gnaw, 0.0, 0.18)},
            "FrontLeg_R": {"rot": (-0.48 + 0.10 * gnaw, 0.0, -0.18)},
            "Tail_1": {"rot": (0.20, 0.12 * math.sin(ph), 0.0)},
        }))

    return {
        "idle_sniff": {"loop": True, "keyframes": idle_frames},
        "scurry_run": {"loop": True, "keyframes": scurry_frames},
        "screech_event": {"loop": False, "keyframes": screech_frames},
        "lunge_bite": {"loop": False, "keyframes": lunge_frames},
        "trap_dig": {"loop": False, "keyframes": trap_frames},
        "eat_gnaw": {"loop": True, "keyframes": eat_frames},
    }


def spawn_egg():
    rng = random.Random(2424)
    fur_dark = (24, 22, 26)
    fur_mid = (44, 40, 46)
    belly = (68, 62, 66)
    horn = (104, 62, 32)
    red_glow = (245, 44, 38)
    outline = (10, 9, 12)
    inside = set()
    for y in range(16):
        for x in range(16):
            t = (y - 1) / 14.0
            rx = 5.2 * (0.70 + 0.30 * min(1.0, t * 1.6))
            if ((x + 0.5 - 8) / rx) ** 2 + ((y + 0.5 - 8.7) / 6.7) ** 2 <= 1:
                inside.add((x, y))
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y in inside:
        edge = any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            col = outline
        elif y >= 11:
            col = belly
        else:
            col = fur_mid if (x + y + rng.randrange(2)) % 3 == 0 and y < 9 else fur_dark
        image.putpixel((x, y), col + (255,))

    # Twin brown horns tipped with glowing red on top of egg + crimson eyes
    for hx, hy in ((5, 4), (5, 3), (10, 4), (10, 3)):
        image.putpixel((hx, hy), horn + (255,))
    for tx, ty in ((4, 2), (5, 2), (10, 2), (11, 2)):
        image.putpixel((tx, ty), red_glow + (255,))
    for ex, ey in ((6, 8), (9, 8)):
        image.putpixel((ex, ey), red_glow + (255,))

    folder = ASSETS / "textures/item/monsters"
    folder.mkdir(parents=True, exist_ok=True)
    image.save(folder / "death_rat_spawn_egg.png", optimize=True)

    m_path = ASSETS / "models/item/monsters/death_rat_spawn_egg.json"
    m_path.parent.mkdir(parents=True, exist_ok=True)
    m_path.write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "noclip_backrooms:item/monsters/death_rat_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")

    i_path = ASSETS / "items/death_rat_spawn_egg.json"
    i_path.parent.mkdir(parents=True, exist_ok=True)
    i_path.write_text(json.dumps({
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/death_rat_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")


def main():
    build_textures()
    spec = {
        "entity_id": "noclip_backrooms:death_rat",
        "display_name_zh_tw": "屍鼠",
        "display_name_en_us": "Death Rat",
        "texture_atlas": {
            "file": "death_rat.png",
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
    print(f"DeathRat: {len(parts)} joints, {cubes} cubes, {len(spec['animations'])} animations -> {SPEC_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
