"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 3 Phase 3 corridor wall-mounted industrial props.

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level3_station_phase3.py
"""

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
MODELS = ASSETS / "models/block/level3"
ITEM_MODELS = ASSETS / "models/item"
ITEMS_DEF = ASSETS / "items"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
BLOCKSTATES = ASSETS / "blockstates"
NS = "noclip_backrooms:block/level3/"

sys.path.insert(0, str(TOOLS))
import make_level3_station_phase1 as P1  # noqa: E402


def build_estop_button():
    sz = 64
    n = P1.fbm_noise(3301, sz)
    em = np.zeros((sz, sz), dtype=np.float32)

    # Yellow-black hazard plate housing
    plate = Image.new("RGBA", (sz, sz), (212, 166, 36, 255))
    pd = ImageDraw.Draw(plate)
    pd.rectangle([0, 0, 63, 63], outline=(38, 40, 42, 255), width=3)
    for k in range(-64, 128, 12):
        pd.polygon([(k, 63), (k + 6, 63), (k + 18, 51), (k + 12, 51)], fill=(26, 28, 30, 255))
    P1.draw_pixel_text(pd, 16, 10, "STOP", (24, 24, 24, 255), scale=1)
    # Emissive red ring
    pd.ellipse([18, 22, 45, 49], fill=(120, 22, 22, 255), outline=(232, 54, 42, 255), width=2)
    em[22:50, 18:46] = np.where(np.array(plate)[22:50, 18:46, 0] > 180, 175.0, 0.0)
    P1.save_tex("station_estop_plate", P1.blend_wear(plate, n, 4.0),
                P1.height_to_normal(n * 0.14, 1.8),
                P1.make_spec(sz, np.full((sz, sz), 145.0), metal=120, porosity=8, emissive=em))

    # Red mushroom head
    btn = Image.new("RGBA", (sz, sz), (192, 32, 32, 255))
    bd = ImageDraw.Draw(btn)
    bd.ellipse([4, 4, 59, 59], fill=(214, 42, 38, 255), outline=(128, 18, 18, 255), width=3)
    bd.ellipse([14, 14, 34, 30], fill=(238, 108, 98, 255))
    btn_em = np.full((sz, sz), 135.0, dtype=np.float32)
    P1.save_tex("station_estop_cap", P1.blend_wear(btn, n, 3.0),
                P1.height_to_normal(n * 0.10, 1.4),
                P1.make_spec(sz, np.full((sz, sz), 210.0), metal=25, porosity=4, emissive=btn_em))

    P1.write_json(MODELS / "station_estop_button.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_estop_plate",
            "plate": f"{NS}station_estop_plate",
            "cap": f"{NS}station_estop_cap",
        },
        "elements": [
            P1.make_box_element(5.0, 5.0, 0.0, 11.0, 11.0, 2.0, "#plate"),
            P1.make_box_element(6.5, 6.5, 2.0, 9.5, 9.5, 3.2, "#cap"),
        ],
    })
    P1.write_json(BLOCKSTATES / "station_estop_button.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_estop_button")})
    P1.flat_item_and_loot("station_estop_button")


def build_extinguisher():
    sz = 64
    n = P1.fbm_noise(3302, sz)

    tank = Image.new("RGBA", (sz, sz), (178, 30, 28, 255))
    td = ImageDraw.Draw(tank)
    td.rectangle([0, 0, 63, 63], fill=(176, 28, 26, 255))
    # White instruction label in middle
    td.rectangle([12, 18, 51, 46], fill=(232, 230, 224, 255), outline=(42, 42, 44, 255), width=2)
    P1.draw_pixel_text(td, 16, 22, "CO2", (180, 28, 24, 255), scale=1)
    td.rectangle([16, 33, 47, 36], fill=(40, 44, 48, 255))
    td.rectangle([16, 39, 43, 42], fill=(64, 68, 72, 255))
    # Subtle cylinder vertical shading
    arr = np.array(P1.blend_wear(tank, n, 3.5), dtype=np.float32)
    xs = np.linspace(-1.0, 1.0, sz)[None, :]
    shade = 0.84 + 0.22 * np.cos(xs * math.pi * 0.5)
    arr[:, :, :3] = np.clip(arr[:, :, :3] * shade[:, :, None], 0, 255)
    P1.save_tex("station_extinguisher_tank", Image.fromarray(arr.astype(np.uint8), "RGBA"),
                P1.height_to_normal(n * 0.08, 1.2),
                P1.make_spec(sz, np.full((sz, sz), 192.0), metal=165, porosity=6))

    hose = Image.new("RGBA", (sz, sz), (28, 30, 32, 255))
    P1.save_tex("station_rubber_hose", P1.blend_wear(hose, n, 3.0),
                P1.height_to_normal(n * 0.12, 1.4),
                P1.make_spec(sz, np.full((sz, sz), 68.0), metal=0, porosity=12))

    P1.write_json(MODELS / "station_extinguisher.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_extinguisher_tank",
            "tank": f"{NS}station_extinguisher_tank",
            "steel": f"{NS}station_workbench_steel",
            "pipe": f"{NS}station_rubber_hose",
        },
        "elements": [
            # Wall mounting bracket
            P1.make_box_element(6.5, 2.0, 0.0, 9.5, 13.0, 1.3, "#steel"),
            # Cylinder body
            P1.make_box_element(5.2, 1.2, 1.3, 10.8, 11.4, 4.9, "#tank"),
            # Tapered neck & brass valve top
            P1.make_box_element(6.6, 11.4, 2.0, 9.4, 13.2, 4.2, "#steel"),
            # Handle trigger + side CO2 horn
            P1.make_box_element(6.0, 13.2, 2.2, 10.2, 14.1, 3.9, "#pipe"),
            P1.make_box_element(10.8, 4.5, 2.3, 12.2, 12.0, 3.7, "#pipe"),
        ],
    })
    P1.write_json(BLOCKSTATES / "station_extinguisher.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_extinguisher")})
    P1.flat_item_and_loot("station_extinguisher")


def build_convex_mirror():
    sz = 64
    n = P1.fbm_noise(3303, sz)

    # High-reflectivity silvered convex dish with subtle overhead lamp reflection
    ys, xs = np.mgrid[0:sz, 0:sz].astype(np.float32)
    nx = (xs - (sz - 1) * 0.5) / (sz * 0.5)
    ny = (ys - (sz - 1) * 0.5) / (sz * 0.5)
    r2 = np.clip(nx * nx + ny * ny, 0.0, 1.0)
    nz = np.sqrt(np.maximum(0.05, 1.0 - 0.55 * r2))

    dome_h = np.sqrt(np.maximum(0.0, 1.0 - r2 * 0.85)) * 1.4
    img = np.zeros((sz, sz, 4), dtype=np.float32)
    # Soft studio/corridor gradient reflection on convex dome
    refl = 188.0 + 36.0 * (1.0 - r2) - 24.0 * ny
    # Slight glint near upper left representing overhead tube reflection
    glint = np.exp(-((nx + 0.25) ** 2 / 0.08 + (ny + 0.35) ** 2 / 0.03)) * 52.0
    val = np.clip(refl + glint + (n - 0.5) * 4.0, 110, 250)
    img[:, :, 0] = val * 0.96
    img[:, :, 1] = val * 0.99
    img[:, :, 2] = np.clip(val * 1.02, 0, 255)
    img[:, :, 3] = 255.0

    # Spherical normal map + extreme smoothness/metalness for shader mirrors
    norm = np.zeros((sz, sz, 4), dtype=np.uint8)
    norm[:, :, 0] = np.clip((nx * 0.45 * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    norm[:, :, 1] = np.clip((ny * 0.45 * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    norm[:, :, 2] = np.clip(nz * 255.0, 128, 255).astype(np.uint8)
    norm[:, :, 3] = 255
    P1.save_tex("station_convex_mirror_glass", Image.fromarray(img.astype(np.uint8), "RGBA"),
                Image.fromarray(norm, "RGBA"),
                P1.make_spec(sz, np.full((sz, sz), 246.0), metal=250, porosity=0))

    # Yellow-black safety bezel rim
    rim = Image.new("RGBA", (sz, sz), (218, 168, 32, 255))
    rd = ImageDraw.Draw(rim)
    for k in range(-64, 128, 16):
        rd.polygon([(k, 0), (k + 8, 0), (k - 16, 63), (k - 24, 63)], fill=(28, 30, 32, 255))
    rd.rectangle([2, 2, 61, 61], outline=(40, 44, 48, 255), width=2)
    P1.save_tex("station_convex_mirror_rim", P1.blend_wear(rim, n, 4.0),
                P1.height_to_normal(dome_h * 0.04 + n * 0.10, 1.5),
                P1.make_spec(sz, np.full((sz, sz), 140.0), metal=120, porosity=8))

    P1.write_json(MODELS / "station_convex_mirror.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_convex_mirror_glass",
            "rim": f"{NS}station_convex_mirror_rim",
            "glass": f"{NS}station_convex_mirror_glass",
            "steel": f"{NS}station_workbench_steel",
        },
        "elements": [
            P1.make_box_element(6.0, 6.0, 0.0, 10.0, 10.0, 1.4, "#steel"),
            P1.make_box_element(2.0, 2.0, 1.2, 14.0, 14.0, 2.3, "#rim"),
            P1.make_box_element(3.0, 3.0, 2.1, 13.0, 13.0, 3.2, "#glass"),
        ],
    })
    P1.write_json(BLOCKSTATES / "station_convex_mirror.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_convex_mirror")})
    P1.flat_item_and_loot("station_convex_mirror")


def build_breaker_cabinet():
    sz = 64
    n = P1.fbm_noise(3304, sz)

    # Closed panel door
    closed = Image.new("RGBA", (sz, sz), (108, 114, 120, 255))
    cd = ImageDraw.Draw(closed)
    cd.rectangle([2, 2, 61, 61], fill=(116, 122, 128, 255), outline=(58, 62, 68, 255), width=3)
    # Recessed hinge & silver cam handle
    cd.rectangle([6, 6, 10, 57], fill=(82, 86, 92, 255))
    cd.rectangle([48, 26, 54, 40], fill=(182, 186, 192, 255), outline=(44, 48, 52, 255), width=1)
    # HV warning diamond & pilot LEDs
    cd.polygon([(32, 14), (21, 30), (43, 30)], fill=(224, 178, 34, 255), outline=(32, 32, 32, 255))
    cd.rectangle([22, 42, 26, 46], fill=(56, 224, 96, 255))
    cd.rectangle([30, 42, 34, 46], fill=(228, 68, 48, 255))
    em_c = np.zeros((sz, sz), dtype=np.float32)
    em_c[42:47, 22:27] = 175.0
    em_c[42:47, 30:35] = 165.0
    P1.save_tex("station_breaker_closed", P1.blend_wear(closed, n, 4.5),
                P1.height_to_normal(n * 0.14, 1.8),
                P1.make_spec(sz, np.full((sz, sz), 152.0), metal=185, porosity=8, emissive=em_c))

    # Open cabinet interior: 2 columns of MCB toggles on DIN rails + amber live bus indicator
    opened = Image.new("RGBA", (sz, sz), (42, 46, 52, 255))
    od = ImageDraw.Draw(opened)
    od.rectangle([0, 0, 63, 63], outline=(104, 110, 116, 255), width=4)
    for ry in (14, 28, 42):
        od.rectangle([8, ry, 55, ry + 10], fill=(28, 30, 34, 255))
        for bx in range(10, 52, 7):
            on = (bx + ry) % 3 != 0
            od.rectangle([bx, ry + 1, bx + 5, ry + 9], fill=(74, 78, 84, 255))
            od.rectangle([bx + 1, ry + (2 if on else 6), bx + 4, ry + (4 if on else 8)],
                         fill=(218, 64, 46, 255) if not on else (68, 210, 112, 255))
    od.rectangle([24, 6, 40, 10], fill=(242, 168, 42, 255))
    em_o = np.zeros((sz, sz), dtype=np.float32)
    em_o[6:11, 24:41] = 190.0
    P1.save_tex("station_breaker_open", P1.blend_wear(opened, n, 4.0),
                P1.height_to_normal(n * 0.16, 2.0),
                P1.make_spec(sz, np.full((sz, sz), 140.0), metal=170, porosity=10, emissive=em_o))

    P1.write_json(MODELS / "station_breaker_cabinet_closed.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_breaker_closed",
            "body": f"{NS}station_workbench_steel",
            "front": f"{NS}station_breaker_closed",
        },
        "elements": [
            P1.make_box_element(2.0, 1.0, 0.0, 14.0, 15.0, 3.6, "#body",
                                faces={"south": {"texture": "#front"}}),
        ],
    })
    P1.write_json(MODELS / "station_breaker_cabinet_open.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_breaker_open",
            "body": f"{NS}station_workbench_steel",
            "inside": f"{NS}station_breaker_open",
            "door": f"{NS}station_breaker_closed",
        },
        "elements": [
            P1.make_box_element(2.0, 1.0, 0.0, 14.0, 15.0, 2.8, "#body",
                                faces={"south": {"texture": "#inside"}}),
            # Hinged open door swung outward at west edge
            P1.make_box_element(2.0, 1.0, 2.8, 3.2, 15.0, 11.5, "#door"),
        ],
    })

    bs_variants = {}
    for open_flag, mname in (("false", "station_breaker_cabinet_closed"), ("true", "station_breaker_cabinet_open")):
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            bs_variants[f"facing={facing},open={open_flag}"] = entry
    P1.write_json(BLOCKSTATES / "station_breaker_cabinet.json", {"variants": bs_variants})
    P1.flat_item_and_loot("station_breaker_cabinet", model_parent=f"{NS}station_breaker_cabinet_closed")


def build_warning_beacon():
    sz = 64
    n = P1.fbm_noise(3305, sz)

    lens = Image.new("RGBA", (sz, sz), (242, 108, 22, 255))
    ld = ImageDraw.Draw(lens)
    for y in range(6, 58, 8):
        ld.line([(4, y), (59, y)], fill=(255, 178, 72, 255), width=2)
    ld.ellipse([18, 18, 45, 45], fill=(255, 224, 132, 255))
    em = np.full((sz, sz), 232.0, dtype=np.float32)
    P1.save_tex("station_warning_beacon_lens", P1.blend_wear(lens, n, 2.5),
                P1.height_to_normal(n * 0.12, 1.6),
                P1.make_spec(sz, np.full((sz, sz), 220.0), metal=20, porosity=2, emissive=em))

    P1.write_json(MODELS / "station_warning_beacon.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_warning_beacon_lens",
            "steel": f"{NS}station_workbench_steel",
            "lens": f"{NS}station_warning_beacon_lens",
        },
        "elements": [
            # Wall cast-iron L-bracket
            P1.make_box_element(6.0, 5.0, 0.0, 10.0, 9.0, 1.2, "#steel"),
            P1.make_box_element(6.5, 6.0, 1.2, 9.5, 7.6, 4.6, "#steel"),
            # Beacon collar + glowing amber dome
            P1.make_box_element(5.8, 7.6, 2.0, 10.2, 8.8, 5.2, "#steel"),
            P1.make_box_element(6.2, 8.8, 2.2, 9.8, 12.6, 5.0, "#lens"),
        ],
    })
    P1.write_json(BLOCKSTATES / "station_warning_beacon.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_warning_beacon")})
    P1.flat_item_and_loot("station_warning_beacon")


def main():
    build_estop_button()
    build_extinguisher()
    build_convex_mirror()
    build_breaker_cabinet()
    build_warning_beacon()
    print("Generated Level 3 Phase 3 corridor wall-prop textures, labPBR maps, models, blockstates, items, and base loot tables.")


if __name__ == "__main__":
    main()
