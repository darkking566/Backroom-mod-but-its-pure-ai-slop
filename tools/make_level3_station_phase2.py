"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 3 Phase 2 realistic logistics rooms (WORKSHOP, LOCKER_ROOM, BATTERY_ROOM + Room Signs).

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level3_station_phase2.py
"""

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.dont_write_bytecode = True
TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REALISTIC_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level3"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
TEXTURES = ASSETS / "textures/block/level3"
MODELS = ASSETS / "models/block/level3"
ITEM_MODELS = ASSETS / "models/item"
ITEMS_DEF = ASSETS / "items"
BLOCKSTATES = ASSETS / "blockstates"
LOOT = DATA / "loot_table/blocks"
NS = "noclip_backrooms:block/level3/"

# Reuse shared helpers from phase1 script
sys.path.insert(0, str(TOOLS))
import make_level3_station_phase1 as P1  # noqa: E402


def build_phase2_surfaces():
    sz = 128

    # 1. station_acid_tile: acid-resistant beige/olive ceramic grid tile with dark epoxy grout
    n1 = P1.fbm_noise(3201, sz)
    arr = np.zeros((sz, sz, 4), dtype=np.float32)
    h = n1 * 0.08
    ao = np.full((sz, sz), 255.0, dtype=np.float32)
    sm = np.full((sz, sz), 118.0, dtype=np.float32)

    rng = np.random.default_rng(3202)
    tone = rng.uniform(-6.0, 6.0, (4, 4))
    for y in range(sz):
        ty, py = divmod(y, 32)
        for x in range(sz):
            tx, px = divmod(x, 32)
            grout = px == 0 or py == 0 or px == 31 or py == 31
            if grout:
                c = np.array([56.0, 58.0, 52.0])
                h[y, x] -= 0.48
                ao[y, x] = 172.0
                sm[y, x] = 35.0
            else:
                t = tone[ty, tx]
                c = np.array([154.0 + t, 152.0 + t, 134.0 + t])
                if px in (1, 30) or py in (1, 30):
                    h[y, x] -= 0.10
                    ao[y, x] = 230.0
                sm[y, x] += n1[y, x] * 10.0
            arr[y, x, :3] = np.clip(c + n1[y, x] * 5.5, 0, 255)
            arr[y, x, 3] = 255.0

    P1.save_tex("station_acid_tile", Image.fromarray(arr.astype("uint8"), "RGBA"),
                P1.height_to_normal(h, 2.5, ao), P1.make_spec(sz, sm, metal=8, porosity=12))
    P1.write_json(MODELS / "station_acid_tile.json",
                  {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}station_acid_tile"}})
    P1.write_json(BLOCKSTATES / "station_acid_tile.json",
                  {"variants": {"": {"model": f"{NS}station_acid_tile"}}})
    P1.flat_item_and_loot("station_acid_tile")

    # 2. station_rubber_mat: dark dielectric rubber safety mat with diamond studs & yellow border stripe
    n2 = P1.fbm_noise(3203, sz)
    arr2 = np.zeros((sz, sz, 4), dtype=np.float32)
    h2 = n2 * 0.08
    ao2 = np.full((sz, sz), 255.0, dtype=np.float32)
    sm2 = np.full((sz, sz), 48.0, dtype=np.float32)

    for y in range(sz):
        for x in range(sz):
            edge = x < 8 or x >= sz - 8 or y < 8 or y >= sz - 8
            stud = ((x % 16) in (6, 7, 8, 9)) and ((y % 16) in (6, 7, 8, 9))
            if edge:
                c = np.array([186.0, 142.0, 32.0])
                sm2[y, x] = 64.0
            elif stud:
                c = np.array([58.0, 60.0, 64.0])
                h2[y, x] += 0.28
                sm2[y, x] = 74.0
            else:
                c = np.array([38.0, 40.0, 44.0])
            arr2[y, x, :3] = np.clip(c + n2[y, x] * 4.5, 0, 255)
            arr2[y, x, 3] = 255.0

    P1.save_tex("station_rubber_mat", Image.fromarray(arr2.astype("uint8"), "RGBA"),
                P1.height_to_normal(h2, 2.6, ao2), P1.make_spec(sz, sm2, metal=4, porosity=24))
    P1.write_json(MODELS / "station_rubber_mat.json",
                  {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}station_rubber_mat"}})
    P1.write_json(BLOCKSTATES / "station_rubber_mat.json",
                  {"variants": {"": {"model": f"{NS}station_rubber_mat"}}})
    P1.flat_item_and_loot("station_rubber_mat")


def build_workshop_props():
    sz = 64
    n = P1.fbm_noise(3210, sz)

    # Heavy steel frame + butcher-block oak benchtop
    steel = np.full((sz, sz, 4), [64, 82, 92, 255], dtype=np.float32) + (n * 6.0)[..., None]
    steel[..., 3] = 255.0
    P1.save_tex("station_workbench_steel", Image.fromarray(np.clip(steel, 0, 255).astype("uint8"), "RGBA"),
                P1.height_to_normal(n * 0.14, 1.8), P1.make_spec(sz, np.full((sz, sz), 118.0), metal=170, porosity=10))

    wood = np.full((sz, sz, 4), [142, 104, 68, 255], dtype=np.float32) + (n * 8.0)[..., None]
    wood[..., 3] = 255.0
    w_img = Image.fromarray(np.clip(wood, 0, 255).astype("uint8"), "RGBA")
    wd = ImageDraw.Draw(w_img)
    for y in range(0, 64, 8):
        wd.line([(0, y), (63, y)], fill=(108, 76, 48, 255), width=1)
    # Oil smudge + vise mark
    wd.ellipse([18, 20, 34, 34], fill=(82, 62, 46, 255))
    P1.save_tex("station_workbench_top", w_img, P1.height_to_normal(n * 0.15, 2.0),
                P1.make_spec(sz, np.full((sz, sz), 68.0), metal=8, porosity=38))

    wb_variants = {}
    for shape in ("single", "left", "mid", "right"):
        x0 = 1.0 if shape in ("single", "left") else 0.0
        x1 = 15.0 if shape in ("single", "right") else 16.0
        elems = [
            P1.make_box_element(x0, 12.5, 1.0, x1, 15.0, 14.0, "#top"),
            P1.make_box_element(x0, 3.0, 2.0, x1, 4.5, 13.0, "#steel"),
        ]
        if shape in ("single", "left"):
            elems.append(P1.make_box_element(x0, 0.0, 2.0, x0 + 2.0, 12.5, 4.0, "#steel"))
            elems.append(P1.make_box_element(x0, 0.0, 11.0, x0 + 2.0, 12.5, 13.0, "#steel"))
        if shape in ("single", "right"):
            elems.append(P1.make_box_element(x1 - 2.0, 0.0, 2.0, x1, 12.5, 4.0, "#steel"))
            elems.append(P1.make_box_element(x1 - 2.0, 0.0, 11.0, x1, 12.5, 13.0, "#steel"))
        if shape in ("mid", "right"):
            elems.append(P1.make_box_element(1.0, 8.5, 2.0, 14.0, 12.5, 13.0, "#steel"))
        mname = f"station_workbench_{shape}"
        P1.write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}station_workbench_top",
                "top": f"{NS}station_workbench_top",
                "steel": f"{NS}station_workbench_steel",
            },
            "elements": elems,
        })
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            wb_variants[f"facing={facing},shape={shape}"] = entry
    P1.write_json(BLOCKSTATES / "station_workbench.json", {"variants": wb_variants})
    P1.flat_item_and_loot("station_workbench", model_parent=f"{NS}station_workbench_single")

    # Pegboard wall with wrenches, pliers, screwdriver silhouettes
    peg = Image.new("RGBA", (sz, sz), (74, 78, 84, 255))
    pd = ImageDraw.Draw(peg)
    pd.rectangle([0, 0, 63, 2], fill=(96, 102, 108, 255))
    pd.rectangle([0, 61, 63, 63], fill=(54, 58, 62, 255))
    for gy in range(8, 58, 6):
        for gx in range(6, 60, 6):
            pd.point((gx, gy), fill=(32, 34, 36, 255))
    # Tools hanging on board
    pd.rectangle([10, 12, 14, 44], fill=(168, 174, 180, 255))
    pd.rectangle([8, 10, 16, 15], fill=(168, 174, 180, 255))
    pd.rectangle([22, 14, 25, 40], fill=(184, 52, 42, 255))
    pd.rectangle([22, 40, 25, 50], fill=(160, 166, 172, 255))
    pd.rectangle([34, 12, 38, 42], fill=(214, 162, 42, 255))
    pd.rectangle([46, 16, 54, 22], fill=(148, 154, 160, 255))
    pd.rectangle([48, 22, 52, 46], fill=(58, 118, 162, 255))
    peg = P1.blend_wear(peg, n, 4.5)
    P1.save_tex("station_pegboard_wall", peg, P1.height_to_normal(n * 0.14, 1.8),
                P1.make_spec(sz, np.full((sz, sz), 112.0), metal=165, porosity=12))
    P1.write_json(MODELS / "station_pegboard_wall.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_pegboard_wall",
            "peg": f"{NS}station_pegboard_wall",
            "frame": f"{NS}station_workbench_steel",
        },
        "elements": [P1.make_box_element(0.0, 1.0, 0.0, 16.0, 15.0, 2.0, "#frame", faces={"south": {"texture": "#peg"}})],
    })
    P1.write_json(BLOCKSTATES / "station_pegboard_wall.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_pegboard_wall")})
    P1.flat_item_and_loot("station_pegboard_wall")

    # Parts Rack (upper=false/true, style=0..2)
    rack_variants = {}
    for style in (0, 1, 2):
        bin_col = (44, 108, 158, 255) if style == 0 else (188, 118, 36, 255) if style == 1 else (72, 74, 76, 255)
        bins = Image.new("RGBA", (sz, sz), (46, 50, 54, 255))
        bd = ImageDraw.Draw(bins)
        for bx in (6, 24, 42):
            for by in (8, 36):
                if style == 2 and (bx + by) % 12 == 0:
                    continue
                bd.rectangle([bx, by, bx + 14, by + 20], fill=bin_col, outline=(28, 30, 32, 255))
                bd.rectangle([bx + 3, by + 4, bx + 11, by + 8], fill=(218, 222, 226, 255))
        bins = P1.blend_wear(bins, n, 4.5)
        tex_bin = f"station_parts_bins_s{style}"
        P1.save_tex(tex_bin, bins, P1.height_to_normal(n * 0.14, 1.8),
                    P1.make_spec(sz, np.full((sz, sz), 96.0), metal=80, porosity=15))

        for upper in ("false", "true"):
            mname = f"station_parts_rack_s{style}_{'upper' if upper == 'true' else 'lower'}"
            elems = [
                P1.make_box_element(1.0, 0.0, 1.0, 2.5, 16.0, 2.5, "#steel"),
                P1.make_box_element(13.5, 0.0, 1.0, 15.0, 16.0, 2.5, "#steel"),
                P1.make_box_element(1.0, 0.0, 12.5, 2.5, 16.0, 14.0, "#steel"),
                P1.make_box_element(13.5, 0.0, 12.5, 15.0, 16.0, 14.0, "#steel"),
                P1.make_box_element(1.0, 1.0, 1.0, 15.0, 2.2, 14.0, "#steel"),
                P1.make_box_element(1.0, 9.0, 1.0, 15.0, 10.2, 14.0, "#steel"),
                P1.make_box_element(2.5, 2.2, 2.0, 13.5, 8.5, 13.0, "#bin"),
                P1.make_box_element(2.5, 10.2, 2.0, 13.5, 15.5, 13.0, "#bin"),
            ]
            P1.write_json(MODELS / f"{mname}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}station_workbench_steel",
                    "steel": f"{NS}station_workbench_steel",
                    "bin": f"{NS}{tex_bin}",
                },
                "elements": elems,
            })
            for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                entry = {"model": f"{NS}{mname}"}
                if y_rot:
                    entry["y"] = y_rot
                rack_variants[f"facing={facing},style={style},upper={upper}"] = entry
    P1.write_json(BLOCKSTATES / "station_parts_rack.json", {"variants": rack_variants})
    P1.flat_item_and_loot("station_parts_rack", model_parent=f"{NS}station_parts_rack_s0_lower")

    # Cable spool (wooden flange + coiled dark copper-jacketed cable core)
    spool_wood = Image.new("RGBA", (sz, sz), (138, 100, 62, 255))
    swd = ImageDraw.Draw(spool_wood)
    swd.ellipse([4, 4, 59, 59], fill=(154, 114, 72, 255), outline=(92, 64, 38, 255), width=3)
    swd.ellipse([24, 24, 39, 39], fill=(56, 58, 62, 255))
    spool_wood = P1.blend_wear(spool_wood, n, 6.0)
    P1.save_tex("station_cable_spool_wood", spool_wood, P1.height_to_normal(n * 0.16, 2.0),
                P1.make_spec(sz, np.full((sz, sz), 52.0), metal=8, porosity=42))

    coil = Image.new("RGBA", (sz, sz), (34, 38, 42, 255))
    cd = ImageDraw.Draw(coil)
    for y in range(0, 64, 5):
        cd.line([(0, y), (63, y)], fill=(54, 62, 70, 255), width=2)
    P1.save_tex("station_cable_spool_wire", coil, P1.height_to_normal(n * 0.22, 2.4),
                P1.make_spec(sz, np.full((sz, sz), 92.0), metal=65, porosity=12))

    P1.write_json(MODELS / "station_cable_spool.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_cable_spool_wood",
            "wood": f"{NS}station_cable_spool_wood",
            "wire": f"{NS}station_cable_spool_wire",
        },
        "elements": [
            P1.make_box_element(2.0, 0.0, 2.0, 14.0, 2.2, 14.0, "#wood"),
            P1.make_box_element(3.5, 2.2, 3.5, 12.5, 13.0, 12.5, "#wire"),
            P1.make_box_element(2.0, 13.0, 2.0, 14.0, 15.2, 14.0, "#wood"),
        ],
    })
    P1.write_json(BLOCKSTATES / "station_cable_spool.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_cable_spool")})
    P1.flat_item_and_loot("station_cable_spool")


def build_locker_room_props():
    sz = 64
    n = P1.fbm_noise(3220, sz)

    # Steel locker body + vented louvered door
    body = np.full((sz, sz, 4), [78, 88, 96, 255], dtype=np.float32) + (n * 6.0)[..., None]
    body[..., 3] = 255.0
    P1.save_tex("station_locker_body", Image.fromarray(np.clip(body, 0, 255).astype("uint8"), "RGBA"),
                P1.height_to_normal(n * 0.14, 1.8), P1.make_spec(sz, np.full((sz, sz), 115.0), metal=170, porosity=10))

    door = Image.fromarray(np.clip(body, 0, 255).astype("uint8"), "RGBA")
    dd = ImageDraw.Draw(door)
    dd.rectangle([4, 4, 59, 59], outline=(52, 60, 68, 255), width=2)
    for vy in (10, 15, 20, 44, 49, 54):
        dd.rectangle([14, vy, 49, vy + 2], fill=(32, 36, 40, 255))
    dd.rectangle([50, 28, 54, 38], fill=(168, 174, 180, 255))
    P1.save_tex("station_locker_door", door, P1.height_to_normal(n * 0.14, 1.8),
                P1.make_spec(sz, np.full((sz, sz), 122.0), metal=175, porosity=10))

    locker_variants = {}
    for upper in ("false", "true"):
        for open_flag in ("false", "true"):
            mname = f"station_locker_{'upper' if upper == 'true' else 'lower'}_{'open' if open_flag == 'true' else 'closed'}"
            elems = [
                P1.make_box_element(1.0, 0.0, 0.0, 15.0, 16.0, 2.0, "#body"),
                P1.make_box_element(1.0, 0.0, 2.0, 2.5, 16.0, 12.0, "#body"),
                P1.make_box_element(13.5, 0.0, 2.0, 15.0, 16.0, 12.0, "#body"),
            ]
            if upper == "true":
                elems.append(P1.make_box_element(1.0, 14.5, 2.0, 15.0, 16.0, 12.5, "#body"))
            else:
                elems.append(P1.make_box_element(1.0, 0.0, 2.0, 15.0, 1.5, 12.5, "#body"))
                elems.append(P1.make_box_element(2.5, 1.5, 3.0, 13.5, 3.0, 11.5, "#body"))
            if open_flag == "false":
                elems.append(P1.make_box_element(1.5, 0.5, 11.5, 14.5, 15.5, 13.0, "#door"))
            else:
                # Door swung open on left hinge sticking toward +Z
                elems.append(P1.make_box_element(1.0, 0.5, 11.5, 2.5, 15.5, 16.0, "#door"))
            P1.write_json(MODELS / f"{mname}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}station_locker_door",
                    "body": f"{NS}station_locker_body",
                    "door": f"{NS}station_locker_door",
                },
                "elements": elems,
            })
            for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                entry = {"model": f"{NS}{mname}"}
                if y_rot:
                    entry["y"] = y_rot
                locker_variants[f"facing={facing},open={open_flag},upper={upper}"] = entry
    P1.write_json(BLOCKSTATES / "station_locker.json", {"variants": locker_variants})
    P1.flat_item_and_loot("station_locker", model_parent=f"{NS}station_locker_lower_closed")

    # Locker Bench
    bench_variants = {}
    for shape in ("single", "left", "mid", "right"):
        x0 = 1.0 if shape in ("single", "left") else 0.0
        x1 = 15.0 if shape in ("single", "right") else 16.0
        elems = [P1.make_box_element(x0, 6.0, 3.0, x1, 8.0, 13.0, "#wood")]
        if shape in ("single", "left"):
            elems.append(P1.make_box_element(x0 + 1.0, 0.0, 4.0, x0 + 3.0, 6.0, 12.0, "#steel"))
        if shape in ("single", "right"):
            elems.append(P1.make_box_element(x1 - 3.0, 0.0, 4.0, x1 - 1.0, 6.0, 12.0, "#steel"))
        if shape == "mid":
            elems.append(P1.make_box_element(6.0, 4.5, 5.0, 10.0, 6.0, 11.0, "#steel"))
        mname = f"station_locker_bench_{shape}"
        P1.write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}station_workbench_top",
                "wood": f"{NS}station_workbench_top",
                "steel": f"{NS}station_locker_body",
            },
            "elements": elems,
        })
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            bench_variants[f"facing={facing},shape={shape}"] = entry
    P1.write_json(BLOCKSTATES / "station_locker_bench.json", {"variants": bench_variants})
    P1.flat_item_and_loot("station_locker_bench", model_parent=f"{NS}station_locker_bench_single")

    # Hardhat Rack (yellow safety helmets on steel wall bar)
    hat = np.full((sz, sz, 4), [228, 178, 34, 255], dtype=np.float32) + (n * 5.0)[..., None]
    hat[..., 3] = 255.0
    P1.save_tex("station_hardhat_yellow", Image.fromarray(np.clip(hat, 0, 255).astype("uint8"), "RGBA"),
                P1.height_to_normal(n * 0.10, 1.5), P1.make_spec(sz, np.full((sz, sz), 156.0), metal=12, porosity=6))
    P1.write_json(MODELS / "station_hardhat_rack.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_hardhat_yellow",
            "hat": f"{NS}station_hardhat_yellow",
            "steel": f"{NS}station_locker_body",
        },
        "elements": [
            P1.make_box_element(1.0, 5.0, 0.0, 15.0, 8.0, 1.5, "#steel"),
            P1.make_box_element(2.0, 6.0, 1.5, 6.5, 11.0, 5.0, "#hat"),
            P1.make_box_element(9.5, 6.0, 1.5, 14.0, 11.0, 5.0, "#hat"),
        ],
    })
    P1.write_json(BLOCKSTATES / "station_hardhat_rack.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_hardhat_rack")})
    P1.flat_item_and_loot("station_hardhat_rack")

    # Utility Sink (stainless steel + running water variant)
    inox = np.full((sz, sz, 4), [168, 176, 182, 255], dtype=np.float32) + (n * 6.0)[..., None]
    inox[..., 3] = 255.0
    P1.save_tex("station_utility_sink_metal", Image.fromarray(np.clip(inox, 0, 255).astype("uint8"), "RGBA"),
                P1.height_to_normal(n * 0.12, 1.6), P1.make_spec(sz, np.full((sz, sz), 192.0), metal=225, porosity=4))
    water = Image.new("RGBA", (sz, sz), (74, 148, 178, 195))
    P1.save_tex("station_utility_sink_water", water, P1.height_to_normal(n * 0.16, 2.0),
                P1.make_spec(sz, np.full((sz, sz), 235.0), metal=8, porosity=0))

    for running, mname in (("false", "station_utility_sink_off"), ("true", "station_utility_sink_on")):
        elems = [
            P1.make_box_element(2.0, 0.0, 1.0, 3.5, 9.0, 2.5, "#inox"),
            P1.make_box_element(12.5, 0.0, 1.0, 14.0, 9.0, 2.5, "#inox"),
            P1.make_box_element(2.0, 0.0, 10.5, 3.5, 9.0, 12.0, "#inox"),
            P1.make_box_element(12.5, 0.0, 10.5, 14.0, 9.0, 12.0, "#inox"),
            P1.make_box_element(1.0, 9.0, 0.0, 15.0, 13.0, 13.0, "#inox"),
            P1.make_box_element(7.2, 13.0, 0.5, 8.8, 15.5, 4.5, "#inox"),
        ]
        if running == "true":
            elems.append(P1.make_box_element(7.5, 11.0, 3.5, 8.5, 14.5, 4.5, "#water"))
            elems.append(P1.make_box_element(2.0, 13.0, 2.0, 14.0, 13.2, 12.0, "#water"))
        P1.write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}station_utility_sink_metal",
                "inox": f"{NS}station_utility_sink_metal",
                "water": f"{NS}station_utility_sink_water",
            },
            "elements": elems,
        })
    sink_variants = {}
    for running, mname in (("false", "station_utility_sink_off"), ("true", "station_utility_sink_on")):
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            sink_variants[f"facing={facing},running={running}"] = entry
    P1.write_json(BLOCKSTATES / "station_utility_sink.json", {"variants": sink_variants})
    P1.flat_item_and_loot("station_utility_sink", model_parent=f"{NS}station_utility_sink_off")

    # Timeclock
    tc = Image.new("RGBA", (sz, sz), (96, 104, 108, 255))
    td = ImageDraw.Draw(tc)
    em_tc = np.zeros((sz, sz), dtype=np.float32)
    td.rectangle([6, 6, 57, 57], outline=(48, 54, 58, 255), width=3)
    td.ellipse([14, 10, 49, 45], fill=(232, 228, 214, 255), outline=(42, 44, 48, 255), width=2)
    td.line([(32, 28), (32, 15)], fill=(26, 28, 30, 255), width=2)
    td.line([(32, 28), (42, 32)], fill=(184, 38, 34, 255), width=2)
    td.rectangle([18, 49, 45, 54], fill=(28, 30, 32, 255))
    em_tc[14:41, 18:45] = 105
    P1.save_tex("station_timeclock", P1.blend_wear(tc, n, 4.0), P1.height_to_normal(n * 0.12, 1.6),
                P1.make_spec(sz, np.full((sz, sz), 145.0), metal=110, porosity=8, emissive=em_tc))
    P1.write_json(MODELS / "station_timeclock.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_timeclock",
            "body": f"{NS}station_locker_body",
            "front": f"{NS}station_timeclock",
        },
        "elements": [P1.make_box_element(4.0, 3.0, 0.0, 12.0, 13.0, 4.0, "#body", faces={"south": {"texture": "#front"}})],
    })
    P1.write_json(BLOCKSTATES / "station_timeclock.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_timeclock")})
    P1.flat_item_and_loot("station_timeclock")

    # Safety Board
    sb = Image.new("RGBA", (sz, sz), (218, 222, 224, 255))
    sbd = ImageDraw.Draw(sb)
    sbd.rectangle([0, 0, 63, 63], outline=(76, 82, 88, 255), width=3)
    sbd.rectangle([3, 3, 60, 16], fill=(38, 126, 74, 255))
    P1.draw_pixel_text(sbd, 8, 7, "SAFETY", (244, 246, 246, 255), scale=1)
    sbd.rectangle([8, 22, 55, 38], fill=(28, 32, 36, 255))
    P1.draw_pixel_text(sbd, 12, 26, "ERR-0", (236, 68, 52, 255), scale=2)
    sbd.rectangle([8, 44, 55, 56], fill=(214, 164, 34, 255))
    P1.save_tex("station_safety_board", P1.blend_wear(sb, n, 4.0), P1.height_to_normal(n * 0.10, 1.4),
                P1.make_spec(sz, np.full((sz, sz), 135.0), metal=25, porosity=12))
    P1.write_json(MODELS / "station_safety_board.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_safety_board",
            "frame": f"{NS}station_locker_body",
            "front": f"{NS}station_safety_board",
        },
        "elements": [P1.make_box_element(0.0, 1.0, 0.0, 16.0, 15.0, 2.0, "#frame", faces={"south": {"texture": "#front"}})],
    })
    P1.write_json(BLOCKSTATES / "station_safety_board.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_safety_board")})
    P1.flat_item_and_loot("station_safety_board")


def build_battery_room_props():
    sz = 64
    n = P1.fbm_noise(3230, sz)

    rack_variants = {}
    for style in (0, 1, 2):
        em = np.zeros((sz, sz), dtype=np.float32)
        cell = Image.new("RGBA", (sz, sz), (42, 46, 52, 255))
        cd = ImageDraw.Draw(cell)
        cd.rectangle([2, 4, 61, 59], fill=(32, 36, 40, 255), outline=(92, 98, 106, 255), width=2)
        for bx in (8, 26, 44):
            cd.rectangle([bx, 12, bx + 12, 52], fill=(54, 58, 64, 255), outline=(22, 24, 26, 255))
            if style == 0:
                cd.rectangle([bx + 4, 18, bx + 8, 22], fill=(64, 232, 126, 255))
                em[18:23, bx + 4:bx + 9] = 195
            elif style == 1:
                cd.rectangle([bx + 4, 18, bx + 8, 22], fill=(244, 134, 38, 255))
                em[18:23, bx + 4:bx + 9] = 225
        cell = P1.blend_wear(cell, n, 4.0)
        tex_cell = f"station_battery_cells_s{style}"
        P1.save_tex(tex_cell, cell, P1.height_to_normal(n * 0.14, 1.8),
                    P1.make_spec(sz, np.full((sz, sz), 118.0), metal=80, porosity=10, emissive=em))

        for upper in ("false", "true"):
            mname = f"station_battery_rack_s{style}_{'upper' if upper == 'true' else 'lower'}"
            elems = [
                P1.make_box_element(1.0, 0.0, 1.0, 2.5, 16.0, 2.5, "#steel"),
                P1.make_box_element(13.5, 0.0, 1.0, 15.0, 16.0, 2.5, "#steel"),
                P1.make_box_element(1.0, 0.0, 12.5, 2.5, 16.0, 14.0, "#steel"),
                P1.make_box_element(13.5, 0.0, 12.5, 15.0, 16.0, 14.0, "#steel"),
                P1.make_box_element(1.0, 1.0, 1.0, 15.0, 2.2, 14.0, "#steel"),
                P1.make_box_element(1.0, 9.0, 1.0, 15.0, 10.2, 14.0, "#steel"),
            ]
            if style != 2:
                elems.append(P1.make_box_element(2.5, 2.2, 2.0, 13.5, 8.8, 13.0, "#cell"))
                elems.append(P1.make_box_element(2.5, 10.2, 2.0, 13.5, 15.5, 13.0, "#cell"))
            P1.write_json(MODELS / f"{mname}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}station_workbench_steel",
                    "steel": f"{NS}station_workbench_steel",
                    "cell": f"{NS}{tex_cell}",
                },
                "elements": elems,
            })
            for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                entry = {"model": f"{NS}{mname}"}
                if y_rot:
                    entry["y"] = y_rot
                rack_variants[f"facing={facing},style={style},upper={upper}"] = entry
    P1.write_json(BLOCKSTATES / "station_battery_rack.json", {"variants": rack_variants})
    P1.flat_item_and_loot("station_battery_rack", model_parent=f"{NS}station_battery_rack_s0_lower")

    # DC Panel
    em_dc = np.zeros((sz, sz), dtype=np.float32)
    dc = Image.new("RGBA", (sz, sz), (62, 68, 74, 255))
    dcd = ImageDraw.Draw(dc)
    dcd.rectangle([2, 2, 61, 61], outline=(42, 46, 50, 255), width=3)
    dcd.rectangle([10, 10, 53, 28], fill=(22, 26, 28, 255), outline=(120, 126, 132, 255))
    P1.draw_pixel_text(dcd, 14, 15, "DC-48V", (86, 236, 142, 255), scale=1, emissive_arr=em_dc, emit_val=200)
    dcd.rectangle([14, 38, 26, 50], fill=(208, 54, 42, 255))
    dcd.rectangle([34, 38, 48, 50], fill=(42, 168, 86, 255))
    em_dc[38:51, 14:27] = 175
    em_dc[38:51, 34:49] = 175
    P1.save_tex("station_dc_panel", P1.blend_wear(dc, n, 4.5), P1.height_to_normal(n * 0.14, 1.8),
                P1.make_spec(sz, np.full((sz, sz), 124.0), metal=165, porosity=8, emissive=em_dc))
    P1.write_json(MODELS / "station_dc_panel.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_dc_panel",
            "body": f"{NS}station_workbench_steel",
            "front": f"{NS}station_dc_panel",
        },
        "elements": [P1.make_box_element(1.0, 1.0, 0.0, 15.0, 15.0, 4.0, "#body", faces={"south": {"texture": "#front"}})],
    })
    P1.write_json(BLOCKSTATES / "station_dc_panel.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_dc_panel")})
    P1.flat_item_and_loot("station_dc_panel")

    # Exhaust Fan
    fan = Image.new("RGBA", (sz, sz), (78, 84, 90, 255))
    fd = ImageDraw.Draw(fan)
    fd.rectangle([2, 2, 61, 61], outline=(48, 52, 56, 255), width=3)
    fd.ellipse([8, 8, 55, 55], fill=(24, 26, 28, 255), outline=(112, 118, 124, 255), width=2)
    fd.polygon([(32, 32), (24, 12), (40, 12)], fill=(96, 102, 108, 255))
    fd.polygon([(32, 32), (52, 24), (52, 40)], fill=(96, 102, 108, 255))
    fd.polygon([(32, 32), (24, 52), (40, 52)], fill=(96, 102, 108, 255))
    fd.polygon([(32, 32), (12, 24), (12, 40)], fill=(96, 102, 108, 255))
    fd.ellipse([26, 26, 37, 37], fill=(136, 142, 148, 255))
    P1.save_tex("station_exhaust_fan", P1.blend_wear(fan, n, 5.0), P1.height_to_normal(n * 0.16, 2.0),
                P1.make_spec(sz, np.full((sz, sz), 132.0), metal=185, porosity=10))
    P1.write_json(MODELS / "station_exhaust_fan.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_exhaust_fan",
            "body": f"{NS}station_workbench_steel",
            "front": f"{NS}station_exhaust_fan",
        },
        "elements": [P1.make_box_element(1.0, 1.0, 0.0, 15.0, 15.0, 3.0, "#body", faces={"south": {"texture": "#front"}})],
    })
    P1.write_json(BLOCKSTATES / "station_exhaust_fan.json",
                  {"variants": P1.facing_variants_south_base(f"{NS}station_exhaust_fan")})
    P1.flat_item_and_loot("station_exhaust_fan")


def expand_room_signs():
    sz = 64
    n = P1.fbm_noise(3240, sz)
    new_signs = [
        ("workshop", (164, 112, 44), "SHOP", "MAINT"),
        ("lockers", (58, 114, 142), "CREW", "LOCKERS"),
        ("battery", (184, 136, 32), "DC", "BATTERY"),
    ]
    for kind, accent, top_txt, bot_txt in new_signs:
        em = np.zeros((sz, sz), dtype=np.float32)
        img = Image.new("RGBA", (sz, sz), (28, 32, 36, 255))
        d = ImageDraw.Draw(img)
        d.rectangle([1, 12, 62, 51], fill=(32, 36, 40, 255), outline=(146, 152, 158, 255), width=2)
        d.rectangle([3, 14, 60, 24], fill=accent + (255,))
        P1.draw_pixel_text(d, 6, 17, top_txt, (242, 244, 246, 255), scale=1, emissive_arr=em, emit_val=155)
        P1.draw_pixel_text(d, 6, 30, bot_txt, (232, 236, 238, 255), scale=1, emissive_arr=em, emit_val=170)
        for rx in (5, 58):
            for ry in (15, 48):
                d.point((rx, ry), fill=(182, 188, 194, 255))
        img = P1.blend_wear(img, n, 3.5)
        tex_name = f"station_room_sign_{kind}"
        P1.save_tex(tex_name, img, P1.height_to_normal(n * 0.10, 1.5),
                    P1.make_spec(sz, np.full((sz, sz), 148.0), metal=125, porosity=6, emissive=em))

        mname = f"station_room_sign_{kind}"
        P1.write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}{tex_name}",
                "back": f"{NS}station_room_sign_back",
                "front": f"{NS}{tex_name}",
            },
            "elements": [
                P1.make_box_element(1.5, 5.0, 0.0, 14.5, 11.0, 1.0, "#back",
                                    faces={"south": {"texture": "#front", "uv": [0, 3, 16, 13]}}),
            ],
        })

    all_kinds = ("control", "hv", "pump", "gen", "boiler", "assembly", "workshop", "lockers", "battery")
    bs_variants = {}
    for kind in all_kinds:
        mname = f"station_room_sign_{kind}"
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            bs_variants[f"facing={facing},kind={kind}"] = entry
    P1.write_json(BLOCKSTATES / "station_room_sign.json", {"variants": bs_variants})


def main():
    build_phase2_surfaces()
    build_workshop_props()
    build_locker_room_props()
    build_battery_room_props()
    expand_room_signs()
    print("Generated Level 3 Phase 2 textures, labPBR maps, models, blockstates, items, and base loot tables.")


if __name__ == "__main__":
    main()
