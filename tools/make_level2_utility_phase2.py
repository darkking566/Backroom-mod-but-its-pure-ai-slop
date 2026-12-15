"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 2 Phase 2 realistic utility rooms (MAINTENANCE_SHOP, CREW_BOOTH, STEAM_MANIFOLD_ROOM + Room Signs).

NEVER runs or touches tools/make_level2.py (which would overwrite make_level2_polish.py rotations).

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level2_utility_phase2.py
"""

import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

sys.dont_write_bytecode = True
TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REALISTIC_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level2"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
TEXTURES = ASSETS / "textures/block/level2"
MODELS = ASSETS / "models/block/level2"
ITEM_MODELS = ASSETS / "models/item"
ITEMS_DEF = ASSETS / "items"
BLOCKSTATES = ASSETS / "blockstates"
LOOT = DATA / "loot_table/blocks"
NS = "noclip_backrooms:block/level2/"


def write_json(path: Path, obj: dict):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def fbm_noise(seed: int, size: int) -> np.ndarray:
    rng = np.random.default_rng(seed)
    fine = rng.normal(0.0, 1.0, (size, size)).astype(np.float32)
    mid_img = Image.fromarray(
        np.clip(rng.normal(0.5, 0.28, (max(4, size // 4), max(4, size // 4))) * 255, 0, 255).astype("uint8"), "L"
    )
    mid = np.asarray(mid_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(1.2)),
                     dtype=np.float32) / 127.5 - 1.0
    coarse_img = Image.fromarray(
        np.clip(rng.normal(0.5, 0.30, (max(2, size // 8), max(2, size // 8))) * 255, 0, 255).astype("uint8"), "L"
    )
    coarse = np.asarray(coarse_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(2.2)),
                        dtype=np.float32) / 127.5 - 1.0
    combined = fine * 0.28 + mid * 0.44 + coarse * 0.28
    peak = max(1e-4, float(np.max(np.abs(combined))))
    return combined / peak


def height_to_normal(height: np.ndarray, strength: float = 2.6, ao: np.ndarray | None = None) -> Image.Image:
    h = height.astype(np.float32)
    dx = np.roll(h, -1, axis=1) - np.roll(h, 1, axis=1)
    dy = np.roll(h, -1, axis=0) - np.roll(h, 1, axis=0)
    r = np.clip(np.rint(128.0 - dx * (strength * 28.0)), 0, 255)
    g = np.clip(np.rint(128.0 - dy * (strength * 28.0)), 0, 255)
    b = np.full_like(h, 255.0) if ao is None else np.clip(np.rint(ao), 130, 255)
    a = np.clip(np.rint(128.0 + h * 52.0), 20, 255)
    return Image.fromarray(np.stack([r, g, b, a], axis=-1).astype("uint8"), "RGBA")


def make_spec(
    size: int,
    smooth: np.ndarray | float,
    metal: np.ndarray | int = 12,
    porosity: np.ndarray | int = 18,
    emissive: np.ndarray | int = 0,
) -> Image.Image:
    arr = np.zeros((size, size, 4), dtype="uint8")
    arr[..., 0] = np.clip(np.rint(smooth), 0, 255)
    arr[..., 1] = np.clip(np.rint(metal), 0, 255)
    arr[..., 2] = np.clip(np.rint(porosity), 0, 255)
    if isinstance(emissive, np.ndarray):
        arr[..., 3] = np.where(emissive > 0, np.clip(emissive, 0, 254), 255)
    else:
        arr[..., 3] = 255 if emissive == 0 else np.clip(emissive, 0, 254)
    return Image.fromarray(arr, "RGBA")


def save_tex(name: str, rgba: Image.Image, n_img: Image.Image, s_img: Image.Image):
    for folder in (TEXTURES, REALISTIC_TEX):
        folder.mkdir(parents=True, exist_ok=True)
        rgba.save(folder / f"{name}.png", optimize=True)
        n_img.save(folder / f"{name}_n.png", optimize=True)
        s_img.save(folder / f"{name}_s.png", optimize=True)


def flat_item_and_loot(name: str, model_parent: str | None = None):
    parent = model_parent or f"{NS}{name}"
    write_json(ITEM_MODELS / f"{name}.json", {"parent": parent})
    write_json(ITEMS_DEF / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}})
    write_json(LOOT / f"{name}.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1.0,
            "conditions": [{"condition": "minecraft:survives_explosion"}],
            "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}]
        }]
    })


def facing_variants_north_base(model_for_north: str) -> dict:
    return {
        "facing=north": {"model": model_for_north},
        "facing=east": {"model": model_for_north, "y": 90},
        "facing=south": {"model": model_for_north, "y": 180},
        "facing=west": {"model": model_for_north, "y": 270},
    }


def make_box_element(fx, fy, fz, tx, ty, tz, tex_all: str, faces: dict | None = None) -> dict:
    assert 0.0 <= fx <= 16.0 and 0.0 <= fy <= 16.0 and 0.0 <= fz <= 16.0, f"OOB from: {(fx, fy, fz)}"
    assert 0.0 <= tx <= 16.0 and 0.0 <= ty <= 16.0 and 0.0 <= tz <= 16.0, f"OOB to: {(tx, ty, tz)}"
    assert fx < tx and fy < ty and fz < tz, f"Degenerate box: {(fx, fy, fz)} -> {(tx, ty, tz)}"
    default_faces = {d: {"texture": tex_all} for d in ("north", "south", "east", "west", "up", "down")}
    if faces:
        for k, v in faces.items():
            if v is None:
                default_faces.pop(k, None)
            else:
                default_faces[k] = v
    return {"from": [fx, fy, fz], "to": [tx, ty, tz], "faces": default_faces}


FONT_3X5 = {
    "A": ["010", "101", "111", "101", "101"],
    "B": ["110", "101", "110", "101", "110"],
    "C": ["011", "100", "100", "100", "011"],
    "D": ["110", "101", "101", "101", "110"],
    "E": ["111", "100", "110", "100", "111"],
    "F": ["111", "100", "110", "100", "100"],
    "G": ["011", "100", "101", "101", "011"],
    "H": ["101", "101", "111", "101", "101"],
    "I": ["111", "010", "010", "010", "111"],
    "K": ["101", "101", "110", "101", "101"],
    "L": ["100", "100", "100", "100", "111"],
    "M": ["101", "111", "111", "101", "101"],
    "N": ["101", "111", "111", "111", "101"],
    "O": ["010", "101", "101", "101", "010"],
    "P": ["110", "101", "110", "100", "100"],
    "R": ["110", "101", "110", "101", "101"],
    "S": ["011", "100", "010", "001", "110"],
    "T": ["111", "010", "010", "010", "010"],
    "U": ["101", "101", "101", "101", "010"],
    "V": ["101", "101", "101", "101", "010"],
    "W": ["101", "101", "111", "111", "101"],
    "0": ["111", "101", "101", "101", "111"],
    "1": ["010", "110", "010", "010", "111"],
    "2": ["110", "001", "010", "100", "111"],
    "3": ["110", "001", "110", "001", "110"],
    "4": ["101", "101", "111", "001", "001"],
    "-": ["000", "000", "111", "000", "000"],
    " ": ["000", "000", "000", "000", "000"],
}


def draw_pixel_text(draw: ImageDraw.ImageDraw, x0: int, y0: int, text: str, color, scale: int = 1,
                    emissive_arr: np.ndarray | None = None, emit_val: int = 0):
    cx = x0
    for ch in text:
        glyph = FONT_3X5.get(ch.upper(), FONT_3X5[" "])
        for ry, row in enumerate(glyph):
            for rx, bit in enumerate(row):
                if bit == "1":
                    px0, py0 = cx + rx * scale, y0 + ry * scale
                    px1, py1 = px0 + scale - 1, py0 + scale - 1
                    draw.rectangle([px0, py0, px1, py1], fill=color)
                    if emissive_arr is not None and emit_val > 0:
                        emissive_arr[max(0, py0):py1 + 1, max(0, px0):px1 + 1] = emit_val
        cx += 4 * scale


# ---------------------------------------------------------------------------
# 1. Extend utility_room_sign for Phase 2 (shop, crew, steam) + keep Phase 1
# ---------------------------------------------------------------------------
def build_phase2_room_signs():
    sz = 64
    phase2_specs = [
        ("shop", 0, "SHOP-01", (136, 98, 46), (236, 198, 108)),
        ("shop", 1, "SHOP-02", (148, 88, 42), (240, 178, 92)),
        ("shop", 2, "SHOP-03", (88, 72, 56), (192, 132, 86)),
        ("crew", 0, "CREW-01", (52, 106, 128), (132, 212, 224)),
        ("crew", 1, "CREW-02", (62, 114, 126), (222, 204, 126)),
        ("crew", 2, "CREW-03", (66, 76, 84), (168, 176, 184)),
        ("steam", 0, "STEAM-01", (164, 72, 42), (244, 168, 92)),
        ("steam", 1, "STEAM-02", (176, 62, 38), (245, 148, 78)),
        ("steam", 2, "STEAM-03", (102, 54, 44), (218, 92, 74)),
    ]

    for kind, code, label, band_col, led_col in phase2_specs:
        tex_name = f"utility_room_sign_{kind}_{code}"
        n_s = fbm_noise(2310 + code * 7 + len(kind), sz)
        img = Image.new("RGBA", (sz, sz), (40, 44, 48, 255))
        draw = ImageDraw.Draw(img)
        emit = np.zeros((sz, sz), dtype=np.float32)

        draw.rectangle([2, 14, 61, 49], fill=(56, 60, 66, 255), outline=(28, 30, 34, 255))
        draw.rectangle([4, 16, 59, 47], fill=(24, 28, 32, 255), outline=(88, 94, 100, 255))
        draw.rectangle([4, 16, 59, 21], fill=(*band_col, 255))
        for rx, ry in ((6, 18), (57, 18), (6, 45), (57, 45)):
            draw.point((rx, ry), fill=(150, 156, 162, 255))
        draw.rectangle([7, 29, 10, 34], fill=(*led_col, 255))
        emit[29:35, 7:11] = 175

        text_w = len(label) * 4 - 1
        tx = 14 + max(0, (44 - text_w) // 2)
        draw_pixel_text(draw, tx, 28, label, (*led_col, 255), scale=1, emissive_arr=emit, emit_val=145)

        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n_s[..., None] * 4.0, 0, 255)
        h = n_s * 0.08
        h[14:50, 2:62] += 0.16
        h[16:48, 4:60] -= 0.08
        smooth = np.full((sz, sz), 115.0, dtype=np.float32)
        metal = np.full((sz, sz), 165.0, dtype=np.float32)
        smooth[16:48, 4:60] = 152.0
        metal[16:48, 4:60] = 45.0
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(h, 2.0), make_spec(sz, smooth, metal=metal, porosity=8, emissive=emit))

        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}", "back": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(1.5, 5, 14.8, 14.5, 11.5, 16, "#back", faces={
                    "north": {"texture": "#front", "uv": [0, 3.5, 16, 12.5]},
                })
            ]
        })

    # Rewrite blockstates/utility_room_sign.json containing BOTH Phase 1 and Phase 2 kinds
    variants = {}
    for kind in ("pump", "valve", "wtp", "shop", "crew", "steam"):
        for code in range(3):
            model_name = f"utility_room_sign_{kind}_{code}"
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": f"{NS}{model_name}"}
                if rot:
                    entry["y"] = rot
                variants[f"code={code},facing={dir_name},kind={kind}"] = entry
    write_json(BLOCKSTATES / "utility_room_sign.json", {"variants": variants})


# ---------------------------------------------------------------------------
# 2. Maintenance Shop props (heavy_workbench, pegboard_tool_rack, parts_drawer_cabinet, gas_cylinder_rack)
# ---------------------------------------------------------------------------
def build_maintenance_props():
    sz = 64

    # 2a. Wood benchtop texture (shared by workbench, inspection desk, coffee table)
    n_wood = fbm_noise(2320, sz)
    arr_w = np.zeros((sz, sz, 4), dtype=np.float32)
    for y in range(sz):
        plank = (y // 16) % 4
        seam = (y % 16) == 0
        for x in range(sz):
            grain = math.sin(x * 0.14 + n_wood[y, x] * 3.0) * 6.0
            base = np.array([138.0, 102.0, 66.0]) - plank * np.array([5.0, 4.0, 3.0])
            if seam:
                base *= 0.62
            arr_w[y, x, :3] = np.clip(base + grain + n_wood[y, x] * 7.0, 0, 255)
            arr_w[y, x, 3] = 255.0
    h_w = n_wood * 0.08
    h_w[::16, :] -= 0.28
    save_tex("utility_wood_oak", Image.fromarray(arr_w.astype("uint8"), "RGBA"),
             height_to_normal(h_w, 2.0), make_spec(sz, 74.0, metal=0, porosity=26))

    # 2b. heavy_workbench (styles 0..2)
    wb_variants = {}
    for style in range(3):
        tex_name = f"heavy_workbench_s{style}"
        n = fbm_noise(2330 + style, sz)
        steel = (64, 72, 78) if style < 2 else (68, 58, 52)
        img = Image.new("RGBA", (sz, sz), (*steel, 255))
        draw = ImageDraw.Draw(img)
        # Under-bench drawers + shelf
        draw.rectangle([4, 8, 59, 28], fill=(82, 88, 92, 255), outline=(34, 38, 40, 255))
        draw.rectangle([24, 14, 39, 19], fill=(166, 170, 174, 255))
        draw.rectangle([4, 34, 59, 58], fill=(42, 46, 50, 255))
        if style == 1:
            # Sparks/weld scuff & oil rag accent
            draw.rectangle([8, 40, 24, 52], fill=(172, 62, 54, 255))
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 6.0, 0, 255)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.1, 2.1), make_spec(sz, 92.0, metal=155, porosity=12))

        elems = [
            # Steel legs
            make_box_element(1, 0, 2.5, 2.5, 11.5, 4, "#trim"),
            make_box_element(13.5, 0, 2.5, 15, 11.5, 4, "#trim"),
            make_box_element(1, 0, 14, 2.5, 11.5, 15.5, "#trim"),
            make_box_element(13.5, 0, 14, 15, 11.5, 15.5, "#trim"),
            # Lower storage shelf & apron drawers
            make_box_element(1.5, 2.5, 3, 14.5, 3.8, 15, "#trim"),
            make_box_element(1.5, 8.5, 3, 14.5, 11.5, 15, "#trim",
                             faces={"north": {"texture": "#front", "uv": [0, 2, 16, 8]}}),
            # Hardwood slab top
            make_box_element(0.5, 11.5, 2, 15.5, 13.5, 16, "#wood"),
            # Back tool rail riser
            make_box_element(0.5, 13.5, 14.5, 15.5, 15.2, 16, "#trim"),
            # Heavy iron bench vise on front-left corner
            make_box_element(1.5, 13.5, 2.5, 4.2, 15.5, 5.2, "#trim"),
            make_box_element(2.2, 13.8, 1.5, 3.5, 14.9, 2.5, "#front"),
        ]
        if style == 1:
            # Cut flange pipe & grinder body sitting on bench
            elems.append(make_box_element(7, 13.5, 5.5, 12.5, 15.2, 8.5, "#trim"))
            elems.append(make_box_element(5.5, 13.5, 9.5, 8.5, 15.0, 12.5, "#front"))
        elif style == 2:
            # Crooked rusted parts heap on top
            elems.append(make_box_element(6.5, 13.5, 6.5, 12, 14.8, 11, "#front"))

        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}utility_wood_oak", "wood": f"{NS}utility_wood_oak",
                         "front": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": elems
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_name}"}
            if rot:
                e["y"] = rot
            wb_variants[f"facing={dir_name},style={style}"] = e

    write_json(BLOCKSTATES / "heavy_workbench.json", {"variants": wb_variants})
    flat_item_and_loot("heavy_workbench", f"{NS}heavy_workbench_s0")

    # 2c. pegboard_tool_rack (styles 0..2)
    peg_variants = {}
    for style in range(3):
        tex_name = f"pegboard_tool_rack_s{style}"
        n = fbm_noise(2340 + style, sz)
        board_col = (146, 128, 96) if style < 2 else (106, 92, 72)
        img = Image.new("RGBA", (sz, sz), (*board_col, 255))
        draw = ImageDraw.Draw(img)
        draw.rectangle([2, 2, 61, 61], outline=(58, 62, 66, 255), width=2)
        # Pegboard holes
        for py in range(8, 58, 6):
            for px in range(8, 58, 6):
                draw.point((px, py), fill=(48, 44, 38, 255))
        # Hanging wrenches & screwdrivers
        if style < 2:
            for wx in (12, 20, 28):
                draw.rectangle([wx, 12, wx + 2, 42 - (wx % 7)], fill=(174, 178, 184, 255))
                draw.rectangle([wx - 1, 10, wx + 3, 14], fill=(154, 158, 164, 255))
            # Red-handled pliers & insulated screwdriver
            draw.rectangle([38, 14, 41, 30], fill=(196, 48, 42, 255))
            draw.rectangle([38, 30, 41, 48], fill=(176, 180, 184, 255))
            draw.rectangle([48, 12, 52, 24], fill=(224, 176, 48, 255))
            draw.rectangle([49, 24, 51, 46], fill=(176, 180, 184, 255))
        else:
            # Sparse broken hook & one bent wrench
            draw.rectangle([20, 16, 22, 38], fill=(122, 92, 72, 255))
            draw.line([40, 14, 45, 42], fill=(118, 86, 68, 255), width=2)
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 5.0, 0, 255)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.1, 2.0), make_spec(sz, 92.0, metal=85, porosity=16))
        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(0.5, 1, 14.5, 15.5, 15, 16, "#trim",
                                 faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
                make_box_element(1.5, 2, 13.8, 14.5, 3, 14.5, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_name}"}
            if rot:
                e["y"] = rot
            peg_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "pegboard_tool_rack.json", {"variants": peg_variants})
    flat_item_and_loot("pegboard_tool_rack", f"{NS}pegboard_tool_rack_s0")

    # 2d. parts_drawer_cabinet (styles 0..2)
    pd_variants = {}
    for style in range(3):
        tex_body = f"parts_drawer_body_s{style}"
        n = fbm_noise(2350 + style, sz)
        cab_col = (54, 78, 104) if style == 0 else ((62, 82, 74) if style == 1 else (74, 68, 62))
        arr_b = np.full((sz, sz, 4), (*cab_col, 255), dtype=np.float32)
        arr_b[..., :3] = np.clip(arr_b[..., :3] + n[..., None] * 5.5, 0, 255)
        save_tex(tex_body, Image.fromarray(arr_b.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.08, 2.0), make_spec(sz, 108.0, metal=155, porosity=12))

        tex_front = f"parts_drawer_cabinet_s{style}"
        img_f = Image.fromarray(arr_b.astype("uint8"), "RGBA")
        draw_f = ImageDraw.Draw(img_f)
        for row in range(4):
            y0 = 4 + row * 14
            draw_f.rectangle([4, y0, 59, y0 + 11], fill=(cab_col[0] + 12, cab_col[1] + 12, cab_col[2] + 12, 255),
                             outline=(30, 34, 38, 255))
            draw_f.rectangle([22, y0 + 4, 41, y0 + 7], fill=(184, 166, 118, 255))
            draw_f.rectangle([8, y0 + 3, 18, y0 + 8], fill=(224, 222, 212, 255))
        save_tex(tex_front, img_f, height_to_normal(n * 0.1, 2.2), make_spec(sz, 112.0, metal=150, porosity=12))

        elems = [
            make_box_element(1, 0, 3, 15, 15, 16, "#body",
                             faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
        ]
        if style == 1:
            elems.append(make_box_element(2, 7.5, 1.5, 14, 10.2, 3, "#trim"))
        elif style == 2:
            elems.append(make_box_element(2, 4.2, 1.2, 14, 6.8, 3, "#trim"))
            elems.append(make_box_element(2.5, 11, 1.8, 13.5, 13.5, 3, "#trim"))

        write_json(MODELS / f"{tex_front}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_front}", "body": f"{NS}{tex_body}", "front": f"{NS}{tex_front}",
                         "trim": f"{NS}utility_metal_trim"},
            "elements": elems
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_front}"}
            if rot:
                e["y"] = rot
            pd_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "parts_drawer_cabinet.json", {"variants": pd_variants})
    flat_item_and_loot("parts_drawer_cabinet", f"{NS}parts_drawer_cabinet_s0")

    # 2e. gas_cylinder_rack (styles 0..2)
    gas_variants = {}
    for style in range(3):
        tex_a = f"gas_cylinder_green_s{style}"
        tex_b = f"gas_cylinder_maroon_s{style}"
        for idx, (tname, col) in enumerate(((tex_a, (44, 108, 66) if style < 2 else (62, 88, 64)),
                                            (tex_b, (124, 48, 44) if style < 2 else (94, 58, 48)))):
            n = fbm_noise(2360 + style * 3 + idx, sz)
            img = Image.new("RGBA", (sz, sz), (*col, 255))
            draw = ImageDraw.Draw(img)
            draw.rectangle([0, 14, 63, 18], fill=(224, 224, 212, 255))
            draw.rectangle([0, 40, 63, 45], fill=(42, 46, 50, 255))
            arr = np.asarray(img, dtype=np.float32)
            arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 6.0, 0, 255)
            save_tex(tname, Image.fromarray(arr.astype("uint8"), "RGBA"),
                     height_to_normal(n * 0.1, 2.2), make_spec(sz, 138.0, metal=175, porosity=8))

        model_name = f"gas_cylinder_rack_s{style}"
        write_json(MODELS / f"{model_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_a}", "green": f"{NS}{tex_a}", "maroon": f"{NS}{tex_b}",
                         "trim": f"{NS}utility_metal_trim"},
            "elements": [
                # Rack base & back upright frame
                make_box_element(2, 0, 5, 14, 1.5, 14.5, "#trim"),
                make_box_element(2, 1.5, 13, 14, 13, 14.5, "#trim"),
                # Safety restraining bar across front
                make_box_element(2, 7.5, 4.5, 14, 8.5, 5.5, "#trim"),
                # Left green oxygen/nitrogen cylinder
                make_box_element(3.2, 1.5, 6, 7.2, 12.8, 10, "#green"),
                make_box_element(4.4, 12.8, 7.2, 6.0, 15.2, 8.8, "#trim"),
                # Right maroon acetylene cylinder
                make_box_element(8.8, 1.5, 6, 12.8, 12.2, 10, "#maroon"),
                make_box_element(10.0, 12.2, 7.2, 11.6, 14.6, 8.8, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{model_name}"}
            if rot:
                e["y"] = rot
            gas_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "gas_cylinder_rack.json", {"variants": gas_variants})
    flat_item_and_loot("gas_cylinder_rack", f"{NS}gas_cylinder_rack_s0")


# ---------------------------------------------------------------------------
# 3. Crew Booth props (crew_locker_lower/upper, punch_clock_wall, inspection_log_desk, crew_coffee_table)
# ---------------------------------------------------------------------------
def build_crew_booth_props():
    sz = 64

    # 3a. crew_locker_lower & crew_locker_upper (open=false/true x style=0..2)
    lower_variants = {}
    upper_variants = {}
    for style in range(3):
        n = fbm_noise(2370 + style, sz)
        body_col = (68, 86, 104) if style == 0 else ((76, 94, 106) if style == 1 else (72, 72, 68))
        arr_b = np.full((sz, sz, 4), (*body_col, 255), dtype=np.float32)
        if style == 2:
            rust = np.clip((n + 0.1) * 0.55, 0, 0.55)[..., None]
            arr_b[..., :3] = arr_b[..., :3] * (1.0 - rust) + np.array([106.0, 72.0, 54.0]) * rust
        arr_b[..., :3] = np.clip(arr_b[..., :3] + n[..., None] * 5.0, 0, 255)
        tex_body = f"crew_locker_body_s{style}"
        save_tex(tex_body, Image.fromarray(arr_b.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.08, 2.0), make_spec(sz, 118.0 if style < 2 else 74.0, metal=170, porosity=12))

        for is_upper in (False, True):
            half = "upper" if is_upper else "lower"
            tex_shut = f"crew_locker_{half}_shut_s{style}"
            img_d = Image.fromarray(arr_b.astype("uint8"), "RGBA")
            draw_d = ImageDraw.Draw(img_d)
            draw_d.rectangle([4, 2, 59, 61], outline=(34, 40, 48, 255), width=2)
            # Vent louvers (top of upper / bottom of lower)
            vy0 = 8 if is_upper else 40
            for vy in range(vy0, vy0 + 14, 4):
                draw_d.rectangle([14, vy, 49, vy + 1], fill=(24, 28, 32, 255))
            # Latch handle on right edge + small steel number plate on upper door
            draw_d.rectangle([50, 28 if is_upper else 12, 54, 42 if is_upper else 26], fill=(168, 174, 180, 255))
            if is_upper:
                draw_d.rectangle([24, 26, 39, 34], fill=(198, 202, 194, 255), outline=(42, 46, 50, 255))
                draw_pixel_text(draw_d, 27, 28, f"0{style + 1}", (36, 40, 44, 255), scale=1)
            save_tex(tex_shut, img_d, height_to_normal(n * 0.1, 2.2),
                     make_spec(sz, 122.0 if style < 2 else 78.0, metal=165, porosity=12))

            # Closed model: solid cabinet; door ONLY on north face
            shut_model = f"crew_locker_{half}_shut_s{style}"
            write_json(MODELS / f"{shut_model}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}{tex_body}", "body": f"{NS}{tex_body}",
                             "door": f"{NS}{tex_shut}", "trim": f"{NS}utility_metal_trim"},
                "elements": [
                    make_box_element(1, 0, 2, 15, 16, 16, "#body",
                                     faces={"north": {"texture": "#door", "uv": [0, 0, 16, 16]}}),
                ]
            })

            # Open model: recessed cabinet interior + swung-open door leaf within [0..16]
            open_model = f"crew_locker_{half}_open_s{style}"
            open_elems = [
                make_box_element(1, 0, 14, 15, 16, 16, "#body"),
                make_box_element(1, 0, 2, 2.2, 16, 14, "#body"),
                make_box_element(13.8, 0, 2, 15, 16, 14, "#body"),
                make_box_element(2.2, 0, 2, 13.8, 1.5, 14, "#body"),
                make_box_element(2.2, 14.5, 2, 13.8, 16, 14, "#body"),
                # Interior metal shelf
                make_box_element(2.2, 7.5, 3, 13.8, 8.5, 14, "#trim"),
                # Hinged door swung ajar on left edge
                make_box_element(0.6, 0.2, 0.2, 2.1, 15.8, 4.5, "#body",
                                 faces={"west": {"texture": "#door", "uv": [0, 0, 16, 16]},
                                        "east": {"texture": "#trim"}}),
            ]
            if is_upper and style < 2:
                # Folded blue work coat / hard hat silhouette on shelf
                open_elems.append(make_box_element(4, 8.5, 6, 11.5, 12.2, 12.5, "#trim"))
            write_json(MODELS / f"{open_model}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}{tex_body}", "body": f"{NS}{tex_body}",
                             "door": f"{NS}{tex_shut}", "trim": f"{NS}utility_metal_trim"},
                "elements": open_elems
            })

            target = upper_variants if is_upper else lower_variants
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                for is_open in (False, True):
                    m = open_model if is_open else shut_model
                    e = {"model": f"{NS}{m}"}
                    if rot:
                        e["y"] = rot
                    target[f"facing={dir_name},open={'true' if is_open else 'false'},style={style}"] = e

    write_json(BLOCKSTATES / "crew_locker_lower.json", {"variants": lower_variants})
    flat_item_and_loot("crew_locker_lower", f"{NS}crew_locker_lower_shut_s0")
    write_json(BLOCKSTATES / "crew_locker_upper.json", {"variants": upper_variants})
    flat_item_and_loot("crew_locker_upper", f"{NS}crew_locker_upper_shut_s0")

    # 3b. punch_clock_wall (styles 0..2)
    pc_variants = {}
    for style in range(3):
        tex_name = f"punch_clock_wall_s{style}"
        n = fbm_noise(2380 + style, sz)
        img = Image.new("RGBA", (sz, sz), (78, 84, 88, 255))
        draw = ImageDraw.Draw(img)
        emit = np.zeros((sz, sz), dtype=np.float32)
        draw.rectangle([4, 4, 59, 59], fill=(92, 98, 102, 255), outline=(42, 46, 50, 255), width=2)
        # Circular analog clock dial
        dial_bg = (224, 224, 206) if style < 2 else (44, 46, 48)
        draw.ellipse([14, 10, 49, 45], fill=(*dial_bg, 255), outline=(34, 38, 42, 255), width=2)
        if style < 2:
            draw.line([32, 28, 32, 16], fill=(32, 34, 38, 255), width=2)
            draw.line([32, 28, 42 if style == 0 else 22, 31], fill=(184, 44, 38, 255), width=2)
            yy, xx = np.ogrid[:sz, :sz]
            mask = ((xx - 31.5) ** 2 + (yy - 27.5) ** 2) <= (14.5 ** 2)
            emit[mask] = 55
        else:
            # Dark broken glass crack
            draw.line([18, 16, 42, 38], fill=(82, 86, 90, 255), width=1)
        # Bottom card slot
        draw.rectangle([18, 49, 45, 55], fill=(22, 24, 28, 255), outline=(146, 152, 158, 255))
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 4.5, 0, 255)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.08, 2.0), make_spec(sz, 132.0, metal=150, porosity=10, emissive=emit))

        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                # Clock casing (face ONLY on north)
                make_box_element(3.5, 3, 12.2, 12.5, 14, 16, "#trim",
                                 faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
                # Side card rack pocket
                make_box_element(12.5, 2, 13.5, 15, 10, 16, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_name}"}
            if rot:
                e["y"] = rot
            pc_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "punch_clock_wall.json", {"variants": pc_variants})
    flat_item_and_loot("punch_clock_wall", f"{NS}punch_clock_wall_s0")

    # Dedicated matte ruled logbook page texture (zero emission, off-white paper)
    n_p = fbm_noise(2388, sz)
    img_p = Image.new("RGBA", (sz, sz), (228, 222, 206, 255))
    draw_p = ImageDraw.Draw(img_p)
    draw_p.rectangle([2, 2, 61, 61], outline=(56, 48, 42, 255), width=2)
    draw_p.rectangle([30, 3, 33, 60], fill=(128, 118, 102, 255))
    for ly in range(10, 56, 6):
        draw_p.line([7, ly, 27, ly], fill=(138, 152, 168, 255), width=1)
        draw_p.line([36, ly, 56, ly], fill=(138, 152, 168, 255), width=1)
    draw_p.line([9, 16, 24, 16], fill=(42, 46, 52, 255), width=1)
    draw_p.line([38, 22, 52, 22], fill=(42, 46, 52, 255), width=1)
    arr_p = np.asarray(img_p, dtype=np.float32)
    arr_p[..., :3] = np.clip(arr_p[..., :3] + n_p[..., None] * 3.5, 0, 255)
    save_tex("utility_logbook_page", Image.fromarray(arr_p.astype("uint8"), "RGBA"),
             height_to_normal(n_p * 0.03, 1.5), make_spec(sz, 32.0, metal=0, porosity=30, emissive=0))

    # 3c. inspection_log_desk (styles 0..2)
    desk_variants = {}
    for style in range(3):
        tex_name = f"inspection_log_desk_s{style}"
        n = fbm_noise(2390 + style, sz)
        col = (74, 82, 86) if style < 2 else (68, 66, 60)
        img = Image.new("RGBA", (sz, sz), (*col, 255))
        draw = ImageDraw.Draw(img)
        draw.rectangle([6, 8, 57, 26], fill=(86, 94, 98, 255), outline=(36, 40, 44, 255))
        draw.rectangle([6, 32, 57, 56], fill=(80, 88, 92, 255), outline=(36, 40, 44, 255))
        draw.rectangle([24, 14, 39, 18], fill=(172, 176, 180, 255))
        draw.rectangle([24, 41, 39, 45], fill=(172, 176, 180, 255))
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 5.0, 0, 255)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.08, 2.0), make_spec(sz, 108.0, metal=155, porosity=12))

        elems = [
            make_box_element(1, 0, 3, 5.5, 10.5, 15.5, "#trim",
                             faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
            make_box_element(10.5, 0, 3, 15, 10.5, 15.5, "#trim",
                             faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
            make_box_element(0.5, 10.5, 2, 15.5, 12.2, 16, "#wood"),
            # Open logbook / paper binder on desktop
            make_box_element(3, 12.2, 4.5, 10.5, 13.0, 10.5, "#paper"),
        ]
        if style < 2:
            # Flashlight lying beside logbook
            elems.append(make_box_element(11.8, 12.2, 5.5, 14.2, 13.5, 11.5, "#trim"))

        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}",
                         "wood": f"{NS}utility_wood_oak", "paper": f"{NS}utility_logbook_page",
                         "trim": f"{NS}utility_metal_trim"},
            "elements": elems
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_name}"}
            if rot:
                e["y"] = rot
            desk_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "inspection_log_desk.json", {"variants": desk_variants})
    flat_item_and_loot("inspection_log_desk", f"{NS}inspection_log_desk_s0")

    # 3d. crew_coffee_table (styles 0..2)
    ct_variants = {}
    for style in range(3):
        model_name = f"crew_coffee_table_s{style}"
        elems = [
            make_box_element(2.5, 0, 2.5, 4, 8, 4, "#trim"),
            make_box_element(12, 0, 2.5, 13.5, 8, 4, "#trim"),
            make_box_element(2.5, 0, 12, 4, 8, 13.5, "#trim"),
            make_box_element(12, 0, 12, 13.5, 8, 13.5, "#trim"),
            make_box_element(2, 8, 2, 14, 9.4, 14, "#wood"),
            # Stainless thermos flask
            make_box_element(4, 9.4, 5, 6.8, 13.2, 7.8, "#trim"),
            # Enamel mug (tipped in style=2)
            make_box_element(9.2, 9.4, 6.5, 11.5, 11.2 if style < 2 else 10.6, 8.8 if style < 2 else 10.2, "#wood"),
        ]
        write_json(MODELS / f"{model_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}utility_wood_oak", "wood": f"{NS}utility_wood_oak",
                         "trim": f"{NS}utility_metal_trim"},
            "elements": elems
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{model_name}"}
            if rot:
                e["y"] = rot
            ct_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "crew_coffee_table.json", {"variants": ct_variants})
    flat_item_and_loot("crew_coffee_table", f"{NS}crew_coffee_table_s0")


# ---------------------------------------------------------------------------
# 4. Steam Manifold props (steam_header_tank, steam_trap_unit, condensate_tank, hot_surface_sign, insulated_pipe_elbow)
# ---------------------------------------------------------------------------
def build_steam_props():
    sz = 64

    # 4a. steam_header_tank (parts single/left/mid/right x styles 0..2)
    header_variants = {}
    for style in range(3):
        n = fbm_noise(2400 + style, sz)
        # Clean aluminum cladding body (ZERO dial, ZERO emission)
        tex_body = f"steam_header_body_s{style}"
        base_col = (164, 170, 174) if style < 2 else (132, 128, 122)
        arr = np.full((sz, sz, 4), (*base_col, 255), dtype=np.float32)
        # Vertical aluminum cladding seams & rivets
        for sx in (15, 31, 47):
            arr[:, sx:sx + 2, :3] *= 0.65
        if style == 2:
            peel = np.clip((n + 0.05) * 0.9, 0, 0.85)[..., None]
            arr[..., :3] = arr[..., :3] * (1.0 - peel) + np.array([102.0, 62.0, 44.0]) * peel
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 5.0, 0, 255)
        save_tex(tex_body, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.1, 2.2),
                 make_spec(sz, 162.0 if style < 2 else 88.0, metal=205 if style < 2 else 115, porosity=10))

        # Small front warning gauge texture (ONLY on protruding gauge north face)
        tex_front = f"steam_header_gauge_s{style}"
        img_g = Image.new("RGBA", (sz, sz), (46, 50, 54, 255))
        draw_g = ImageDraw.Draw(img_g)
        emit_g = np.zeros((sz, sz), dtype=np.float32)
        draw_g.rectangle([3, 3, 60, 60], fill=(56, 60, 64, 255), outline=(24, 28, 32, 255))
        draw_g.ellipse([8, 8, 55, 55], fill=(224, 222, 212, 255), outline=(34, 38, 42, 255), width=2)
        draw_g.line([32, 32, 46 if style < 2 else 50, 20], fill=(196, 44, 38, 255), width=3)
        if style == 2:
            draw_g.rectangle([26, 42, 37, 50], fill=(224, 64, 52, 255))
            emit_g[42:51, 26:38] = 85
        save_tex(tex_front, img_g, height_to_normal(n * 0.06, 1.8),
                 make_spec(sz, 155.0, metal=130, porosity=8, emissive=emit_g))

        for part in ("single", "left", "mid", "right"):
            model_name = f"steam_header_tank_{part}_s{style}"
            fx = 1.0 if part in ("single", "left") else 0.0
            tx = 15.0 if part in ("single", "right") else 16.0
            elems = [
                # Stepped horizontal cylinder body (pure #body)
                make_box_element(fx, 3.5, 3, tx, 13.5, 13, "#body"),
                make_box_element(fx, 2.5, 4.5, tx, 14.5, 11.5, "#body"),
                make_box_element(fx, 4.5, 2.2, tx, 12.5, 13.8, "#body"),
                # Saddle supports
                make_box_element(max(fx, 2), 0, 4, min(tx, 4.5), 3, 12, "#trim"),
                make_box_element(max(fx, 11.5), 0, 4, min(tx, 14), 3, 12, "#trim"),
            ]
            if part in ("left", "right", "single"):
                # Takeoff pipe stub connecting up to h=3 insulated elbow
                elems.append(make_box_element(6.5, 14.5, 6.5, 9.5, 16, 9.5, "#trim"))
            if part in ("mid", "single"):
                # Small front thermometer/pressure dial ONLY on north face
                elems.append(make_box_element(6.2, 5.5, 1.4, 9.8, 9.1, 2.2, "#trim",
                                              faces={"north": {"texture": "#gauge", "uv": [0, 0, 16, 16]}}))
            write_json(MODELS / f"{model_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}{tex_body}", "body": f"{NS}{tex_body}",
                             "gauge": f"{NS}{tex_front}", "trim": f"{NS}utility_metal_trim"},
                "elements": elems
            })
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                e = {"model": f"{NS}{model_name}"}
                if rot:
                    e["y"] = rot
                header_variants[f"facing={dir_name},part={part},style={style}"] = e

    write_json(BLOCKSTATES / "steam_header_tank.json", {"variants": header_variants})
    flat_item_and_loot("steam_header_tank", f"{NS}steam_header_tank_single_s0")

    # 4b. steam_trap_unit (styles 0..2)
    trap_variants = {}
    for style in range(3):
        tex_name = f"steam_trap_unit_s{style}"
        n = fbm_noise(2410 + style, sz)
        col = (66, 74, 78) if style < 2 else (86, 62, 52)
        arr = np.full((sz, sz, 4), (*col, 255), dtype=np.float32)
        arr[::16, :, :3] *= 0.72
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 6.0, 0, 255)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.12, 2.2), make_spec(sz, 112.0, metal=175, porosity=12))
        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "body": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(6, 0, 6.5, 10, 16, 10.5, "#trim"),
                make_box_element(4, 4.5, 4.5, 12, 11.5, 12.5, "#body"),
                make_box_element(3.5, 10.5, 4, 12.5, 12, 13, "#trim"),
                make_box_element(3.5, 4, 4, 12.5, 5.5, 13, "#trim"),
                make_box_element(3, 6.5, 3, 6, 8.5, 5, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_name}"}
            if rot:
                e["y"] = rot
            trap_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "steam_trap_unit.json", {"variants": trap_variants})
    flat_item_and_loot("steam_trap_unit", f"{NS}steam_trap_unit_s0")

    # 4c. condensate_tank (styles 0..2): clean steel body + front-only sight glass
    cond_variants = {}
    for style in range(3):
        n = fbm_noise(2420 + style, sz)
        col = (146, 154, 158) if style < 2 else (112, 104, 94)
        tex_body = f"condensate_tank_body_s{style}"
        arr_b = np.full((sz, sz, 4), (*col, 255), dtype=np.float32)
        arr_b[10:14, :, :3] *= 0.72
        arr_b[50:54, :, :3] *= 0.72
        arr_b[..., :3] = np.clip(arr_b[..., :3] + n[..., None] * 5.0, 0, 255)
        spec_c = make_spec(sz, 162.0 if style < 2 else 88.0, metal=205 if style < 2 else 120, porosity=8)
        save_tex(tex_body, Image.fromarray(arr_b.astype("uint8"), "RGBA"), height_to_normal(n * 0.1, 2.2), spec_c)

        tex_front = f"condensate_tank_s{style}"
        img_f = Image.fromarray(arr_b.astype("uint8"), "RGBA")
        draw_f = ImageDraw.Draw(img_f)
        draw_f.rectangle([26, 16, 37, 46], fill=(24, 30, 34, 255), outline=(66, 72, 76, 255))
        draw_f.rectangle([28, 22 if style < 2 else 36, 35, 44], fill=(168, 206, 218, 255) if style < 2 else (138, 118, 86, 255))
        save_tex(tex_front, img_f, height_to_normal(n * 0.1, 2.2), spec_c)

        write_json(MODELS / f"{tex_front}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_front}", "body": f"{NS}{tex_body}",
                         "front": f"{NS}{tex_front}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(2.5, 0, 2.5, 4.5, 2, 4.5, "#trim"),
                make_box_element(11.5, 0, 2.5, 13.5, 2, 4.5, "#trim"),
                make_box_element(2.5, 0, 11.5, 4.5, 2, 13.5, "#trim"),
                make_box_element(11.5, 0, 11.5, 13.5, 2, 13.5, "#trim"),
                make_box_element(2, 2, 2, 14, 14.5, 14, "#body",
                                 faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
                make_box_element(6.5, 14.5, 6.5, 9.5, 16, 9.5, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_front}"}
            if rot:
                e["y"] = rot
            cond_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "condensate_tank.json", {"variants": cond_variants})
    flat_item_and_loot("condensate_tank", f"{NS}condensate_tank_s0")

    # 4d. hot_surface_sign
    n_h = fbm_noise(2430, sz)
    img_h = Image.new("RGBA", (sz, sz), (218, 174, 34, 255))
    draw_h = ImageDraw.Draw(img_h)
    draw_h.rectangle([2, 2, 61, 61], outline=(24, 24, 24, 255), width=3)
    draw_h.polygon([(32, 9), (55, 51), (9, 51)], fill=(232, 186, 42, 255), outline=(22, 22, 22, 255))
    # Stylized rising steam waves inside triangle
    for wx in (24, 32, 40):
        draw_h.line([wx, 44, wx + 2, 34, wx - 2, 26], fill=(22, 22, 22, 255), width=2)
    draw_pixel_text(draw_h, 24, 53, "HOT", (22, 22, 22, 255), scale=1)
    arr_h = np.asarray(img_h, dtype=np.float32)
    arr_h[..., :3] = np.clip(arr_h[..., :3] + n_h[..., None] * 5.0, 0, 255)
    # Neutral flat normal (128, 128, 255, 255) so Complementary POM never splits pixels on thin plaque
    flat_h = np.full((sz, sz), 2.5, dtype=np.float32)
    save_tex("hot_surface_sign", Image.fromarray(arr_h.astype("uint8"), "RGBA"),
             height_to_normal(flat_h, 1.8), make_spec(sz, 78.0, metal=24, porosity=12, emissive=0))
    write_json(MODELS / "hot_surface_sign.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}hot_surface_sign", "front": f"{NS}hot_surface_sign", "trim": f"{NS}utility_metal_trim"},
        "elements": [
            make_box_element(2, 2, 14.9, 14, 14, 16, "#trim",
                             faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
        ]
    })
    write_json(BLOCKSTATES / "hot_surface_sign.json", {"variants": facing_variants_north_base(f"{NS}hot_surface_sign")})
    flat_item_and_loot("hot_surface_sign")

    # 4e. insulated_pipe_elbow (styles 0..2)
    elb_variants = {}
    for style in range(3):
        model_name = f"insulated_pipe_elbow_s{style}"
        body_tex = f"{NS}steam_header_body_s{style}"
        write_json(MODELS / f"{model_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": body_tex, "body": body_tex, "trim": f"{NS}utility_metal_trim"},
            "elements": [
                # Lower vertical rise up from h=2 steam header takeoff
                make_box_element(4.5, 0, 4.5, 11.5, 12, 11.5, "#body"),
                make_box_element(4, 0, 4, 12, 1.8, 12, "#trim"),
                # Top vertical stub up to h=4 overhead pipe
                make_box_element(4.8, 12, 4.8, 11.2, 16, 11.2, "#body"),
                # Side branch extending toward back wall z=16
                make_box_element(4.8, 5, 11.5, 11.2, 11.2, 16, "#body"),
                make_box_element(4.2, 4.4, 14.2, 11.8, 11.8, 16, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{model_name}"}
            if rot:
                e["y"] = rot
            elb_variants[f"facing={dir_name},style={style}"] = e
    write_json(BLOCKSTATES / "insulated_pipe_elbow.json", {"variants": elb_variants})
    flat_item_and_loot("insulated_pipe_elbow", f"{NS}insulated_pipe_elbow_s0")


def main():
    build_phase2_room_signs()
    build_maintenance_props()
    build_crew_booth_props()
    build_steam_props()
    print("Generated Level 2 Phase 2 textures (base + realistic labPBR), models, blockstates, items, and loot tables.")


if __name__ == "__main__":
    main()
