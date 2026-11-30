"""Generates Entity 7 ("Jerry" / 傑瑞) 512x512 Hyacinth Macaw texture atlas, emissive eyes,
Route A BoxRig spec (21 articulated joints, sculpted boxes, 6 smooth 24fps clips),
and 16x16 spawn egg assets.

Pure Python + Pillow (no numpy required).
Run: py -3 tools/make_jerry.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
ART = ROOT / "art/monsters/jerry"
SPEC_OUT = ASSETS / "monsters/jerry.json"
ART_SPEC_OUT = ART / "jerry_minecraft_spec.json"
TEX_OUT = ASSETS / "textures/entity/jerry.png"
EYES_OUT = ASSETS / "textures/entity/jerry_eyes.png"

ATLAS_W = 512
ATLAS_H = 512
TILE_SIZE = 152
REGIONS = {
    "cobalt_plumage": (8, 8, TILE_SIZE, TILE_SIZE),
    "indigo_wing": (180, 8, TILE_SIZE, TILE_SIZE),
    "muted_belly": (352, 8, TILE_SIZE, TILE_SIZE),
    "macaw_yellow": (8, 180, TILE_SIZE, TILE_SIZE),
    "obsidian_beak": (180, 180, TILE_SIZE, TILE_SIZE),
    "eye": (352, 180, TILE_SIZE, TILE_SIZE),
    "talon_grey": (8, 352, TILE_SIZE, TILE_SIZE),
    "tail_feather": (180, 352, TILE_SIZE, TILE_SIZE),
    "inner_beak": (352, 352, TILE_SIZE, TILE_SIZE),
}


def clamp_u8(v):
    return 0 if v < 0 else (255 if v > 255 else int(round(v)))


def make_tile(seed, base_rgb, delta_rgb, feather=False, scales=False, striations=False, glossy_eye=False):
    rng = random.Random(seed)
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE))
    px = img.load()
    ph1 = rng.uniform(0.0, math.tau)
    ph2 = rng.uniform(0.0, math.tau)
    # Precompute vertical column noise for feather shafts/striations
    col_bias = [rng.uniform(-0.18, 0.18) for _ in range(TILE_SIZE)]
    row_bias = [rng.uniform(-0.12, 0.12) for _ in range(TILE_SIZE)]

    for y in range(TILE_SIZE):
        ny = y / TILE_SIZE
        for x in range(TILE_SIZE):
            nx = x / TILE_SIZE
            macro = (
                math.sin(x * 0.09 + ph1) * 0.25
                + math.cos(y * 0.11 + ph2) * 0.25
                + math.sin((x + y) * 0.06) * 0.18
            )
            fine = rng.uniform(-0.14, 0.14)
            t = 0.5 + macro * 0.35 + fine

            if feather:
                # Overlapping scalloped feather barbs + central rachis line
                cell_x = (x + (y // 16) * 8) % 16
                cell_y = y % 16
                dx = (cell_x - 8.0) / 8.0
                dy = cell_y / 16.0
                barb = math.sin((abs(dx) * 6.0 - dy * 3.0) * math.pi) * 0.18
                arch = (1.0 - dx * dx) * 0.25 - dy * 0.22
                shaft = 0.28 if abs(cell_x - 8) <= 0.6 else 0.0
                t += arch + barb - shaft + col_bias[x] * 0.4
            elif scales:
                # Reptilian/avian foot scales
                sx = (x + (y // 8) * 4) % 8
                sy = y % 8
                dist = ((sx - 4.0) ** 2 + (sy - 4.0) ** 2) ** 0.5 / 4.2
                t += (0.28 - dist * 0.45) + row_bias[y] * 0.3
            elif striations:
                # Longitudinal keratin beak grain
                t += col_bias[x] * 0.85 + math.sin(y * 0.22 + x * 0.04) * 0.12
            elif glossy_eye:
                # Deep obsidian pupil in center, eerie pale-amber/ice iris rim
                cx = (x - TILE_SIZE * 0.5) / (TILE_SIZE * 0.5)
                cy = (y - TILE_SIZE * 0.5) / (TILE_SIZE * 0.5)
                r = math.hypot(cx, cy)
                if r < 0.38:
                    t = 0.05 + fine * 0.1
                elif r < 0.72:
                    t = 0.75 + math.sin(math.atan2(cy, cx) * 18.0) * 0.12
                else:
                    t = 0.35 + fine * 0.2
                # Specular pinpoint highlight
                if math.hypot(cx + 0.22, cy + 0.24) < 0.11:
                    t = 1.0

            t = max(0.0, min(1.0, t))
            r_c = clamp_u8(base_rgb[0] + (delta_rgb[0] - base_rgb[0]) * t)
            g_c = clamp_u8(base_rgb[1] + (delta_rgb[1] - base_rgb[1]) * t)
            b_c = clamp_u8(base_rgb[2] + (delta_rgb[2] - base_rgb[2]) * t)
            px[x, y] = (r_c, g_c, b_c)
    return img


def build_textures():
    atlas = Image.new("RGBA", (ATLAS_W, ATLAS_H), (16, 22, 42, 255))

    tiles = {
        "cobalt_plumage": make_tile(701, (22, 54, 138), (52, 108, 212), feather=True),
        "indigo_wing": make_tile(702, (16, 36, 104), (38, 78, 174), feather=True),
        "muted_belly": make_tile(703, (28, 60, 132), (62, 108, 188), feather=True),
        "macaw_yellow": make_tile(704, (212, 162, 22), (246, 206, 56), scales=False),
        "obsidian_beak": make_tile(705, (20, 21, 26), (52, 55, 64), striations=True),
        "eye": make_tile(706, (14, 14, 18), (235, 245, 255), glossy_eye=True),
        "talon_grey": make_tile(707, (44, 46, 52), (82, 85, 92), scales=True),
        "tail_feather": make_tile(708, (14, 34, 98), (44, 92, 196), feather=True),
        "inner_beak": make_tile(709, (54, 22, 28), (94, 38, 46), striations=True),
    }

    for name, (u, v, _w, _h) in REGIONS.items():
        atlas.paste(tiles[name].convert("RGBA"), (u, v))

    TEX_OUT.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(TEX_OUT, optimize=True)
    ART.mkdir(parents=True, exist_ok=True)
    atlas.save(ART / "jerry.png", optimize=True)

    # Emissive eyes layer: only the eye tile is populated, dimmed so it reads as an eerie glint in darkness
    eyes = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    eu, ev, _ew, _eh = REGIONS["eye"]
    eye_src = tiles["eye"].convert("RGBA")
    epx = eye_src.load()
    for y in range(TILE_SIZE):
        for x in range(TILE_SIZE):
            r, g, b, _a = epx[x, y]
            # Keep pale iris glint & specular dot, leave dark center transparent
            lum = (r + g + b) / 3.0
            if lum < 60:
                epx[x, y] = (0, 0, 0, 0)
            else:
                epx[x, y] = (clamp_u8(r * 0.72), clamp_u8(g * 0.85), clamp_u8(b * 0.95), 255)
    eyes.paste(eye_src, (eu, ev))
    eyes.save(EYES_OUT, optimize=True)


def cube(origin, size, region="cobalt_plumage", rot=None, offset=None):
    u, v, _, _ = REGIONS[region]
    w, h, d = size
    # Verify unfolded MC box UV fits within the 144x144 inner tile safely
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

    # 1. Pelvis (root pivot at y=18.3 so zygodactyl toes rest cleanly on ground y=24.0)
    parts.append(part("Pelvis", "root", (0.0, 18.3, 0.7), [
        cube((-2.3, -1.6, -1.8), (4.6, 2.8, 3.6), "cobalt_plumage"),
        cube((-1.9, -1.1, -2.0), (3.8, 2.0, 0.8), "muted_belly"),
        cube((-1.7, 0.5, -1.1), (3.4, 1.0, 2.4), "muted_belly"),
    ], rest=(0.10, 0.0, 0.0)))

    # 2. Avian Torso (pitched upright-forward, plump breast, layered back/mantle plumage)
    parts.append(part("Torso", "Pelvis", (0.0, -1.2, 0.0), [
        # Main core chest & back
        cube((-2.7, -6.2, -2.4), (5.4, 6.2, 4.8), "cobalt_plumage"),
        # Rounded full breast & keel feather layers
        cube((-2.3, -5.6, -3.05), (4.6, 5.0, 1.0), "muted_belly"),
        cube((-1.7, -4.7, -3.45), (3.4, 3.4, 0.65), "muted_belly"),
        # Upper mantle & scapular saddle
        cube((-2.9, -6.5, -1.6), (5.8, 2.2, 3.6), "cobalt_plumage"),
        cube((-2.2, -4.6, 1.8), (4.4, 4.2, 1.0), "indigo_wing"),
        # Lower rump taper
        cube((-1.9, -1.4, 1.3), (3.8, 1.9, 1.7), "cobalt_plumage"),
    ], rest=(-0.36, 0.0, 0.0)))

    # 3. Neck & Macaw Head with signature yellow eye-rings + hooked black beak
    parts.append(part("Neck", "Torso", (0.0, -6.0, -0.6), [
        cube((-1.8, -2.2, -1.7), (3.6, 2.5, 3.4), "cobalt_plumage"),
        cube((-1.45, -1.9, -1.95), (2.9, 2.0, 0.65), "muted_belly"),
    ], rest=(0.22, 0.0, 0.0)))

    parts.append(part("Head", "Neck", (0.0, -1.9, -0.2), [
        # Broad hyacinth macaw cranium
        cube((-2.2, -3.8, -2.3), (4.4, 3.8, 4.4), "cobalt_plumage"),
        # Forehead ridge & ruffled nape crest
        cube((-1.75, -4.3, -2.0), (3.5, 0.8, 3.7), "cobalt_plumage"),
        cube((-1.15, -4.5, 0.4), (2.3, 1.0, 1.9), "indigo_wing", rot=(0.22, 0.0, 0.0)),
        cube((-1.9, -2.6, -2.65), (3.8, 1.9, 0.8), "cobalt_plumage"),
        # Signature bare golden-yellow eye-rings on both sides of head
        cube((-2.40, -2.9, -1.75), (0.35, 1.45, 1.65), "macaw_yellow"),
        cube((2.05, -2.9, -1.75), (0.35, 1.45, 1.65), "macaw_yellow"),
        # Glossy dark/eerie-glint eyes inset inside yellow rings
        cube((-2.50, -2.6, -1.40), (0.25, 0.85, 0.95), "eye"),
        cube((2.25, -2.6, -1.40), (0.25, 0.85, 0.95), "eye"),
        # Cheek feather tufts
        cube((-2.35, -1.3, -2.25), (0.55, 1.1, 1.5), "cobalt_plumage"),
        cube((1.80, -1.3, -2.25), (0.55, 1.1, 1.5), "cobalt_plumage"),
    ], rest=(0.06, 0.0, 0.0)))

    # Heavy hooked upper mandible (stepped & angled downward smoothly)
    parts.append(part("UpperBeak", "Head", (0.0, -2.45, -2.45), [
        # Cere / heavy beak base
        cube((-1.10, -0.45, -1.65), (2.2, 1.5, 1.8), "obsidian_beak"),
        # Mid curved ridge
        cube((-0.82, -0.35, -1.45), (1.64, 1.3, 1.55), "obsidian_beak",
             rot=(0.45, 0.0, 0.0), offset=(0.0, 0.20, -1.35)),
        # Sharp hooked tip pointing downward
        cube((-0.48, -0.15, -0.95), (0.96, 1.45, 0.95), "obsidian_beak",
             rot=(0.95, 0.0, 0.0), offset=(0.0, 0.90, -2.35)),
        # Inner upper palate
        cube((-0.70, 0.70, -1.25), (1.4, 0.42, 1.2), "inner_beak"),
    ], rest=(0.0, 0.0, 0.0)))

    # Hinged lower mandible + signature yellow chin patch around beak base
    parts.append(part("LowerBeak", "Head", (0.0, -1.35, -2.15), [
        cube((-1.10, -0.15, -0.75), (2.20, 0.75, 0.85), "macaw_yellow"),
        cube((-0.88, -0.15, -1.45), (1.76, 0.92, 1.40), "obsidian_beak"),
        cube((-0.58, -0.02, -1.15), (1.16, 0.35, 0.95), "inner_beak"),
    ], rest=(0.02, 0.0, 0.0)))

    # 4. Left & Right Articulated Wings (broad layered feather fans; L is -X, R is +X)
    # Note: In MC (+X right, +Y down, +Z back), +zRot swings +Y_down outward toward -X (Left wing flare),
    # and -zRot swings +Y_down outward toward +X (Right wing flare).
    for side, sx in (("L", -1.0), ("R", 1.0)):
        ox_shoulder = -1.1 if sx < 0 else 0.0
        ox_mid = -0.95 if sx < 0 else 0.0
        ox_tip = -0.70 if sx < 0 else 0.0
        parts.append(part(f"WingShoulder_{side}", "Torso", (sx * 2.70, -5.4, -0.2), [
            cube((ox_shoulder, -0.5, -1.5), (1.1, 3.8, 3.6), "cobalt_plumage"),
            cube((ox_shoulder + 0.15, 0.3, 0.6), (0.8, 3.9, 2.9), "indigo_wing"),
        ], rest=(0.24, -sx * 0.06, -sx * 0.06)))

        parts.append(part(f"WingMid_{side}", f"WingShoulder_{side}", (sx * 0.15, 2.8, 0.2), [
            cube((ox_mid, -0.4, -1.4), (0.95, 4.4, 3.4), "cobalt_plumage"),
            cube((ox_mid + 0.12, 0.4, 0.8), (0.70, 4.3, 2.7), "indigo_wing"),
        ], rest=(0.18, 0.0, sx * 0.04)))

        parts.append(part(f"WingTip_{side}", f"WingMid_{side}", (sx * 0.10, 3.7, 0.3), [
            cube((ox_tip, -0.4, -1.1), (0.70, 4.8, 2.6), "indigo_wing"),
            cube((ox_tip + 0.10, 2.8, -0.4), (0.50, 3.2, 1.7), "tail_feather"),
        ], rest=(0.12, 0.0, sx * 0.04)))

    # 5. Long Tapered Macaw Tail (angled out behind so tip stays well above floor)
    parts.append(part("TailBase", "Torso", (0.0, -0.2, 2.2), [
        cube((-1.55, -0.3, -0.5), (3.1, 4.2, 1.05), "tail_feather"),
        cube((-1.85, -0.2, -0.2), (1.0, 3.1, 0.7), "cobalt_plumage"),
        cube((0.85, -0.2, -0.2), (1.0, 3.1, 0.7), "cobalt_plumage"),
    ], rest=(0.72, 0.0, 0.0)))

    parts.append(part("TailMid", "TailBase", (0.0, 3.7, 0.0), [
        cube((-1.1, 0.0, -0.38), (2.2, 4.7, 0.8), "tail_feather"),
    ], rest=(0.18, 0.0, 0.0)))

    parts.append(part("TailTip", "TailMid", (0.0, 4.4, 0.0), [
        cube((-0.68, 0.0, -0.28), (1.36, 4.4, 0.56), "tail_feather"),
    ], rest=(0.14, 0.0, 0.0)))

    # 6. Zygodactyl Legs & Claws (bottom of toes sits cleanly at y=24.0)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"Thigh_{side}", "Pelvis", (sx * 1.45, 0.7, 0.0), [
            cube((-0.9, -0.2, -0.9), (1.8, 2.3, 1.8), "cobalt_plumage"),
        ], rest=(0.12, 0.0, sx * 0.03)))

        parts.append(part(f"Tarsus_{side}", f"Thigh_{side}", (0.0, 1.9, 0.1), [
            cube((-0.52, 0.0, -0.52), (1.04, 2.9, 1.04), "talon_grey"),
        ], rest=(-0.22, 0.0, 0.0)))

        parts.append(part(f"Foot_{side}", f"Tarsus_{side}", (0.0, 2.75, -0.05), [
            cube((-0.75, 0.0, -0.65), (1.5, 0.85, 1.3), "talon_grey"),
            cube((-0.65, 0.15, -1.95), (0.45, 0.70, 1.45), "talon_grey"),
            cube((0.20, 0.15, -1.95), (0.45, 0.70, 1.45), "talon_grey"),
            cube((-0.60, 0.15, 0.55), (0.42, 0.70, 1.15), "talon_grey"),
            cube((0.18, 0.15, 0.55), (0.42, 0.70, 1.15), "talon_grey"),
        ], rest=(0.0, 0.0, 0.0)))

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
    # 1. idle_perch (2.4s loop): calm avian breathing, gentle tail counterbalance, subtle head shift
    idle_frames = []
    for i in range(9):
        t = i * (2.4 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        idle_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 18.3 + 0.10 * s, 0.7), "rot": (0.10 + 0.02 * s, 0.0, 0.0)},
            "Torso": {"rot": (-0.36 - 0.03 * s, 0.02 * c, 0.0)},
            "Neck": {"rot": (0.22 + 0.03 * s, 0.04 * s, 0.0)},
            "Head": {"rot": (0.06 - 0.03 * c, 0.06 * s, 0.03 * c)},
            "LowerBeak": {"rot": (0.02 + 0.03 * max(0.0, s), 0.0, 0.0)},
            "TailBase": {"rot": (0.72 + 0.04 * c, 0.0, 0.02 * s)},
            "WingShoulder_L": {"rot": (0.24 + 0.02 * s, 0.06, 0.06 + 0.02 * c)},
            "WingShoulder_R": {"rot": (0.24 + 0.02 * s, -0.06, -0.06 - 0.02 * c)},
        }))

    # 2. hop_walk (1.2s loop): parrot waddle/hop gait with alternating feet and tail swing
    hop_frames = []
    for i in range(9):
        t = i * (1.2 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        l_lift = max(0.0, s)
        r_lift = max(0.0, -s)
        hop_frames.append(kf(t, {
            "Pelvis": {"pos": (0.26 * c, 18.2 - 0.35 * abs(s), 0.7), "rot": (0.12, 0.10 * s, 0.08 * c)},
            "Torso": {"rot": (-0.32 + 0.05 * abs(s), -0.08 * s, -0.06 * c)},
            "Neck": {"rot": (0.18, 0.06 * s, 0.0)},
            "Head": {"rot": (0.05, -0.06 * s, 0.04 * c)},
            "TailBase": {"rot": (0.64 + 0.08 * abs(s), 0.0, -0.10 * s)},
            "WingShoulder_L": {"rot": (0.20, 0.12, 0.18 + 0.08 * l_lift)},
            "WingShoulder_R": {"rot": (0.20, -0.12, -0.18 - 0.08 * r_lift)},
            "Thigh_L": {"rot": (0.12 - 0.42 * l_lift, 0.0, -0.03)},
            "Tarsus_L": {"rot": (-0.22 + 0.35 * l_lift, 0.0, 0.0)},
            "Foot_L": {"rot": (0.0 + 0.15 * l_lift, 0.0, 0.0)},
            "Thigh_R": {"rot": (0.12 - 0.42 * r_lift, 0.0, 0.03)},
            "Tarsus_R": {"rot": (-0.22 + 0.35 * r_lift, 0.0, 0.0)},
            "Foot_R": {"rot": (0.0 + 0.15 * r_lift, 0.0, 0.0)},
        }))

    # 3. curious_tilt (2.2s loop): leans slightly forward, snaps head into sharp curious tilts
    curious_frames = []
    tilts = [0.0, 0.36, 0.40, 0.14, -0.34, -0.38, -0.10, 0.22, 0.0]
    yaws = [0.0, 0.18, 0.22, -0.05, -0.20, -0.22, 0.08, 0.10, 0.0]
    for i in range(9):
        t = i * (2.2 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        curious_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 18.3, 0.65), "rot": (0.12, 0.0, 0.0)},
            "Torso": {"rot": (-0.26 + 0.03 * s, 0.04 * s, 0.0)},
            "Neck": {"rot": (0.16, yaws[i] * 0.45, tilts[i] * 0.25)},
            "Head": {"rot": (0.08, yaws[i], tilts[i])},
            "LowerBeak": {"rot": (0.04 + 0.04 * abs(s), 0.0, 0.0)},
            "WingShoulder_L": {"rot": (0.16, 0.12, 0.18)},
            "WingShoulder_R": {"rot": (0.16, -0.12, -0.18)},
            "TailBase": {"rot": (0.68 + 0.05 * s, 0.0, -tilts[i] * 0.18)},
        }))

    # 4. indoctrinate_stare (1.6s non-loop): spreads both wings wide outward in a hypnotic stare
    # +zRot flares L wing outward (-X), -zRot flares R wing outward (+X); yRot sweeps wing face forward
    indoctrinate_frames = [
        kf(0.0, {}),
        kf(0.25, {
            "Pelvis": {"pos": (0.0, 17.9, 0.4), "rot": (0.08, 0.0, 0.0)},
            "Torso": {"rot": (-0.18, 0.0, 0.0)},
            "Neck": {"rot": (0.10, 0.0, 0.0)},
            "Head": {"rot": (0.05, 0.0, 0.0)},
            "LowerBeak": {"rot": (0.28, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.20, 0.48, 1.25)},
            "WingMid_L": {"rot": (0.0, 0.0, 0.25)},
            "WingTip_L": {"rot": (0.0, 0.0, 0.15)},
            "WingShoulder_R": {"rot": (-0.20, -0.48, -1.25)},
            "WingMid_R": {"rot": (0.0, 0.0, -0.25)},
            "WingTip_R": {"rot": (0.0, 0.0, -0.15)},
            "TailBase": {"rot": (0.72, 0.0, 0.0)},
        }),
        kf(0.75, {
            "Pelvis": {"pos": (0.0, 17.7, 0.2), "rot": (0.05, 0.0, 0.0)},
            "Torso": {"rot": (-0.12, 0.0, 0.0)},
            "Neck": {"rot": (0.05, 0.0, 0.0)},
            "Head": {"rot": (0.06, 0.0, 0.10)},
            "LowerBeak": {"rot": (0.46, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.32, 0.72, 1.48)},
            "WingMid_L": {"rot": (-0.06, 0.0, 0.18)},
            "WingTip_L": {"rot": (-0.04, 0.0, 0.10)},
            "WingShoulder_R": {"rot": (-0.32, -0.72, -1.48)},
            "WingMid_R": {"rot": (-0.06, 0.0, -0.18)},
            "WingTip_R": {"rot": (-0.04, 0.0, -0.10)},
            "TailBase": {"rot": (0.82, 0.0, 0.0)},
        }),
        kf(1.15, {
            "Pelvis": {"pos": (0.0, 17.8, 0.2), "rot": (0.05, 0.0, 0.0)},
            "Torso": {"rot": (-0.15, 0.0, 0.0)},
            "Neck": {"rot": (0.08, 0.0, 0.0)},
            "Head": {"rot": (0.06, 0.0, -0.08)},
            "LowerBeak": {"rot": (0.40, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.28, 0.62, 1.38)},
            "WingMid_L": {"rot": (-0.05, 0.0, 0.20)},
            "WingShoulder_R": {"rot": (-0.28, -0.62, -1.38)},
            "WingMid_R": {"rot": (-0.05, 0.0, -0.20)},
            "TailBase": {"rot": (0.76, 0.0, 0.0)},
        }),
        kf(1.60, {}),
    ]

    # 5. pounce_screech (1.1s non-loop): coils back, explosive winged lunge + open-beak screech, recovers
    pounce_frames = [
        kf(0.0, {}),
        kf(0.20, {
            "Pelvis": {"pos": (0.0, 18.8, 1.8), "rot": (0.22, 0.0, 0.0)},
            "Torso": {"rot": (-0.50, 0.0, 0.0)},
            "Head": {"rot": (-0.06, 0.0, 0.0)},
            "LowerBeak": {"rot": (0.42, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.18, 0.35, 1.15)},
            "WingShoulder_R": {"rot": (-0.18, -0.35, -1.15)},
            "Thigh_L": {"rot": (-0.18, 0.0, -0.04)},
            "Tarsus_L": {"rot": (0.25, 0.0, 0.0)},
            "Thigh_R": {"rot": (-0.18, 0.0, 0.04)},
            "Tarsus_R": {"rot": (0.25, 0.0, 0.0)},
        }),
        kf(0.45, {
            "Pelvis": {"pos": (0.0, 15.0, -3.6), "rot": (-0.20, 0.0, 0.0)},
            "Torso": {"rot": (-0.10, 0.0, 0.0)},
            "Neck": {"rot": (0.02, 0.0, 0.0)},
            "Head": {"rot": (0.22, 0.0, 0.0)},
            "LowerBeak": {"rot": (0.65, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.45, 0.55, 1.60)},
            "WingMid_L": {"rot": (0.0, 0.0, 0.16)},
            "WingTip_L": {"rot": (0.0, 0.0, 0.08)},
            "WingShoulder_R": {"rot": (-0.45, -0.55, -1.60)},
            "WingMid_R": {"rot": (0.0, 0.0, -0.16)},
            "WingTip_R": {"rot": (0.0, 0.0, -0.08)},
            "TailBase": {"rot": (0.95, 0.0, 0.0)},
            "Thigh_L": {"rot": (-0.65, 0.0, -0.10)},
            "Tarsus_L": {"rot": (0.35, 0.0, 0.0)},
            "Foot_L": {"rot": (0.45, 0.0, 0.0)},
            "Thigh_R": {"rot": (-0.65, 0.0, 0.10)},
            "Tarsus_R": {"rot": (0.35, 0.0, 0.0)},
            "Foot_R": {"rot": (0.45, 0.0, 0.0)},
        }),
        kf(0.75, {
            "Pelvis": {"pos": (0.0, 16.9, -1.4), "rot": (-0.04, 0.0, 0.0)},
            "LowerBeak": {"rot": (0.35, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.10, 0.25, 0.85)},
            "WingShoulder_R": {"rot": (-0.10, -0.25, -0.85)},
        }),
        kf(1.10, {}),
    ]

    # 6. glide_flap (0.9s loop): rhythmic airborne wingbeat cycle with articulated feather lag
    flap_frames = []
    for i in range(9):
        t = i * (0.9 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        flap_frames.append(kf(t, {
            "Pelvis": {"pos": (0.0, 16.3 - 0.55 * s, 0.6), "rot": (0.32, 0.0, 0.0)},
            "Torso": {"rot": (-0.75 + 0.06 * c, 0.0, 0.0)},
            "Neck": {"rot": (0.48 - 0.05 * c, 0.0, 0.0)},
            "Head": {"rot": (0.18, 0.0, 0.0)},
            "LowerBeak": {"rot": (0.14, 0.0, 0.0)},
            "TailBase": {"rot": (0.95 + 0.08 * s, 0.0, 0.0)},
            "TailMid": {"rot": (0.12 + 0.06 * c, 0.0, 0.0)},
            "WingShoulder_L": {"rot": (-0.10, 0.25, 1.35 - 0.55 * s)},
            "WingMid_L": {"rot": (0.0, 0.0, 0.22 - 0.40 * c)},
            "WingTip_L": {"rot": (0.0, 0.0, 0.14 - 0.32 * c)},
            "WingShoulder_R": {"rot": (-0.10, -0.25, -1.35 + 0.55 * s)},
            "WingMid_R": {"rot": (0.0, 0.0, -0.22 + 0.40 * c)},
            "WingTip_R": {"rot": (0.0, 0.0, -0.14 + 0.32 * c)},
            "Thigh_L": {"rot": (0.45, 0.0, -0.05)},
            "Tarsus_L": {"rot": (-0.42, 0.0, 0.0)},
            "Foot_L": {"rot": (0.48, 0.0, 0.0)},
            "Thigh_R": {"rot": (0.45, 0.0, 0.05)},
            "Tarsus_R": {"rot": (-0.42, 0.0, 0.0)},
            "Foot_R": {"rot": (0.48, 0.0, 0.0)},
        }))

    return {
        "idle_perch": {"loop": True, "keyframes": idle_frames},
        "hop_walk": {"loop": True, "keyframes": hop_frames},
        "curious_tilt": {"loop": True, "keyframes": curious_frames},
        "indoctrinate_stare": {"loop": False, "keyframes": indoctrinate_frames},
        "pounce_screech": {"loop": False, "keyframes": pounce_frames},
        "glide_flap": {"loop": True, "keyframes": flap_frames},
    }


def spawn_egg():
    rng = random.Random(707)
    cobalt = (34, 82, 186)
    cobalt_light = (58, 118, 224)
    indigo = (18, 42, 116)
    yellow = (236, 188, 36)
    beak = (26, 28, 34)
    outline = (14, 22, 48)
    inside = set()
    for y in range(16):
        for x in range(16):
            t = (y - 1) / 14.0
            rx = 5.3 * (0.72 + 0.28 * min(1.0, t * 1.6))
            if ((x + 0.5 - 8) / rx) ** 2 + ((y + 0.5 - 8.6) / 6.9) ** 2 <= 1:
                inside.add((x, y))
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for x, y in inside:
        edge = any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            col = outline
        elif y >= 11 or abs(x - 7.5) + (11 - y) * 0.6 > 4.2:
            col = indigo
        else:
            col = cobalt_light if (x + y + rng.randrange(2)) % 3 == 0 and y < 8 else cobalt
        image.putpixel((x, y), col + (255,))
    # Signature yellow eye-rings & dark beak crest
    for ex, ey in ((5, 7), (10, 7)):
        image.putpixel((ex, ey), yellow + (255,))
    for bx, by in ((7, 8), (8, 8), (7, 9), (8, 9), (8, 10)):
        image.putpixel((bx, by), beak + (255,))

    folder = ASSETS / "textures/item/monsters"
    folder.mkdir(parents=True, exist_ok=True)
    image.save(folder / "jerry_spawn_egg.png", optimize=True)

    m_path = ASSETS / "models/item/monsters/jerry_spawn_egg.json"
    m_path.parent.mkdir(parents=True, exist_ok=True)
    m_path.write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "noclip_backrooms:item/monsters/jerry_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")

    i_path = ASSETS / "items/jerry_spawn_egg.json"
    i_path.parent.mkdir(parents=True, exist_ok=True)
    i_path.write_text(json.dumps({
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/jerry_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")


def main():
    build_textures()
    spec = {
        "entity_id": "noclip_backrooms:jerry",
        "display_name_zh_tw": "傑瑞",
        "display_name_en_us": "Jerry",
        "texture_atlas": {
            "file": "jerry.png",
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
    print(f"Jerry: {len(parts)} joints, {cubes} cubes, {len(spec['animations'])} animations -> {SPEC_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
