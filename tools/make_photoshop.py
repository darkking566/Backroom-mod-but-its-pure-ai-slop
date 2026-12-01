"""Generates Entity 104 ("Photoshop" / Entity 104) 512x512 texture atlases
(base + subtle cyan/white transform-handle glow + crimson crop-attack rage glow),
Route A BoxRig spec (22 articulated joints: 6-sided striated muscle cube, flat 3-photo face
with two human eyes & open bulldog mouth, CRT screen portal with bloody white arm,
4 dark-red item-amalgam legs, 7 smooth 24fps animation clips),
and 16x16 spawn egg icon + item model definitions.

Pure Python + Pillow (no numpy required).
Run: py -3 tools/make_photoshop.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
ART = ROOT / "art/monsters/photoshop"
SPEC_OUT = ASSETS / "monsters/photoshop.json"
ART_SPEC_OUT = ART / "photoshop_minecraft_spec.json"
TEX_DIR = ASSETS / "textures/entity"

ATLAS_W = 512
ATLAS_H = 512

# Every box UV footprint: width = 2*(d+w), height = d+h.
# Using exact integer sizes and dedicated UV regions ensures zero overlap and crisp MC box UVs.
REGIONS = {
    "muscle_cube": (4, 4, 80, 40),       # 20x20x20 cube
    "eye_photo_l": (92, 4, 16, 6),       # 7x5x1 flat cutout
    "eye_photo_r": (116, 4, 16, 6),      # 7x5x1 flat cutout
    "mouth_photo": (140, 4, 26, 9),      # 12x8x1 flat cutout
    "transform_handle": (176, 4, 8, 4),  # 2x2x2 corner handle
    "frame_bar_h": (192, 4, 46, 2),      # 22x1x1 dashed/solid Photoshop selection bar
    "frame_bar_v": (248, 4, 4, 23),      # 1x22x1 vertical selection bar
    "screen_portal": (260, 4, 28, 24),   # 2x12x12 CRT portal screen
    "screen_bezel": (296, 4, 34, 28),    # 3x14x14 CRT tear bezel
    "arm_upper": (340, 4, 16, 13),       # 4x9x4 bloody white upper arm
    "arm_fore": (364, 4, 16, 13),        # 4x9x4 bloody white forearm
    "arm_hand": (388, 4, 14, 7),         # 4x4x3 bloody white palm
    "arm_finger": (410, 4, 4, 5),        # 1x4x1 bloody white finger/thumb
    "leg_thigh": (4, 60, 18, 13),        # 4x8x5 dark-red rendered item thigh
    "leg_shin": (32, 60, 14, 12),        # 3x8x4 dark-red rendered item shin
    "leg_foot": (56, 60, 22, 9),         # 5x3x6 dark-red rendered item foot
    "leg_scrap_a": (88, 60, 16, 7),      # 4x3x4 dark-red rendered monitor/keycap scrap
    "leg_scrap_b": (112, 60, 12, 8),     # 3x5x3 dark-red rendered pipe/coil scrap
}


def clamp_u8(v):
    return 0 if v < 0 else (255 if v > 255 else int(round(v)))


def paint_box_faces(w, h, d, face_painter):
    img = Image.new("RGBA", (2 * (d + w), d + h), (0, 0, 0, 0))
    faces = {
        "top": (d, 0, w, d),
        "bottom": (d + w, 0, w, d),
        "left": (0, d, d, h),
        "front": (d, d, w, h),
        "right": (d + w, d, d, h),
        "back": (d + w + d, d, w, h),
    }
    for fname, (fx, fy, fw, fh) in faces.items():
        sub = Image.new("RGBA", (fw, fh), (0, 0, 0, 255))
        face_painter(fname, sub, fw, fh)
        img.paste(sub, (fx, fy))
    return img


def draw_muscle_cube(atlas):
    """6-sided cube covered in raw striated anatomical muscle fibers & glistening tendon fascia."""
    u0, v0 = REGIONS["muscle_cube"][0], REGIONS["muscle_cube"][1]
    rng = random.Random(10401)

    def paint(fname, sub, fw, fh):
        px = sub.load()
        seed_off = {"front": 0, "back": 13, "left": 27, "right": 41, "top": 53, "bottom": 71}[fname]
        # Slight orientation shift per face so all 6 sides look like spliced muscle photos
        horizontal = fname in ("top", "bottom")
        for y in range(fh):
            for x in range(fw):
                u = (y if horizontal else x) + seed_off * 0.7
                v = (x if horizontal else y)
                # Striated muscle fiber waves + tendon fascia bands
                fiber = math.sin(u * 1.45 + math.sin(v * 0.45 + seed_off) * 1.6)
                sheath = math.sin(v * 0.38 + u * 0.22 + seed_off)
                vein = abs(math.sin((x - fw * 0.5) * 0.31 + math.cos(y * 0.42 + seed_off) * 1.4))
                # JPEG-like subtle square block artifact near edges
                border = (x == 0 or y == 0 or x == fw - 1 or y == fh - 1)
                if border:
                    col = (68, 12, 16)
                elif vein < 0.08 and rng.random() < 0.75:
                    # Pale pinkish-white tendon / fascia
                    col = (218, 178, 174)
                elif sheath > 0.78:
                    # Glistening connective highlight
                    col = (196, 88, 86)
                else:
                    t = 0.5 + 0.5 * fiber
                    noise = rng.randint(-10, 10)
                    r = clamp_u8(116 + 74 * t + noise)
                    g = clamp_u8(18 + 30 * t + noise * 0.4)
                    b = clamp_u8(22 + 28 * t + noise * 0.4)
                    col = (r, g, b)
                px[x, y] = col + (255,)

    atlas.paste(paint_box_faces(20, 20, 20, paint), (u0, v0))


def draw_eye_photo(atlas, glow_n, glow_r, region_key, iris_tint, flipped=False):
    """Flat rectangular human-eye photo cutout with crisp white/grey Photoshop edge."""
    u0, v0 = REGIONS[region_key][0], REGIONS[region_key][1]
    w, h, d = 7, 5, 1

    def paint(fname, sub, fw, fh):
        px = sub.load()
        if fname != "front":
            # Thin photo-paper/checkerboard backing on back & 1px rim
            for y in range(fh):
                for x in range(fw):
                    col = (232, 232, 236) if (x + y) % 2 == 0 else (188, 190, 196)
                    px[x, y] = col + (255,)
            return
        # Front face (7x5): skin cutout border + wide-open realistic human eye
        skin = (218, 172, 146) if not flipped else (206, 158, 134)
        skin_shadow = (164, 114, 94)
        for y in range(fh):
            for x in range(fw):
                if y == 0 or y == fh - 1 or x == 0 or x == fw - 1:
                    # Crisp rough cutout photo edge (slightly off-white paper border)
                    px[x, y] = (236, 232, 228, 255) if (x == 0 or y == 0) else skin + (255,)
                else:
                    px[x, y] = skin + (255,)
        # Upper lash line
        for x in range(1, 6):
            px[x, 1] = (46, 28, 24, 255)
        # Sclera + iris + pupil across row y=2,3
        px[1, 2] = (238, 236, 234, 255)
        px[2, 2] = (244, 244, 246, 255)
        px[3, 2] = iris_tint + (255,)
        px[4, 2] = (242, 240, 238, 255)
        px[5, 2] = (230, 224, 220, 255)

        px[1, 3] = skin_shadow + (255,)
        px[2, 3] = (238, 236, 234, 255)
        px[3, 3] = (14, 14, 18, 255)  # sharp pupil
        px[4, 3] = (236, 232, 230, 255)
        px[5, 3] = skin_shadow + (255,)
        # Specular catchlight pixel
        px[2, 2] = (255, 255, 255, 255)

    img = paint_box_faces(w, h, d, paint)
    atlas.paste(img, (u0, v0))

    # Subtle eye glint on normal glow; crimson stare on rage glow
    gn = ImageDraw.Draw(glow_n)
    gr = ImageDraw.Draw(glow_r)
    fx, fy = u0 + d, v0 + d
    gn.point((fx + 2, fy + 2), fill=(220, 248, 255, 190))
    gr.rectangle([fx + 2, fy + 2, fx + 4, fy + 3], fill=(255, 44, 52, 210))
    gr.point((fx + 3, fy + 2), fill=(255, 210, 210, 255))


def draw_mouth_photo(atlas, glow_r):
    """Flat rectangular photo cutout of a wide-open snarling bulldog mouth (12x8x1)."""
    u0, v0 = REGIONS["mouth_photo"][0], REGIONS["mouth_photo"][1]
    w, h, d = 12, 8, 1

    def paint(fname, sub, fw, fh):
        px = sub.load()
        if fname != "front":
            for y in range(fh):
                for x in range(fw):
                    col = (224, 224, 228) if (x + y) % 2 == 0 else (182, 184, 190)
                    px[x, y] = col + (255,)
            return
        dr = ImageDraw.Draw(sub)
        # Rough clipped photo background: wrinkled dark-fawn bulldog muzzle
        dr.rectangle([0, 0, fw - 1, fh - 1], fill=(124, 96, 78, 255))
        # White scissor-cut / magic-wand edge
        for x in range(fw):
            px[x, 0] = (234, 232, 228, 255)
        px[0, 1] = (234, 232, 228, 255)
        px[fw - 1, 1] = (234, 232, 228, 255)
        # Dark jowls & wide open cavity
        dr.rectangle([1, 1, fw - 2, fh - 2], fill=(64, 46, 40, 255))
        dr.rectangle([2, 2, fw - 3, fh - 2], fill=(24, 8, 12, 255))
        # Pinkish-black upper & lower gums
        dr.line([2, 2, fw - 3, 2], fill=(146, 54, 62, 255))
        dr.line([2, fh - 2, fw - 3, fh - 2], fill=(158, 60, 68, 255))
        # Wet pink bulldog tongue lolling in bottom center
        dr.rectangle([4, 5, 7, 6], fill=(214, 102, 118, 255))
        dr.rectangle([5, 4, 6, 5], fill=(192, 78, 96, 255))
        # Upper & lower canine fangs + stubby incisors
        for tx in (2, 9):
            px[tx, 2] = (242, 238, 224, 255)
            px[tx, 3] = (236, 230, 210, 255)
            px[tx, 6] = (236, 230, 210, 255)
        for tx in (4, 5, 6, 7):
            px[tx, 2] = (228, 220, 202, 255)

    atlas.paste(paint_box_faces(w, h, d, paint), (u0, v0))
    gr = ImageDraw.Draw(glow_r)
    fx, fy = u0 + d, v0 + d
    gr.rectangle([fx + 3, fy + 3, fx + 8, fy + 5], fill=(220, 20, 32, 185))


def draw_ui_and_screen(atlas, glow_n, glow_r):
    """Photoshop corner handles, dashed bounding bars, and glitching CRT tear portal."""
    # Transform handle 2x2x2
    u0, v0 = REGIONS["transform_handle"][0], REGIONS["transform_handle"][1]

    def paint_handle(_fname, sub, fw, fh):
        d = ImageDraw.Draw(sub)
        d.rectangle([0, 0, fw - 1, fh - 1], fill=(242, 248, 255, 255), outline=(14, 16, 22, 255))

    atlas.paste(paint_box_faces(2, 2, 2, paint_handle), (u0, v0))
    gn = ImageDraw.Draw(glow_n)
    gr = ImageDraw.Draw(glow_r)
    gn.rectangle([u0, v0, u0 + 7, v0 + 3], fill=(180, 244, 255, 210))
    gr.rectangle([u0, v0, u0 + 7, v0 + 3], fill=(255, 42, 48, 240))

    # Horizontal bar 22x1x1
    uh, vh = REGIONS["frame_bar_h"][0], REGIONS["frame_bar_h"][1]

    def paint_bar_h(_fname, sub, fw, fh):
        px = sub.load()
        for y in range(fh):
            for x in range(fw):
                col = (240, 246, 255) if (x % 2 == 0) else (16, 18, 24)
                px[x, y] = col + (255,)

    atlas.paste(paint_box_faces(22, 1, 1, paint_bar_h), (uh, vh))
    gn.rectangle([uh + 1, vh + 1, uh + 22, vh + 1], fill=(140, 232, 255, 140))
    gr.rectangle([uh + 1, vh + 1, uh + 22, vh + 1], fill=(255, 36, 46, 210))

    # Vertical bar 1x22x1
    uv, vv = REGIONS["frame_bar_v"][0], REGIONS["frame_bar_v"][1]

    def paint_bar_v(_fname, sub, fw, fh):
        px = sub.load()
        for y in range(fh):
            for x in range(fw):
                col = (240, 246, 255) if (y % 2 == 0) else (16, 18, 24)
                px[x, y] = col + (255,)

    atlas.paste(paint_box_faces(1, 22, 1, paint_bar_v), (uv, vv))
    gn.rectangle([uv + 1, vv + 1, uv + 1, vv + 22], fill=(140, 232, 255, 140))
    gr.rectangle([uv + 1, vv + 1, uv + 1, vv + 22], fill=(255, 36, 46, 210))

    # CRT Screen Portal 2x12x12
    us, vs = REGIONS["screen_portal"][0], REGIONS["screen_portal"][1]
    rng = random.Random(10402)

    def paint_screen(fname, sub, fw, fh):
        px = sub.load()
        for y in range(fh):
            for x in range(fw):
                if fname in ("left", "right"):
                    scan = (y % 2 == 0)
                    r = 28 if scan else 14
                    g = 96 if (scan and rng.random() < 0.45) else 22
                    b = 112 if scan else 30
                    if 3 <= x <= fw - 4 and 3 <= y <= fh - 4 and rng.random() < 0.28:
                        r, g, b = 154, 18, 28
                    px[x, y] = (r, g, b, 255)
                else:
                    px[x, y] = (22, 26, 32, 255)

    atlas.paste(paint_box_faces(2, 12, 12, paint_screen), (us, vs))
    gn.rectangle([us, vs + 12, us + 27, vs + 23], fill=(48, 218, 235, 175))
    gr.rectangle([us, vs + 12, us + 27, vs + 23], fill=(240, 32, 46, 220))

    # CRT Bezel 3x14x14
    ub, vb = REGIONS["screen_bezel"][0], REGIONS["screen_bezel"][1]

    def paint_bezel(_fname, sub, fw, fh):
        px = sub.load()
        for y in range(fh):
            for x in range(fw):
                edge = (x == 0 or y == 0 or x == fw - 1 or y == fh - 1)
                px[x, y] = (34, 36, 42, 255) if edge else (92, 94, 90, 255)

    atlas.paste(paint_box_faces(3, 14, 14, paint_bezel), (ub, vb))


def draw_bloody_arm(atlas):
    """Thick pale fleshy-white arm smeared in dark arterial blood (erupts from monitor)."""
    rng = random.Random(10403)
    specs = [("arm_upper", 4, 9, 4), ("arm_fore", 4, 9, 4), ("arm_hand", 4, 4, 3), ("arm_finger", 1, 4, 1)]
    for key, w, h, d in specs:
        u0, v0 = REGIONS[key][0], REGIONS[key][1]

        def paint(_fname, sub, fw, fh):
            px = sub.load()
            for y in range(fh):
                for x in range(fw):
                    # Pale corpse-white base skin
                    base_r = 228 + rng.randint(-8, 6)
                    base_g = 216 + rng.randint(-10, 6)
                    base_b = 210 + rng.randint(-10, 6)
                    # Heavy irregular blood smears, especially toward forearm/hand/fingers
                    blood_prob = 0.65 if key in ("arm_hand", "arm_finger") else (0.45 if key == "arm_fore" else 0.28)
                    drip = math.sin(x * 1.1 + y * 0.7) > 0.2
                    if drip and rng.random() < blood_prob:
                        px[x, y] = (clamp_u8(122 + rng.randint(-24, 24)), 10 + rng.randint(0, 12), 14 + rng.randint(0, 14), 255)
                    else:
                        px[x, y] = (clamp_u8(base_r), clamp_u8(base_g), clamp_u8(base_b), 255)

        atlas.paste(paint_box_faces(w, h, d, paint), (u0, v0))


def draw_dark_red_legs(atlas, glow_r):
    """Dark-red rendered items pulled out of the monitor as distorted spider/biped legs."""
    rng = random.Random(10404)
    specs = [
        ("leg_thigh", 4, 8, 5),
        ("leg_shin", 3, 8, 4),
        ("leg_foot", 5, 3, 6),
        ("leg_scrap_a", 4, 3, 4),
        ("leg_scrap_b", 3, 5, 3),
    ]
    gr = ImageDraw.Draw(glow_r)
    for key, w, h, d in specs:
        u0, v0 = REGIONS[key][0], REGIONS[key][1]

        def paint(_fname, sub, fw, fh):
            px = sub.load()
            for y in range(fh):
                for x in range(fw):
                    # Rendered-item monochrome crimson shading + scanline artifacts
                    scan = 1.0 if y % 2 == 0 else 0.78
                    edge = (x == 0 or y == 0 or x == fw - 1 or y == fh - 1)
                    if edge:
                        col = (56, 6, 10)
                    elif rng.random() < 0.14:
                        # Bright digital red rim/keycap glint
                        col = (198, 28, 38)
                    else:
                        v = (0.65 + 0.35 * math.sin(x * 0.9 + y * 0.6)) * scan
                        col = (clamp_u8(146 * v), clamp_u8(16 * v), clamp_u8(24 * v))
                    px[x, y] = col + (255,)

        atlas.paste(paint_box_faces(w, h, d, paint), (u0, v0))
        gr.rectangle([u0 + d, v0 + d, u0 + d + w - 1, v0 + d + h - 1], fill=(165, 16, 24, 110))


def build_textures():
    atlas = Image.new("RGBA", (ATLAS_W, ATLAS_H), (20, 16, 18, 255))
    glow_n = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow_r = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))

    draw_muscle_cube(atlas)
    draw_eye_photo(atlas, glow_n, glow_r, "eye_photo_l", (72, 126, 168), flipped=False)
    draw_eye_photo(atlas, glow_n, glow_r, "eye_photo_r", (94, 118, 76), flipped=True)
    draw_mouth_photo(atlas, glow_r)
    draw_ui_and_screen(atlas, glow_n, glow_r)
    draw_bloody_arm(atlas)
    draw_dark_red_legs(atlas, glow_r)

    TEX_DIR.mkdir(parents=True, exist_ok=True)
    ART.mkdir(parents=True, exist_ok=True)
    for out_dir in (TEX_DIR, ART):
        atlas.save(out_dir / "photoshop.png", optimize=True)
        glow_n.save(out_dir / "photoshop_glow.png", optimize=True)
        glow_r.save(out_dir / "photoshop_rage_glow.png", optimize=True)


def cube(origin, size, region_key, sub_offset=None, sub_rot=None):
    c = {
        "origin_mc": [float(v) for v in origin],
        "size_mc": [float(v) for v in size],
        "uv_region": [REGIONS[region_key][0], REGIONS[region_key][1]],
    }
    if sub_offset is not None or sub_rot is not None:
        c["needs_subpart"] = True
        c["subpart_offset_mc"] = [float(v) for v in (sub_offset or (0, 0, 0))]
        c["subpart_rot_rad_mc"] = [float(v) for v in (sub_rot or (0, 0, 0))]
    return c


def part(name, parent, pivot, cubes, rest_rot=(0.0, 0.0, 0.0)):
    return {
        "name": name,
        "parent": parent,
        "pivot_mc": [float(v) for v in pivot],
        "rest_rot_rad_mc": [float(v) for v in rest_rot],
        "cubes": cubes,
    }


def build_parts():
    # MC coords: y=24 is ground, y decreases upwards; -Z is forward (face direction).
    # BodyCube is 20x20x20 centered around Chassis pivot.
    # At STATUE_Y = 14.0, BodyCube bottom is y = 14 + 10 = 24 (resting cleanly on floor), top y = 4 (1.25m).
    # When legs extrude (PROWL_Y = -2.0), Chassis rises 16px (1.0m): BodyCube spans y = -12..8, top handles reach y=-13 (37px = 2.31m = 7ft 9in!).
    parts = [
        part("Chassis", "root", (0.0, 14.0, 0.0), []),
        part("BodyCube", "Chassis", (0.0, 0.0, 0.0), [
            cube((-10.0, -10.0, -10.0), (20.0, 20.0, 20.0), "muscle_cube"),
            # 8 Photoshop transform-box corner handles
            cube((-11.2, -11.2, -11.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((9.2, -11.2, -11.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((-11.2, 9.2, -11.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((9.2, 9.2, -11.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((-11.2, -11.2, 9.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((9.2, -11.2, 9.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((-11.2, 9.2, 9.2), (2.0, 2.0, 2.0), "transform_handle"),
            cube((9.2, 9.2, 9.2), (2.0, 2.0, 2.0), "transform_handle"),
            # Subtle Photoshop bounding frame bars on front
            cube((-11.0, -11.0, -10.8), (22.0, 1.0, 1.0), "frame_bar_h"),
            cube((-11.0, 10.0, -10.8), (22.0, 1.0, 1.0), "frame_bar_h"),
            cube((-11.0, -11.0, -10.8), (1.0, 22.0, 1.0), "frame_bar_v"),
            cube((10.0, -11.0, -10.8), (1.0, 22.0, 1.0), "frame_bar_v"),
        ]),
        # Completely flat photo-cutout face pasted onto the front (-Z) of the muscle cube
        part("FacePlate", "BodyCube", (0.0, 0.0, -10.1), []),
        part("EyePhotoL", "FacePlate", (-4.8, -4.0, -0.5), [
            cube((-3.5, -2.5, -0.5), (7.0, 5.0, 1.0), "eye_photo_l"),
        ], rest_rot=(0.0, 0.0, -0.05)),
        part("EyePhotoR", "FacePlate", (4.8, -3.6, -0.5), [
            cube((-3.5, -2.5, -0.5), (7.0, 5.0, 1.0), "eye_photo_r"),
        ], rest_rot=(0.0, 0.0, 0.06)),
        part("MouthPhoto", "FacePlate", (0.0, 4.2, -0.6), [
            cube((-6.0, -4.0, -0.5), (12.0, 8.0, 1.0), "mouth_photo"),
        ], rest_rot=(0.0, 0.0, -0.02)),

        # CRT Screen tear portal + bloody white arm (tucked inside right side when idle)
        part("ScreenPortal", "Chassis", (8.0, 1.0, -2.0), [
            cube((-1.5, -7.0, -7.0), (3.0, 14.0, 14.0), "screen_bezel"),
            cube((-1.0, -6.0, -6.0), (2.0, 12.0, 12.0), "screen_portal"),
        ]),
        part("ArmUpper", "ScreenPortal", (1.2, 0.0, 0.0), [
            cube((-2.0, -1.5, -2.0), (4.0, 9.0, 4.0), "arm_upper"),
        ]),
        part("ArmFore", "ArmUpper", (0.0, 7.5, 0.0), [
            cube((-2.0, -0.5, -2.0), (4.0, 9.0, 4.0), "arm_fore"),
        ]),
        part("ArmHand", "ArmFore", (0.0, 8.2, 0.0), [
            cube((-2.0, 0.0, -1.5), (4.0, 4.0, 3.0), "arm_hand"),
        ]),
        part("ArmThumb", "ArmHand", (-1.8, 2.0, -1.0), [
            cube((-0.5, 0.0, -0.5), (1.0, 4.0, 1.0), "arm_finger"),
        ]),
        part("ArmFingers", "ArmHand", (0.8, 3.8, 0.0), [
            cube((-1.8, 0.0, -0.8), (1.0, 4.0, 1.0), "arm_finger"),
            cube((-0.5, 0.0, -0.8), (1.0, 4.0, 1.0), "arm_finger"),
            cube((0.8, 0.0, -0.8), (1.0, 4.0, 1.0), "arm_finger"),
        ]),

        # Dark-red rendered item legs (hidden/tucked under Chassis until fed 3 items)
        part("LegRoot", "Chassis", (0.0, 9.0, 0.0), []),
    ]

    leg_specs = [
        ("LegFL", (-7.5, 0.0, -6.5), (0.0, 0.0, 0.0), (0.0, 0.0, -0.18)),
        ("LegFR", (7.5, 0.0, -6.5), (0.0, 0.0, 0.0), (0.0, 0.0, 0.18)),
        ("LegBL", (-7.5, 0.0, 6.5), (0.0, 0.0, 0.0), (0.0, 0.0, -0.18)),
        ("LegBR", (7.5, 0.0, 6.5), (0.0, 0.0, 0.0), (0.0, 0.0, 0.18)),
    ]
    for lname, hip_pos, _, splay in leg_specs:
        parts.append(part(f"{lname}_Upper", "LegRoot", hip_pos, [
            cube((-2.0, 0.0, -2.5), (4.0, 8.0, 5.0), "leg_thigh"),
            cube((-2.4, 2.2, -2.0), (4.0, 3.0, 4.0), "leg_scrap_a", sub_offset=(0.5, 0.0, 0.0), sub_rot=(0.15, 0.25, -0.12)),
        ], rest_rot=splay))
        parts.append(part(f"{lname}_Lower", f"{lname}_Upper", (0.0, 7.6, 0.0), [
            cube((-1.5, 0.0, -2.0), (3.0, 8.0, 4.0), "leg_shin"),
            cube((-1.6, 2.5, -1.8), (3.0, 5.0, 3.0), "leg_scrap_b", sub_offset=(-0.4, 0.0, 0.2), sub_rot=(-0.18, 0.10, 0.22)),
            cube((-2.5, 6.8, -3.5), (5.0, 3.0, 6.0), "leg_foot"),
        ]))
    return parts


ALL_JOINTS = [
    "Chassis", "BodyCube", "FacePlate", "EyePhotoL", "EyePhotoR", "MouthPhoto",
    "ScreenPortal", "ArmUpper", "ArmFore", "ArmHand", "ArmThumb", "ArmFingers",
    "LegRoot",
    "LegFL_Upper", "LegFL_Lower", "LegFR_Upper", "LegFR_Lower",
    "LegBL_Upper", "LegBL_Lower", "LegBR_Upper", "LegBR_Lower",
]

STATUE_Y = 14.0
PROWL_Y = -2.0


def base_pose(chassis_y=STATUE_Y, legs_folded=True):
    pose = {name: {"rot_rad_mc": [0.0, 0.0, 0.0]} for name in ALL_JOINTS}
    pose["Chassis"] = {"pos_mc": [0.0, float(chassis_y), 0.0], "rot_rad_mc": [0.0, 0.0, 0.0]}
    pose["EyePhotoL"]["rot_rad_mc"] = [0.0, 0.0, -0.05]
    pose["EyePhotoR"]["rot_rad_mc"] = [0.0, 0.0, 0.06]
    pose["MouthPhoto"]["rot_rad_mc"] = [0.0, 0.0, -0.02]
    # Tuck screen portal & bloody arm deep inside cube at rest
    pose["ScreenPortal"]["rot_rad_mc"] = [0.0, 1.57, 0.0]
    pose["ArmUpper"]["rot_rad_mc"] = [-1.45, 0.0, 0.0]
    pose["ArmFore"]["rot_rad_mc"] = [2.2, 0.0, 0.0]
    if legs_folded:
        for side, sx in (("FL", -1), ("FR", 1), ("BL", -1), ("BR", 1)):
            pose[f"Leg{side}_Upper"]["rot_rad_mc"] = [-1.55, 0.0, sx * 0.2]
            pose[f"Leg{side}_Lower"]["rot_rad_mc"] = [2.6, 0.0, 0.0]
    else:
        for side, sx in (("FL", -1), ("FR", 1), ("BL", -1), ("BR", 1)):
            sz = -0.18 if side.startswith("F") else 0.18
            pose[f"Leg{side}_Upper"]["rot_rad_mc"] = [sz, 0.0, sx * 0.18]
            pose[f"Leg{side}_Lower"]["rot_rad_mc"] = [-sz * 0.85, 0.0, -sx * 0.12]
    return pose


def kf(time_sec, overrides, chassis_y=STATUE_Y, legs_folded=True):
    pose = base_pose(chassis_y=chassis_y, legs_folded=legs_folded)
    for jname, val in overrides.items():
        if "pos" in val:
            pose[jname]["pos_mc"] = [float(x) for x in val["pos"]]
        if "rot" in val:
            pose[jname]["rot_rad_mc"] = [float(x) for x in val["rot"]]
    return {"time_sec": round(time_sec, 4), "joints": pose}


def build_animations():
    # 1. statue_idle (3.0s loop): eerily still statue with barely perceptible micro-jitter
    statue_frames = []
    for i in range(9):
        t = i * (3.0 / 8.0)
        ph = (i / 8.0) * math.tau
        eye_tw = 0.03 * math.sin(ph * 2.0)
        statue_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, 0.0, 0.0)},
            "BodyCube": {"rot": (0.015 * math.sin(ph), 0.02 * math.cos(ph), 0.0)},
            "EyePhotoL": {"rot": (0.0, 0.0, -0.05 + eye_tw)},
            "EyePhotoR": {"rot": (0.0, 0.0, 0.06 - eye_tw)},
            "MouthPhoto": {"rot": (0.0, 0.0, -0.02 + 0.02 * math.sin(ph))},
        }))

    # 2. pose_flattered (2.0s loop): camera vainly admired posture — tilted head/cube, happy perked eyes
    flatter_frames = []
    for i in range(9):
        t = i * (2.0 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        flatter_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, STATUE_Y - 0.6 - 0.3 * abs(s), 0.0), "rot": (-0.08, 0.22 * s, 0.10 * c)},
            "BodyCube": {"rot": (-0.06 + 0.04 * c, 0.14 * s, 0.08)},
            "EyePhotoL": {"rot": (-0.06, 0.0, -0.14 + 0.06 * s)},
            "EyePhotoR": {"rot": (-0.06, 0.0, 0.16 + 0.06 * s)},
            "MouthPhoto": {"rot": (0.04 * s, 0.0, 0.05 * c)},
        }))

    # 3. crop_deploy (1.5s one-shot): snaps upright with digital glitch tremors as crop box locks victim
    crop_frames = [
        kf(0.00, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, 0.0, 0.0)}}),
        kf(0.18, {
            "Chassis": {"pos": (0.35, STATUE_Y - 0.8, -0.25), "rot": (0.06, -0.08, 0.06)},
            "BodyCube": {"rot": (-0.05, 0.08, -0.04)},
            "EyePhotoL": {"rot": (0.0, 0.0, -0.14)},
            "EyePhotoR": {"rot": (0.0, 0.0, 0.14)},
            "MouthPhoto": {"rot": (0.12, 0.0, 0.04)},
        }),
        kf(0.45, {
            "Chassis": {"pos": (-0.4, STATUE_Y - 1.1, 0.2), "rot": (-0.04, 0.07, -0.07)},
            "BodyCube": {"rot": (0.04, -0.06, 0.05)},
            "EyePhotoL": {"rot": (0.0, 0.0, 0.02)},
            "EyePhotoR": {"rot": (0.0, 0.0, -0.02)},
            "MouthPhoto": {"rot": (-0.08, 0.0, -0.06)},
        }),
        kf(0.85, {
            "Chassis": {"pos": (0.2, STATUE_Y - 0.5, -0.15), "rot": (0.03, -0.04, 0.03)},
            "BodyCube": {"rot": (0.02, 0.03, -0.02)},
            "MouthPhoto": {"rot": (0.10, 0.0, 0.02)},
        }),
        kf(1.50, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, 0.0, 0.0)}}),
    ]

    # 4. crop_betrayal (1.4s one-shot): violent retaliation glitch spasm when attacked during photo
    betray_frames = [
        kf(0.00, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, 0.0, 0.0)}}),
        kf(0.12, {
            "Chassis": {"pos": (0.0, STATUE_Y - 2.2, -1.0), "rot": (-0.18, 0.25, -0.15)},
            "BodyCube": {"rot": (-0.10, -0.22, 0.12)},
            "EyePhotoL": {"rot": (0.0, 0.0, -0.35)},
            "EyePhotoR": {"rot": (0.0, 0.0, 0.35)},
            "MouthPhoto": {"rot": (0.20, 0.0, 0.16)},
        }),
        kf(0.32, {
            "Chassis": {"pos": (0.6, STATUE_Y - 1.5, 0.5), "rot": (0.16, -0.28, 0.18)},
            "BodyCube": {"rot": (0.14, 0.24, -0.14)},
            "EyePhotoL": {"rot": (0.0, 0.0, 0.24)},
            "EyePhotoR": {"rot": (0.0, 0.0, -0.24)},
            "MouthPhoto": {"rot": (-0.15, 0.0, -0.14)},
        }),
        kf(0.65, {
            "Chassis": {"pos": (-0.4, STATUE_Y - 0.9, -0.3), "rot": (-0.08, 0.12, -0.08)},
            "MouthPhoto": {"rot": (0.12, 0.0, 0.08)},
        }),
        kf(1.40, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, 0.0, 0.0)}}),
    ]

    # 5. arm_grab (2.2s one-shot): CRT portal pops out, bloody white arm lunges forward & yanks item in
    arm_frames = [
        kf(0.00, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0)}}),
        kf(0.28, {
            "Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, -0.12, 0.0)},
            "ScreenPortal": {"rot": (0.0, -0.45, 0.0)},
            "ArmUpper": {"rot": (-0.85, 0.0, 0.15)},
            "ArmFore": {"rot": (0.95, 0.0, 0.0)},
            "ArmHand": {"rot": (0.25, 0.0, 0.0)},
        }),
        kf(0.75, {
            "Chassis": {"pos": (0.0, STATUE_Y + 0.3, -0.5), "rot": (0.05, -0.20, 0.0)},
            "ScreenPortal": {"rot": (0.0, -1.05, 0.0)},
            "ArmUpper": {"rot": (-1.35, -0.15, 0.25)},
            "ArmFore": {"rot": (-0.18, 0.0, 0.0)},
            "ArmHand": {"rot": (-0.25, 0.0, 0.0)},
            "ArmThumb": {"rot": (-0.55, 0.0, -0.35)},
            "ArmFingers": {"rot": (-0.45, 0.0, 0.0)},
        }),
        kf(1.15, {
            "Chassis": {"pos": (0.0, STATUE_Y + 0.3, -0.4), "rot": (0.04, -0.18, 0.0)},
            "ScreenPortal": {"rot": (0.0, -1.05, 0.0)},
            "ArmUpper": {"rot": (-1.20, -0.10, 0.20)},
            "ArmFore": {"rot": (-0.35, 0.0, 0.0)},
            "ArmHand": {"rot": (0.35, 0.0, 0.0)},
            "ArmThumb": {"rot": (0.75, 0.0, 0.25)},
            "ArmFingers": {"rot": (1.05, 0.0, 0.0)},
        }),
        kf(1.75, {
            "Chassis": {"pos": (0.0, STATUE_Y, 0.0), "rot": (0.0, -0.06, 0.0)},
            "ScreenPortal": {"rot": (0.0, -0.35, 0.0)},
            "ArmUpper": {"rot": (-1.30, 0.0, 0.0)},
            "ArmFore": {"rot": (1.65, 0.0, 0.0)},
            "ArmThumb": {"rot": (0.55, 0.0, 0.20)},
            "ArmFingers": {"rot": (0.85, 0.0, 0.0)},
        }),
        kf(2.20, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0)}}),
    ]

    # 6. legs_extrude (1.8s one-shot): 4 dark-red rendered item legs wrench out and hoist body to 2.3m
    extrude_frames = [
        kf(0.00, {"Chassis": {"pos": (0.0, STATUE_Y, 0.0)}}, chassis_y=STATUE_Y, legs_folded=True),
        kf(0.35, {
            "Chassis": {"pos": (0.0, STATUE_Y - 3.0, 0.0), "rot": (0.14, 0.12, -0.08)},
            "BodyCube": {"rot": (-0.10, -0.10, 0.08)},
            "LegFL_Upper": {"rot": (-0.95, 0.0, -0.32)},
            "LegFL_Lower": {"rot": (1.45, 0.0, 0.0)},
            "LegFR_Upper": {"rot": (-0.95, 0.0, 0.32)},
            "LegFR_Lower": {"rot": (1.45, 0.0, 0.0)},
            "LegBL_Upper": {"rot": (0.75, 0.0, -0.32)},
            "LegBL_Lower": {"rot": (-1.25, 0.0, 0.0)},
            "LegBR_Upper": {"rot": (0.75, 0.0, 0.32)},
            "LegBR_Lower": {"rot": (-1.25, 0.0, 0.0)},
        }, chassis_y=STATUE_Y - 3.0, legs_folded=False),
        kf(0.95, {
            "Chassis": {"pos": (0.0, PROWL_Y - 1.5, 0.0), "rot": (-0.06, -0.08, 0.06)},
            "LegFL_Upper": {"rot": (-0.28, 0.0, -0.22)},
            "LegFL_Lower": {"rot": (0.34, 0.0, 0.15)},
            "LegFR_Upper": {"rot": (-0.28, 0.0, 0.22)},
            "LegFR_Lower": {"rot": (0.34, 0.0, -0.15)},
            "LegBL_Upper": {"rot": (0.28, 0.0, -0.22)},
            "LegBL_Lower": {"rot": (-0.34, 0.0, 0.15)},
            "LegBR_Upper": {"rot": (0.28, 0.0, 0.22)},
            "LegBR_Lower": {"rot": (-0.34, 0.0, -0.15)},
        }, chassis_y=PROWL_Y - 1.5, legs_folded=False),
        kf(1.80, {"Chassis": {"pos": (0.0, PROWL_Y, 0.0)}}, chassis_y=PROWL_Y, legs_folded=False),
    ]

    # 7. prowl_walk (1.2s loop): creepy 4-legged dark-red item stride with rigid floating cube
    walk_frames = []
    for i in range(9):
        t = i * (1.20 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        bob = abs(s) * 0.9
        walk_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, PROWL_Y - bob, 0.0), "rot": (0.04 + 0.03 * c, 0.08 * s, 0.06 * s)},
            "BodyCube": {"rot": (-0.03, -0.06 * s, -0.04 * s)},
            "EyePhotoL": {"rot": (0.0, 0.0, -0.06 + 0.04 * c)},
            "EyePhotoR": {"rot": (0.0, 0.0, 0.06 - 0.04 * c)},
            "MouthPhoto": {"rot": (0.06 * abs(s), 0.0, -0.02 + 0.04 * s)},
            "LegFL_Upper": {"rot": (-0.20 + 0.45 * s, 0.0, -0.18)},
            "LegFL_Lower": {"rot": (0.24 + max(0.0, -s) * 0.35, 0.0, 0.12)},
            "LegBR_Upper": {"rot": (0.20 + 0.45 * s, 0.0, 0.18)},
            "LegBR_Lower": {"rot": (-0.24 - max(0.0, s) * 0.35, 0.0, -0.12)},
            "LegFR_Upper": {"rot": (-0.20 - 0.45 * s, 0.0, 0.18)},
            "LegFR_Lower": {"rot": (0.24 + max(0.0, s) * 0.35, 0.0, -0.12)},
            "LegBL_Upper": {"rot": (0.20 - 0.45 * s, 0.0, -0.18)},
            "LegBL_Lower": {"rot": (-0.24 - max(0.0, -s) * 0.35, 0.0, 0.12)},
        }, chassis_y=PROWL_Y - bob, legs_folded=False))

    return {
        "statue_idle": {"loop": True, "keyframes": statue_frames},
        "pose_flattered": {"loop": True, "keyframes": flatter_frames},
        "crop_deploy": {"loop": False, "keyframes": crop_frames},
        "crop_betrayal": {"loop": False, "keyframes": betray_frames},
        "arm_grab": {"loop": False, "keyframes": arm_frames},
        "legs_extrude": {"loop": False, "keyframes": extrude_frames},
        "prowl_walk": {"loop": True, "keyframes": walk_frames},
    }


def save_spawn_egg():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rng = random.Random(104104)
    inside = set()
    for y in range(16):
        for x in range(16):
            t = (y - 1) / 14.0
            rx = 5.2 * (0.70 + 0.30 * min(1.0, t * 1.6))
            if ((x + 0.5 - 8) / rx) ** 2 + ((y + 0.5 - 8.7) / 6.7) ** 2 <= 1:
                inside.add((x, y))
    for x, y in inside:
        edge = any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            # Photoshop selection box alternating black/white border
            col = (242, 248, 255) if (x + y) % 2 == 0 else (16, 18, 24)
        elif y in (6, 7) and x in (5, 6, 9, 10):
            # Two flat human eyes
            col = (244, 244, 246) if x in (5, 9) else (28, 84, 118)
        elif 9 <= y <= 11 and 6 <= x <= 9:
            # Snarling bulldog mouth cutout
            col = (240, 234, 218) if (y == 9 and x in (6, 9)) else ((206, 96, 110) if y == 11 else (36, 12, 16))
        else:
            # Muscle cube crimson striations
            col = (166, 36, 40) if (x + y + rng.randrange(2)) % 3 == 0 else (112, 20, 26)
        img.putpixel((x, y), col + (255,))

    tex_dir = ASSETS / "textures/item/monsters"
    tex_dir.mkdir(parents=True, exist_ok=True)
    img.save(tex_dir / "photoshop_spawn_egg.png", optimize=True)

    m_path = ASSETS / "models/item/monsters/photoshop_spawn_egg.json"
    m_path.parent.mkdir(parents=True, exist_ok=True)
    m_path.write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "noclip_backrooms:item/monsters/photoshop_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")

    i_path = ASSETS / "items/photoshop_spawn_egg.json"
    i_path.parent.mkdir(parents=True, exist_ok=True)
    i_path.write_text(json.dumps({
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/photoshop_spawn_egg"},
    }, indent=2) + "\n", encoding="utf8")


def main():
    build_textures()
    spec = {
        "entity_id": "noclip_backrooms:photoshop",
        "display_name_zh_tw": "Photoshop",
        "display_name_en_us": "Photoshop",
        "texture_atlas": {
            "file": "photoshop.png",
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
    save_spawn_egg()

    parts = spec["parts"]
    cubes = sum(len(p["cubes"]) for p in parts)
    print(f"Photoshop: {len(parts)} joints, {cubes} cubes, {len(spec['animations'])} animations -> {SPEC_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
