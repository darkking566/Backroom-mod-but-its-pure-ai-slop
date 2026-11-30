"""Generates Entity 36 ("人製品售貨機" / "Cannibal Cuisine") 512x512 texture atlases
(base + dormant cool showcase glow + blood-red hyper-rage glow),
Route A BoxRig spec (23 articulated joints, sculpted cabinet/hatches/skeletal limbs, 7 smooth 24fps clips),
and 16x16 item icons + item model definitions (spawn egg, snack, blood soda drink).

Pure Python + Pillow (no numpy required).
Run: py -3 tools/make_cannibal_cuisine.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
ART = ROOT / "art/monsters/cannibal_cuisine"
SPEC_OUT = ASSETS / "monsters/cannibal_cuisine.json"
ART_SPEC_OUT = ART / "cannibal_cuisine_minecraft_spec.json"
TEX_DIR = ASSETS / "textures/entity"

ATLAS_W = 512
ATLAS_H = 512

# Region map on the 512x512 atlas.
# Every box UV footprint: width = 2*(d+w), height = d+h.
# Main cabinet shell is 20 x 30 x 12 -> 2*(12+20)=64 wide, 12+30=42 tall -> fits comfortably inside (0,0)-(64,42).
# Wait: BoxRig.layer() passes origin_mc/size_mc as floats directly to CubeListBuilder.addBox(),
# where Minecraft allocates integer floor/ceil pixels from uv_region! Using integer sizes for main panels
# guarantees crisp face alignment on front/back/left/right/top/bottom.
REGIONS = {
    "cabinet_shell": (4, 4, 68, 46),       # dedicated 20x30x12 box UV: front/back/sides/top/bottom
    "glass_showcase": (80, 4, 64, 44),     # dedicated 12x16x4 showcase window
    "control_panel": (152, 4, 48, 44),     # dedicated 5x16x2 control column
    "back_plaque": (208, 4, 48, 36),       # dedicated 14x8x1 Eric Family plaque
    "rear_hatch": (264, 4, 56, 42),        # dedicated 12x14x2 rear corpse compartment door
    "chute_door": (328, 4, 48, 32),        # dedicated 11x5x2 lower delivery chute door
    "hatch_panel": (384, 4, 64, 36),       # top/bottom hinged metal hatch slabs
    "metal_bone": (4, 60, 120, 120),       # oiled dark gunmetal-coated 54-inch skeletal limbs
    "bone_white": (132, 60, 120, 120),     # bleached ivory bone for severed dispenser hand & inner skull
    "flesh_dark": (260, 60, 120, 120),     # dark rotting cavity, meat snacks, crimson blood soda
    "cabinet_trim": (388, 60, 120, 120),   # dark industrial steel trim, rubber feet, louvers
}


def clamp_u8(v):
    return 0 if v < 0 else (255 if v > 255 else int(round(v)))


def draw_cabinet_shell(atlas):
    """Paints exact Minecraft box-UV faces for the 20x30x12 main vending machine body at uv=(4,4)."""
    u0, v0 = REGIONS["cabinet_shell"][0], REGIONS["cabinet_shell"][1]
    w, h, d = 20, 30, 12
    # MC box UV layout:
    # top:    (u0+d,       v0,     w, d)
    # bottom: (u0+d+w,     v0,     w, d)
    # left:   (u0,         v0+d,   d, h)
    # front:  (u0+d,       v0+d,   w, h)
    # right:  (u0+d+w,     v0+d,   d, h)
    # back:   (u0+d+w+d,   v0+d,   w, h)
    rng = random.Random(3601)
    img = Image.new("RGBA", (2 * (d + w), d + h), (26, 30, 38, 255))
    px = img.load()

    def paint_brushed(rx, ry, rw, rh, base=(30, 35, 44), accent=(52, 58, 70), grime=True):
        for yy in range(ry, ry + rh):
            streak = math.sin(yy * 0.55) * 4.0
            for xx in range(rx, rx + rw):
                n = rng.randint(-5, 5) + streak
                # Grime near bottom and edges
                edge = (xx == rx or xx == rx + rw - 1 or yy == ry or yy == ry + rh - 1)
                low_rust = grime and (yy - ry > rh * 0.78) and rng.random() < 0.25
                if edge:
                    col = (18, 20, 26)
                elif low_rust:
                    col = (56, 34, 28)
                else:
                    t = max(0.0, min(1.0, 0.35 + n * 0.03))
                    col = tuple(clamp_u8(base[i] + (accent[i] - base[i]) * t) for i in range(3))
                px[xx, yy] = col + (255,)

    # Paint all 6 faces with weathered dark industrial blue-crimson enamel
    paint_brushed(d, 0, w, d, (24, 28, 36), (40, 46, 56), grime=False)         # top
    paint_brushed(d + w, 0, w, d, (14, 15, 18), (24, 25, 30), grime=False)     # bottom
    paint_brushed(0, d, d, h, (28, 33, 42), (46, 52, 64))                      # left
    paint_brushed(d, d, w, h, (32, 36, 46), (54, 60, 74))                      # front
    paint_brushed(d + w, d, d, h, (28, 33, 42), (46, 52, 64))                  # right
    paint_brushed(d + w + d, d, w, h, (24, 27, 34), (42, 46, 56))              # back

    draw = ImageDraw.Draw(img)

    # Front face details (offset fx=d, fy=d, size 20x30)
    fx, fy = d, d
    # Header crimson/maroon vintage soda stripe + faded logo bar
    draw.rectangle([fx + 1, fy + 1, fx + 18, fy + 4], fill=(116, 22, 28, 255))
    draw.rectangle([fx + 2, fy + 2, fx + 17, fy + 3], fill=(164, 34, 38, 255))
    # Dark recessed bay behind showcase & chute
    draw.rectangle([fx + 2, fy + 5, fx + 13, fy + 20], fill=(14, 12, 14, 255))
    # Lower delivery chute surround
    draw.rectangle([fx + 2, fy + 22, fx + 14, fy + 27], fill=(12, 13, 16, 255))
    draw.rectangle([fx + 1, fy + 21, fx + 15, fy + 21], fill=(74, 80, 92, 255))
    # Dried rust/blood smudge below delivery chute
    for sy in range(fy + 27, fy + 29):
        for sx in range(fx + 4, fx + 12):
            if rng.random() < 0.65:
                px[sx, sy] = (84, 18, 20, 255)

    # Side cooling vents on left & right faces
    for sx_off in (0, d + w):
        for vy in range(d + 21, d + 27, 2):
            draw.line([sx_off + 2, vy, sx_off + d - 3, vy], fill=(10, 12, 16, 255))
        # Subtle vintage red stripe wrap on upper side
        draw.rectangle([sx_off + 1, d + 1, sx_off + d - 2, d + 3], fill=(96, 20, 26, 255))

    # Back face details (offset bx=d+w+d, by=d, size 20x30):
    # Industrial seam, cooling louvers, power cord stub, and high-contrast label backing
    bx, by = d + w + d, d
    draw.rectangle([bx + 2, by + 3, bx + 17, by + 19], outline=(14, 16, 20, 255))
    for vy in range(by + 22, by + 28, 2):
        draw.line([bx + 3, vy, bx + 16, vy], fill=(10, 11, 14, 255))
    # Bolted warning corner rivets
    for rx, ry in ((bx + 2, by + 2), (bx + 17, by + 2), (bx + 2, by + 20), (bx + 17, by + 20)):
        px[rx, ry] = (140, 144, 152, 255)

    atlas.paste(img, (u0, v0))


def draw_glass_showcase(atlas, glow_normal, glow_rage):
    """Paints the 12x16x4 front showcase window with shelves of wrapped meat snacks & blood bottles."""
    u0, v0 = REGIONS["glass_showcase"][0], REGIONS["glass_showcase"][1]
    w, h, d = 12, 16, 4
    img = Image.new("RGBA", (2 * (d + w), d + h), (16, 20, 24, 255))
    glow_n = Image.new("RGBA", (2 * (d + w), d + h), (0, 0, 0, 0))
    glow_r = Image.new("RGBA", (2 * (d + w), d + h), (0, 0, 0, 0))

    draw = ImageDraw.Draw(img)
    gn = ImageDraw.Draw(glow_n)
    gr = ImageDraw.Draw(glow_r)

    fx, fy = d, d
    # Dark chilled interior cavity
    draw.rectangle([fx, fy, fx + w - 1, fy + h - 1], fill=(22, 16, 18, 255))
    # Pale fluorescent backlight along top & inner frame
    draw.rectangle([fx, fy, fx + w - 1, fy + 1], fill=(184, 198, 178, 255))
    gn.rectangle([fx + 1, fy + 1, fx + w - 2, fy + h - 2], fill=(95, 112, 92, 115))
    gn.rectangle([fx + 1, fy, fx + w - 2, fy + 1], fill=(215, 232, 205, 225))
    gr.rectangle([fx + 1, fy + 1, fx + w - 2, fy + h - 2], fill=(210, 24, 26, 190))
    gr.rectangle([fx + 1, fy, fx + w - 2, fy + 1], fill=(255, 52, 46, 255))

    # Three steel shelves + eerie organ/blood products (no rotating coils, dark trays)
    for row_idx, sy in enumerate((fy + 4, fy + 9, fy + 14)):
        draw.line([fx + 1, sy, fx + w - 2, sy], fill=(92, 98, 108, 255))
        # Items sitting above shelf
        if row_idx == 0:
            # Candy-wrapped meat chunks & small organ jars
            for ix, col in ((1, (166, 48, 42)), (4, (205, 190, 168)), (7, (132, 26, 30)), (9, (186, 86, 74))):
                draw.rectangle([fx + ix, sy - 2, fx + ix + 1, sy - 1], fill=col + (255,))
        elif row_idx == 1:
            # Clear bottles half-filled with dark crimson blood-soda
            for ix in (1, 4, 7, 9):
                draw.rectangle([fx + ix, sy - 3, fx + ix + 1, sy - 2], fill=(168, 198, 208, 255))
                draw.rectangle([fx + ix, sy - 2, fx + ix + 1, sy - 1], fill=(156, 16, 22, 255))
                gr.rectangle([fx + ix, sy - 2, fx + ix + 1, sy - 1], fill=(220, 26, 32, 200))
        else:
            # Pale bone/tooth bags & dark heart silhouette
            draw.rectangle([fx + 1, sy - 3, fx + 3, sy - 1], fill=(212, 204, 186, 255))
            draw.rectangle([fx + 5, sy - 3, fx + 7, sy - 1], fill=(124, 20, 28, 255))
            draw.rectangle([fx + 9, sy - 3, fx + 10, sy - 1], fill=(178, 166, 150, 255))

    # Diagonal glass specular reflection sheen
    for k in range(10):
        gx = fx + 1 + k
        gy = fy + 2 + k
        if gx < fx + w - 1 and gy < fy + h - 1:
            r, g, b, _ = img.getpixel((gx, gy))
            img.putpixel((gx, gy), (clamp_u8(r + 36), clamp_u8(g + 44), clamp_u8(b + 48), 255))

    atlas.paste(img, (u0, v0))
    glow_normal.paste(glow_n, (u0, v0))
    glow_rage.paste(glow_r, (u0, v0))


def draw_control_panel(atlas, glow_normal, glow_rage):
    """Paints the 5x16x2 right-hand letter/number keypad column with glowing 0.00 readout."""
    u0, v0 = REGIONS["control_panel"][0], REGIONS["control_panel"][1]
    w, h, d = 5, 16, 2
    img = Image.new("RGBA", (2 * (d + w), d + h), (26, 30, 36, 255))
    glow_n = Image.new("RGBA", (2 * (d + w), d + h), (0, 0, 0, 0))
    glow_r = Image.new("RGBA", (2 * (d + w), d + h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    gn = ImageDraw.Draw(glow_n)
    gr = ImageDraw.Draw(glow_r)

    fx, fy = d, d
    draw.rectangle([fx, fy, fx + w - 1, fy + h - 1], fill=(38, 42, 50, 255))
    # Price readout (always free: 0.00 green LED in dormant, red glitch in rage)
    draw.rectangle([fx + 1, fy + 1, fx + 3, fy + 3], fill=(10, 14, 12, 255))
    draw.point((fx + 1, fy + 2), fill=(72, 235, 118, 255))
    draw.point((fx + 3, fy + 2), fill=(72, 235, 118, 255))
    gn.rectangle([fx + 1, fy + 2, fx + 3, fy + 2], fill=(64, 240, 112, 230))
    gr.rectangle([fx + 1, fy + 2, fx + 3, fy + 2], fill=(255, 36, 36, 255))

    # Two distinct buttons (letter + number) + keypad grid
    draw.rectangle([fx + 1, fy + 5, fx + 2, fy + 6], fill=(182, 186, 194, 255))  # letter key
    draw.rectangle([fx + 3, fy + 5, fx + 3, fy + 6], fill=(168, 42, 46, 255))   # number key
    gn.point((fx + 3, fy + 5), fill=(255, 76, 62, 210))
    gr.rectangle([fx + 1, fy + 5, fx + 3, fy + 6], fill=(255, 48, 40, 245))

    for ky in (8, 10, 12):
        draw.point((fx + 1, ky), fill=(120, 126, 136, 255))
        draw.point((fx + 3, ky), fill=(120, 126, 136, 255))
    # Blocked coin slot (no money needed)
    draw.rectangle([fx + 2, fy + 14, fx + 2, fy + 15], fill=(14, 14, 18, 255))

    atlas.paste(img, (u0, v0))
    glow_normal.paste(glow_n, (u0, v0))
    glow_rage.paste(glow_r, (u0, v0))


def draw_back_plaque(atlas):
    """Paints the 14x5.5x1 brass/steel Eric Family nameplate on the back of the machine."""
    u0, v0 = REGIONS["back_plaque"][0], REGIONS["back_plaque"][1]
    w, h, d = 14, 6, 1
    img = Image.new("RGBA", (2 * (d + w), d + h), (78, 66, 46, 255))
    draw = ImageDraw.Draw(img)
    for ox in (d, d + w + d):
        draw.rectangle([ox, d, ox + w - 1, d + h - 1], fill=(168, 142, 86, 255), outline=(44, 34, 22, 255))
        for rx, ry in ((ox + 1, d + 1), (ox + w - 2, d + 1), (ox + 1, d + h - 2), (ox + w - 2, d + h - 2)):
            img.putpixel((rx, ry), (32, 24, 18, 255))
        draw.line([ox + 3, d + 1, ox + w - 4, d + 1], fill=(38, 18, 16, 255))
        draw.line([ox + 2, d + 3, ox + w - 3, d + 3], fill=(44, 30, 18, 255))
        draw.line([ox + 4, d + 4, ox + w - 5, d + 4], fill=(116, 24, 24, 255))
    atlas.paste(img, (u0, v0))


def draw_rear_hatch(atlas, glow_rage):
    """Paints the 12x14x2 bolted rear compartment door concealing the 3 corpses."""
    u0, v0 = REGIONS["rear_hatch"][0], REGIONS["rear_hatch"][1]
    w, h, d = 12, 14, 2
    img = Image.new("RGBA", (2 * (d + w), d + h), (24, 26, 32, 255))
    glow_r = Image.new("RGBA", (2 * (d + w), d + h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    gr = ImageDraw.Draw(glow_r)

    for ox in (d, d + w + d):
        draw.rectangle([ox, d, ox + w - 1, d + h - 1], fill=(34, 38, 46, 255), outline=(14, 16, 20, 255))
        draw.rectangle([ox + 2, d + 2, ox + w - 3, d + h - 3], outline=(22, 24, 30, 255))
        # Heavy hinges on left & latches on right
        draw.rectangle([ox, d + 2, ox + 1, d + 4], fill=(64, 68, 76, 255))
        draw.rectangle([ox, d + 9, ox + 1, d + 11], fill=(64, 68, 76, 255))
        draw.rectangle([ox + w - 2, d + 6, ox + w - 1, d + 8], fill=(102, 42, 38, 255))
        # Faint crimson seam glow in hyper-rage
        gr.rectangle([ox + 1, d + 1, ox + w - 2, d + h - 2], outline=(190, 22, 24, 140))
    atlas.paste(img, (u0, v0))
    glow_rage.paste(glow_r, (u0, v0))


def draw_chute_and_hatches(atlas, glow_rage):
    """Paints the 11x5x2 lower chute door and 14x2x10 top/bottom concealed hatch slabs."""
    u0, v0 = REGIONS["chute_door"][0], REGIONS["chute_door"][1]
    img = Image.new("RGBA", (44, 24), (16, 18, 22, 255))
    draw = ImageDraw.Draw(img)
    draw.rectangle([0, 0, 43, 23], fill=(22, 24, 30, 255))
    draw.line([2, 4, 26, 4], fill=(82, 88, 98, 255))
    draw.rectangle([2, 5, 13, 6], fill=(120, 28, 30, 255))
    atlas.paste(img, (u0, v0))

    hu, hv = REGIONS["hatch_panel"][0], REGIONS["hatch_panel"][1]
    himg = Image.new("RGBA", (56, 20), (28, 32, 38, 255))
    hdraw = ImageDraw.Draw(himg)
    hdraw.rectangle([0, 0, 55, 19], fill=(28, 32, 40, 255), outline=(14, 16, 20, 255))
    for rx in range(4, 52, 8):
        hdraw.line([rx, 2, rx, 17], fill=(18, 20, 26, 255))
    atlas.paste(himg, (hu, hv))

    # Subtle red seam on hatch edges during rage
    gr = ImageDraw.Draw(glow_rage)
    gr.rectangle([hu, hv, hu + 55, hv + 19], outline=(180, 24, 24, 110))


def make_material_tile(seed, base_rgb, delta_rgb, mode):
    rng = random.Random(seed)
    size = 112
    img = Image.new("RGBA", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            n = rng.uniform(-0.14, 0.14)
            if mode == "metal_bone":
                # Oiled dark metallic paint over skeletal ridges
                ridge = math.sin(y * 0.45) * 0.18 + math.sin((x + y) * 0.22) * 0.10
                sheen = 0.25 if (x % 17 < 2 and y % 11 < 3) else 0.0
                t = 0.46 + ridge + sheen + n
            elif mode == "bone_white":
                # Bleached aged ivory bone with hairline cracks
                grain = math.sin(x * 0.35 + math.sin(y * 0.15)) * 0.14
                crack = -0.26 if ((x * 5 + y * 9) % 47 == 0) else 0.0
                t = 0.56 + grain + crack + n * 0.65
            elif mode == "flesh_dark":
                # Necrotic dark crimson-brown flesh & viscera
                vein = math.sin(y * 0.28 + math.sin(x * 0.20) * 1.6) * 0.22
                t = 0.48 + vein + n
            else:
                # Weathered steel trim & rubber feet
                streak = math.sin(x * 0.40) * 0.14
                t = 0.45 + streak + n
            t = max(0.0, min(1.0, t))
            col = tuple(clamp_u8(base_rgb[i] + (delta_rgb[i] - base_rgb[i]) * t) for i in range(3))
            px[x, y] = col + (255,)
    return img


def build_textures():
    TEX_DIR.mkdir(parents=True, exist_ok=True)
    ART.mkdir(parents=True, exist_ok=True)

    atlas = Image.new("RGBA", (ATLAS_W, ATLAS_H), (18, 20, 26, 255))
    glow_normal = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))
    glow_rage = Image.new("RGBA", (ATLAS_W, ATLAS_H), (0, 0, 0, 0))

    draw_cabinet_shell(atlas)
    draw_glass_showcase(atlas, glow_normal, glow_rage)
    draw_control_panel(atlas, glow_normal, glow_rage)
    draw_back_plaque(atlas)
    draw_rear_hatch(atlas, glow_rage)
    draw_chute_and_hatches(atlas, glow_rage)

    tiles = {
        "metal_bone": make_material_tile(3611, (38, 42, 50), (96, 104, 118), "metal_bone"),
        "bone_white": make_material_tile(3612, (168, 158, 140), (232, 224, 206), "bone_white"),
        "flesh_dark": make_material_tile(3613, (46, 14, 18), (118, 26, 30), "flesh_dark"),
        "cabinet_trim": make_material_tile(3614, (16, 18, 22), (48, 52, 62), "cabinet_trim"),
    }
    for name, tile in tiles.items():
        u, v, _, _ = REGIONS[name]
        atlas.paste(tile, (u, v))

    # Add glowing red eyes on the interior head region in rage glow
    fu, fv, _, _ = REGIONS["flesh_dark"]
    gr = ImageDraw.Draw(glow_rage)
    gr.rectangle([fu + 4, fv + 4, fu + 20, fv + 14], fill=(245, 34, 34, 220))

    atlas.save(TEX_DIR / "cannibal_cuisine.png", optimize=True)
    atlas.save(ART / "cannibal_cuisine.png", optimize=True)
    glow_normal.save(TEX_DIR / "cannibal_cuisine_glow.png", optimize=True)
    glow_normal.save(ART / "cannibal_cuisine_glow.png", optimize=True)
    glow_rage.save(TEX_DIR / "cannibal_cuisine_rage_glow.png", optimize=True)
    glow_rage.save(ART / "cannibal_cuisine_rage_glow.png", optimize=True)


def cube(origin, size, region="cabinet_trim", rot=None, offset=None, uv_pad=2):
    u, v, rw, rh = REGIONS[region]
    w, h, d = size
    # Dedicated exact-fit UV regions start directly at (u, v); material tiles pad inward
    pad = 0 if region in (
        "cabinet_shell", "glass_showcase", "control_panel",
        "back_plaque", "rear_hatch", "chute_door", "hatch_panel"
    ) else uv_pad
    assert u + pad + 2 * (d + w) <= ATLAS_W and v + pad + d + h <= ATLAS_H, (
        f"UV out of bounds for {region} size={size}"
    )
    c = {
        "origin_mc": [round(float(x), 3) for x in origin],
        "size_mc": [round(float(x), 3) for x in size],
        "region": region,
        "uv_region": [u + pad, v + pad],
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

    # 1. Chassis: root pivot at (0, 10.0, 0).
    # Main cabinet spans y in [-16, +14] relative to Chassis -> world y in [-6.0, 24.0].
    # Rubber feet sit at y = 13.0..14.0 -> world y = 23.0..24.0 flush on ground!
    # Forward in Minecraft EntityModel is -Z; back is +Z.
    parts.append(part("Chassis", "root", (0.0, 10.0, 0.0), [
        # Main vending cabinet (20x30x12)
        cube((-10.0, -16.0, -6.0), (20.0, 29.0, 12.0), "cabinet_shell"),
        # Recessed front glass showcase (left-center)
        cube((-8.2, -10.0, -6.3), (12.0, 16.0, 4.0), "glass_showcase"),
        # Right-hand keypad & 0.00 digital display column
        cube((4.2, -10.0, -6.35), (5.0, 16.0, 2.0), "control_panel"),
        # Back-side Eric Family brass warning plaque (clearly visible ABOVE the rear hatch)
        cube((-7.0, -14.2, 5.55), (14.0, 5.5, 1.0), "back_plaque"),
        # Four heavy rubber base pads bringing bottom cleanly to y=14.0 (world y=24.0)
        cube((-9.2, 13.0, -5.2), (3.0, 1.0, 3.0), "cabinet_trim"),
        cube((6.2, 13.0, -5.2), (3.0, 1.0, 3.0), "cabinet_trim"),
        cube((-9.2, 13.0, 2.2), (3.0, 1.0, 3.0), "cabinet_trim"),
        cube((6.2, 13.0, 2.2), (3.0, 1.0, 3.0), "cabinet_trim"),
    ]))

    # 2. ChuteFlap: hinged lower-front delivery door (y=7..12 relative to Chassis)
    # Pivoted at bottom or swings inward/upward cleanly so the severed hand is clearly visible above!
    parts.append(part("ChuteFlap", "Chassis", (-2.2, 6.8, -6.1), [
        cube((-5.5, 0.0, -0.4), (11.0, 5.0, 2.0), "chute_door"),
    ]))

    # 3-5. Severed white skeletal dispenser arm/hand/fingers tucked INSIDE cabinet at rest
    # Rest pose keeps all boxes inside z >= -2.5 (well behind -6.0 front face).
    parts.append(part("DispenserArm", "Chassis", (-2.2, 9.0, 1.5), [
        cube((-0.9, -0.9, -7.0), (1.8, 1.8, 7.2), "bone_white"),
    ], rest=(-1.45, 0.0, 0.0)))
    parts.append(part("DispenserHand", "DispenserArm", (0.0, 0.0, -6.8), [
        cube((-1.4, -0.55, -2.8), (2.8, 1.1, 3.0), "bone_white"),
    ]))
    parts.append(part("DispenserFingers", "DispenserHand", (0.0, 0.0, -2.7), [
        cube((-1.3, -0.4, -2.5), (0.55, 0.75, 2.6), "bone_white"),
        cube((-0.3, -0.4, -2.8), (0.60, 0.75, 2.9), "bone_white"),
        cube((0.75, -0.4, -2.5), (0.55, 0.75, 2.6), "bone_white"),
    ]))

    # 6-7. Rear corpse compartment hatch + sunken jaw-trembling head (inside cabinet)
    parts.append(part("RearHatch", "Chassis", (-6.0, 10.5, 5.15), [
        cube((0.0, -14.0, -0.4), (12.0, 14.0, 2.0), "rear_hatch"),
    ]))
    parts.append(part("InnerHead", "Chassis", (0.0, -4.0, 2.5), [
        cube((-2.4, -2.8, -2.0), (4.8, 5.2, 4.4), "flesh_dark"),
        cube((-2.1, 1.6, -1.8), (4.2, 1.6, 3.6), "bone_white"),
    ]))

    # 8. TopHatch: roof trapdoor (hinged at rear top edge z=3.5, y=-16.05)
    parts.append(part("TopHatch", "Chassis", (0.0, -16.05, 3.5), [
        cube((-7.0, -0.6, -7.8), (14.0, 1.2, 8.0), "hatch_panel"),
    ]))

    # 9-14. Twin 54-inch Metallic-Coated Skeletal Weapon Arms (tucked completely inside upper core at rest!)
    # When tucked: TopArmUpper rests straight down inside core (+1.57 pitch? No: +Z is back, +Y is down!
    # In rest pose, TopArmUpper builds along +Y from (sx*4.5, -12.0, 0.0) downward 8.5 units -> y in [-12.0, -3.5],
    # and TopArmFore bends -Z/+Y or straight down inside [-8, 8] x [-12, 10] x [-3, 3]!)
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"TopArmUpper_{side}", "Chassis", (sx * 4.4, -12.0, 0.5), [
            cube((-0.9, 0.0, -0.9), (1.8, 9.0, 1.8), "metal_bone"),
            cube((-1.1, -0.6, -1.1), (2.2, 1.8, 2.2), "metal_bone"),
        ], rest=(0.0, 0.0, sx * 0.06)))
        parts.append(part(f"TopArmFore_{side}", f"TopArmUpper_{side}", (0.0, 8.5, 0.0), [
            cube((-0.8, 0.0, -0.8), (1.6, 8.5, 1.6), "metal_bone"),
            cube((-1.0, 7.6, -1.0), (2.0, 1.6, 2.0), "metal_bone"),
        ], rest=(0.15, 0.0, -sx * 0.14)))
        parts.append(part(f"TopHand_{side}", f"TopArmFore_{side}", (0.0, 8.3, 0.0), [
            # Skeletal palm + 3 long metallic-bone claw blades (4.8u long)
            cube((-1.4, 0.0, -0.7), (2.8, 2.6, 1.4), "metal_bone"),
            cube((-1.3, 2.4, -0.45), (0.55, 3.6, 0.9), "metal_bone"),
            cube((-0.28, 2.4, -0.45), (0.56, 4.1, 0.9), "metal_bone"),
            cube((0.75, 2.4, -0.45), (0.55, 3.6, 0.9), "metal_bone"),
        ], rest=(-0.25, 0.0, 0.0)))

    # 15. BottomHatch: lower floor trapdoor
    parts.append(part("BottomHatch", "Chassis", (0.0, 12.6, 3.5), [
        cube((-7.0, -0.5, -7.8), (14.0, 1.0, 8.0), "hatch_panel"),
    ]))

    # 16-21. Twin 54-inch Metallic-Coated Skeletal Walking Legs/Hands (tucked completely inside at rest!)
    # At rest: BotLegUpper points UPWARD into the hollow lower cavity (y from +10 up to +2),
    # and BotLegLower folds back down inside! When awakened, Chassis lifts +BotLeg unfolds down to y=24.0.
    for side, sx in (("L", -1.0), ("R", 1.0)):
        parts.append(part(f"BotLegUpper_{side}", "Chassis", (sx * 4.4, 10.5, 0.0), [
            cube((-1.0, 0.0, -1.0), (2.0, 9.2, 2.0), "metal_bone"),
            cube((-1.2, -0.6, -1.2), (2.4, 1.8, 2.4), "metal_bone"),
        ], rest=(3.02, 0.0, -sx * 0.06)))
        parts.append(part(f"BotLegLower_{side}", f"BotLegUpper_{side}", (0.0, 8.8, 0.0), [
            cube((-0.85, 0.0, -0.85), (1.7, 9.2, 1.7), "metal_bone"),
        ], rest=(-2.95, 0.0, 0.0)))
        parts.append(part(f"BotHandFoot_{side}", f"BotLegLower_{side}", (0.0, 8.8, 0.0), [
            # Giant 5-fingered metallic skeletal hand used as a foot
            cube((-1.6, 0.0, -2.8), (3.2, 1.4, 4.0), "metal_bone"),
            cube((-1.5, 0.2, -5.0), (0.65, 1.1, 2.4), "metal_bone"),
            cube((-0.32, 0.2, -5.4), (0.65, 1.1, 2.8), "metal_bone"),
            cube((0.85, 0.2, -5.0), (0.65, 1.1, 2.4), "metal_bone"),
        ], rest=(0.0, 0.0, 0.0)))

    return parts


def pose_template():
    joints = {}
    for p in build_parts():
        entry = {"rot_rad_mc": list(p["rest_rot_rad_mc"])}
        if p["name"] == "Chassis":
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


# Unfolded upright standing height: Chassis at y=-2.5 (12.5 MC units = 0.78 blocks higher!),
# BotLegUpper straight down (rot ~ -0.15) -> BotLegLower (+0.25) -> BotHandFoot flat on floor.
STALK_Y = -2.2


def awakened_upper_pose(arm_l=(-2.55, 0.15, -0.52), fore_l=(0.55, 0.0, 0.22), hand_l=(0.25, 0.0, 0.0),
                        arm_r=(-2.55, -0.15, 0.52), fore_r=(0.55, 0.0, -0.22), hand_r=(0.25, 0.0, 0.0)):
    return {
        "TopHatch": {"rot": (1.85, 0.0, 0.0)},
        "BottomHatch": {"rot": (-1.75, 0.0, 0.0)},
        "TopArmUpper_L": {"rot": arm_l},
        "TopArmFore_L": {"rot": fore_l},
        "TopHand_L": {"rot": hand_l},
        "TopArmUpper_R": {"rot": arm_r},
        "TopArmFore_R": {"rot": fore_r},
        "TopHand_R": {"rot": hand_r},
    }


def build_animations():
    # 1. dormant_hum (2.0s loop): still, flush on ground, tiny compressor hum vibration
    dormant_frames = []
    for i in range(9):
        t = i * (2.0 / 8.0)
        ph = (i / 8.0) * math.tau
        hum = math.sin(ph * 4.0) * 0.006
        dormant_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, 10.0 + abs(hum) * 2.0, 0.0), "rot": (hum * 0.5, 0.0, hum)},
        }))

    # 2. dispense_hand (1.8s one-shot): chute swings INWARD (+rx) so white severed skeletal hand emerges clearly!
    dispense_keys = [
        (0.00, 0.00, -1.45, 0.0, 0.0),
        (0.25, -1.15, -0.75, 0.15, 0.15),
        (0.55, -1.35, -0.04, 0.05, -0.15),
        (0.85, -1.35, 0.06, -0.05, 0.30),
        (1.15, -1.30, -0.04, 0.08, -0.10),
        (1.45, -0.95, -0.85, 0.15, 0.10),
        (1.80, 0.00, -1.45, 0.0, 0.0),
    ]
    dispense_frames = []
    for t, chute_rx, arm_rx, hand_rx, finger_rx in dispense_keys:
        dispense_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, 10.0, 0.0), "rot": (0.015 * chute_rx, 0.0, 0.0)},
            "ChuteFlap": {"rot": (-chute_rx, 0.0, 0.0)},
            "DispenserArm": {"rot": (arm_rx, 0.0, 0.0)},
            "DispenserHand": {"rot": (hand_rx, 0.0, 0.0)},
            "DispenserFingers": {"rot": (finger_rx, 0.0, 0.0)},
        }))

    # 3. whisper_shudder (2.2s loop): ominous cabinet tremor, rear hatch trembles slightly ajar, inner head chatters
    whisper_frames = []
    for i in range(9):
        t = i * (2.2 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        chatter = math.sin(ph * 5.0)
        whisper_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, 10.0, 0.0), "rot": (0.018 * s, 0.012 * chatter, 0.020 * math.cos(ph))},
            "RearHatch": {"rot": (0.0, 0.24 + 0.08 * s, 0.0)},
            "InnerHead": {"rot": (0.08 * chatter, 0.12 * s, 0.0)},
        }))

    # 4. awaken_unfold (1.2s one-shot): hatches slam open, skeletal legs hoist chassis up, weapon arms erupt!
    awaken_frames = [
        kf(0.00, {"Chassis": {"pos": (0.0, 10.0, 0.0), "rot": (0.0, 0.0, 0.0)}}),
        kf(0.25, {
            "Chassis": {"pos": (0.0, 8.8, 0.0), "rot": (-0.08, 0.0, 0.03)},
            "TopHatch": {"rot": (1.15, 0.0, 0.0)},
            "BottomHatch": {"rot": (-1.20, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (1.35, 0.0, -0.15)},
            "BotLegLower_L": {"rot": (-1.35, 0.0, 0.0)},
            "BotHandFoot_L": {"rot": (0.10, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (1.35, 0.0, 0.15)},
            "BotLegLower_R": {"rot": (-1.35, 0.0, 0.0)},
            "BotHandFoot_R": {"rot": (0.10, 0.0, 0.0)},
            "TopArmUpper_L": {"rot": (-0.85, 0.0, -0.35)},
            "TopArmFore_L": {"rot": (0.45, 0.0, 0.15)},
            "TopArmUpper_R": {"rot": (-0.85, 0.0, 0.35)},
            "TopArmFore_R": {"rot": (0.45, 0.0, -0.15)},
        }),
        kf(0.60, {
            "Chassis": {"pos": (0.0, 2.2, 0.0), "rot": (-0.12, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.28, 0.0, -0.10)},
            "BotLegLower_L": {"rot": (0.48, 0.0, 0.0)},
            "BotHandFoot_L": {"rot": (-0.18, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.28, 0.0, 0.10)},
            "BotLegLower_R": {"rot": (0.48, 0.0, 0.0)},
            "BotHandFoot_R": {"rot": (-0.18, 0.0, 0.0)},
            **awakened_upper_pose(
                arm_l=(-2.85, 0.25, -0.68), fore_l=(0.45, 0.0, 0.20),
                arm_r=(-2.85, -0.25, 0.68), fore_r=(0.45, 0.0, -0.20),
            ),
        }),
        kf(0.95, {
            "Chassis": {"pos": (0.0, STALK_Y, 0.0), "rot": (0.05, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.24, 0.0, -0.08)},
            "BotLegLower_L": {"rot": (0.36, 0.0, 0.0)},
            "BotHandFoot_L": {"rot": (-0.12, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.24, 0.0, 0.08)},
            "BotLegLower_R": {"rot": (0.36, 0.0, 0.0)},
            "BotHandFoot_R": {"rot": (-0.12, 0.0, 0.0)},
            **awakened_upper_pose(),
        }),
        kf(1.20, {
            "Chassis": {"pos": (0.0, STALK_Y, 0.0), "rot": (0.04, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.22, 0.0, -0.08)},
            "BotLegLower_L": {"rot": (0.32, 0.0, 0.0)},
            "BotHandFoot_L": {"rot": (-0.10, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.22, 0.0, 0.08)},
            "BotLegLower_R": {"rot": (0.32, 0.0, 0.0)},
            "BotHandFoot_R": {"rot": (-0.10, 0.0, 0.0)},
            **awakened_upper_pose(),
        }),
    ]

    # 5. chase_stride (0.9s loop): heavy hoisted spider-cabinet stalk on metallic skeletal legs
    chase_frames = []
    for i in range(9):
        t = i * (0.90 / 8.0)
        ph = (i / 8.0) * math.tau
        s = math.sin(ph)
        c = math.cos(ph)
        bob = abs(s) * 1.1
        chase_frames.append(kf(t, {
            "Chassis": {"pos": (0.0, STALK_Y - bob, 0.0), "rot": (0.06 + 0.04 * c, 0.12 * s, 0.09 * s)},
            "RearHatch": {"rot": (0.0, 0.35 + 0.15 * abs(s), 0.0)},
            "InnerHead": {"rot": (0.18 * math.sin(ph * 2.0), 0.20 * s, 0.0)},
            "BotLegUpper_L": {"rot": (-0.22 + 0.56 * s, 0.0, -0.08)},
            "BotLegLower_L": {"rot": (0.34 + max(0.0, -s) * 0.48, 0.0, 0.0)},
            "BotHandFoot_L": {"rot": (-0.12 - 0.25 * s, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.22 - 0.56 * s, 0.0, 0.08)},
            "BotLegLower_R": {"rot": (0.34 + max(0.0, s) * 0.48, 0.0, 0.0)},
            "BotHandFoot_R": {"rot": (-0.12 + 0.25 * s, 0.0, 0.0)},
            **awakened_upper_pose(
                arm_l=(-2.50 + 0.28 * s, 0.15, -0.52),
                fore_l=(0.60 + 0.22 * c, 0.0, 0.20),
                hand_l=(0.35 + 0.20 * s, 0.0, 0.0),
                arm_r=(-2.50 - 0.28 * s, -0.15, 0.52),
                fore_r=(0.60 - 0.22 * c, 0.0, -0.20),
                hand_r=(0.35 - 0.20 * s, 0.0, 0.0),
            ),
        }))

    # 6. arm_slash (0.75s one-shot): twin 54-inch skeletal weapon arms wind back and cleave downward/forward
    slash_frames = [
        kf(0.00, {
            "Chassis": {"pos": (0.0, STALK_Y, 0.0), "rot": (0.04, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.22, 0.0, -0.08)},
            "BotLegLower_L": {"rot": (0.32, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.22, 0.0, 0.08)},
            "BotLegLower_R": {"rot": (0.32, 0.0, 0.0)},
            **awakened_upper_pose(),
        }),
        kf(0.22, {
            "Chassis": {"pos": (0.0, STALK_Y - 1.0, 0.6), "rot": (-0.14, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.18, 0.0, -0.10)},
            "BotLegLower_L": {"rot": (0.30, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.18, 0.0, 0.10)},
            "BotLegLower_R": {"rot": (0.30, 0.0, 0.0)},
            **awakened_upper_pose(
                arm_l=(-3.05, 0.35, -0.78), fore_l=(0.25, 0.0, 0.20), hand_l=(-0.25, 0.0, 0.0),
                arm_r=(-3.05, -0.35, 0.78), fore_r=(0.25, 0.0, -0.20), hand_r=(-0.25, 0.0, 0.0),
            ),
        }),
        kf(0.42, {
            "Chassis": {"pos": (0.0, STALK_Y + 0.6, -1.2), "rot": (0.22, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.36, 0.0, -0.10)},
            "BotLegLower_L": {"rot": (0.48, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.36, 0.0, 0.10)},
            "BotLegLower_R": {"rot": (0.48, 0.0, 0.0)},
            **awakened_upper_pose(
                arm_l=(-1.35, -0.35, -0.18), fore_l=(0.22, 0.0, 0.05), hand_l=(0.55, 0.0, 0.0),
                arm_r=(-1.35, 0.35, 0.18), fore_r=(0.22, 0.0, -0.05), hand_r=(0.55, 0.0, 0.0),
            ),
        }),
        kf(0.75, {
            "Chassis": {"pos": (0.0, STALK_Y, 0.0), "rot": (0.04, 0.0, 0.0)},
            "BotLegUpper_L": {"rot": (-0.22, 0.0, -0.08)},
            "BotLegLower_L": {"rot": (0.32, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.22, 0.0, 0.08)},
            "BotLegLower_R": {"rot": (0.32, 0.0, 0.0)},
            **awakened_upper_pose(),
        }),
    ]

    # 7. electric_stun (0.8s loop): overloaded short-circuit convulsion, sags low, limbs spasm
    stun_frames = []
    for i in range(9):
        t = i * (0.80 / 8.0)
        ph = (i / 8.0) * math.tau
        jit = math.sin(ph * 3.0)
        jit2 = math.cos(ph * 4.0)
        stun_frames.append(kf(t, {
            "Chassis": {"pos": (0.35 * jit, 4.5 + 0.5 * abs(jit2), 0.0), "rot": (0.18 + 0.12 * jit, 0.08 * jit2, 0.14 * jit)},
            "BotLegUpper_L": {"rot": (-0.52 + 0.18 * jit, 0.0, -0.18)},
            "BotLegLower_L": {"rot": (0.95 - 0.15 * jit, 0.0, 0.0)},
            "BotHandFoot_L": {"rot": (-0.42, 0.0, 0.0)},
            "BotLegUpper_R": {"rot": (-0.52 - 0.18 * jit, 0.0, 0.18)},
            "BotLegLower_R": {"rot": (0.95 + 0.15 * jit, 0.0, 0.0)},
            "BotHandFoot_R": {"rot": (-0.42, 0.0, 0.0)},
            **awakened_upper_pose(
                arm_l=(-2.10 + 0.25 * jit2, 0.2, -0.65 - 0.18 * jit), fore_l=(0.95 + 0.25 * jit, 0.0, 0.2),
                arm_r=(-2.10 - 0.25 * jit2, -0.2, 0.65 + 0.18 * jit), fore_r=(0.95 - 0.25 * jit, 0.0, -0.2),
            ),
        }))

    return {
        "dormant_hum": {"loop": True, "keyframes": dormant_frames},
        "dispense_hand": {"loop": False, "keyframes": dispense_frames},
        "whisper_shudder": {"loop": True, "keyframes": whisper_frames},
        "awaken_unfold": {"loop": False, "keyframes": awaken_frames},
        "chase_stride": {"loop": True, "keyframes": chase_frames},
        "arm_slash": {"loop": False, "keyframes": slash_frames},
        "electric_stun": {"loop": True, "keyframes": stun_frames},
    }


def save_item_asset(name, pixels_fn):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    pixels_fn(img)
    tex_dir = ASSETS / "textures/item/monsters"
    tex_dir.mkdir(parents=True, exist_ok=True)
    img.save(tex_dir / f"{name}.png", optimize=True)

    m_path = ASSETS / f"models/item/monsters/{name}.json"
    m_path.parent.mkdir(parents=True, exist_ok=True)
    m_path.write_text(json.dumps({
        "parent": "minecraft:item/generated",
        "textures": {"layer0": f"noclip_backrooms:item/monsters/{name}"},
    }, indent=2) + "\n", encoding="utf8")

    i_path = ASSETS / f"items/{name}.json"
    i_path.parent.mkdir(parents=True, exist_ok=True)
    i_path.write_text(json.dumps({
        "model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/monsters/{name}"},
    }, indent=2) + "\n", encoding="utf8")


def paint_spawn_egg(img):
    rng = random.Random(3636)
    steel_dark = (26, 30, 38)
    steel_mid = (46, 52, 64)
    red_glow = (212, 34, 38)
    bone = (228, 220, 202)
    outline = (10, 12, 16)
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
            col = outline
        elif 5 <= y <= 8 and 5 <= x <= 10:
            col = red_glow if (y in (5, 7) or x in (6, 9)) else (102, 16, 20)
        elif y >= 11 and 6 <= x <= 9:
            col = bone if (x in (6, 8) or y == 12) else (16, 16, 20)
        else:
            col = steel_mid if (x + y + rng.randrange(2)) % 3 == 0 else steel_dark
        img.putpixel((x, y), col + (255,))


def paint_snack(img):
    # Candy-wrapped square-ish 4-inch organ meat snack bar
    d = ImageDraw.Draw(img)
    # Crimped foil wrapper ends
    d.polygon([(2, 6), (5, 5), (5, 10), (2, 9)], fill=(195, 198, 204, 255), outline=(42, 40, 44, 255))
    d.polygon([(13, 6), (10, 5), (10, 10), (13, 9)], fill=(195, 198, 204, 255), outline=(42, 40, 44, 255))
    # Torn crimson wrapper + exposed meat block
    d.rectangle([4, 4, 11, 11], fill=(154, 28, 32, 255), outline=(46, 12, 16, 255))
    d.rectangle([5, 5, 9, 9], fill=(122, 34, 30, 255))
    d.point((6, 6), fill=(214, 184, 168, 255))
    d.point((8, 8), fill=(182, 54, 48, 255))
    d.line([5, 10, 10, 10], fill=(224, 214, 196, 255))


def paint_drink(img):
    # Half-full clear glass bottle containing fizzy crimson human blood soda
    d = ImageDraw.Draw(img)
    # Bottle cap & neck
    d.rectangle([7, 2, 8, 2], fill=(168, 34, 38, 255))
    d.rectangle([6, 3, 9, 5], fill=(176, 206, 218, 255), outline=(48, 62, 70, 255))
    # Clear glass body
    d.rectangle([5, 6, 10, 13], fill=(172, 204, 216, 220), outline=(48, 62, 70, 255))
    # Blood-soda fill in lower half + fizzy foam dots
    d.rectangle([6, 9, 9, 12], fill=(162, 18, 26, 255))
    d.point((6, 9), fill=(224, 96, 102, 255))
    d.point((8, 8), fill=(238, 178, 182, 255))
    d.point((7, 11), fill=(212, 42, 48, 255))


def main():
    build_textures()
    spec = {
        "entity_id": "noclip_backrooms:cannibal_cuisine",
        "display_name_zh_tw": "人製品售貨機",
        "display_name_en_us": "Cannibal Cuisine",
        "texture_atlas": {
            "file": "cannibal_cuisine.png",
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

    save_item_asset("cannibal_cuisine_spawn_egg", paint_spawn_egg)
    save_item_asset("cannibal_cuisine_snack", paint_snack)
    save_item_asset("cannibal_cuisine_drink", paint_drink)

    parts = spec["parts"]
    cubes = sum(len(p["cubes"]) for p in parts)
    print(f"CannibalCuisine: {len(parts)} joints, {cubes} cubes, {len(spec['animations'])} animations -> {SPEC_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
