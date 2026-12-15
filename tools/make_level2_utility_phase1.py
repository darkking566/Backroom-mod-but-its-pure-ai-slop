"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 2 Phase 1 realistic utility rooms (BOOSTER_PUMP_ROOM, VALVE_CONTROL_ROOM, WATER_TREATMENT_ROOM + Room Signs).

NEVER runs or touches tools/make_level2.py (which would overwrite make_level2_polish.py rotations).

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level2_utility_phase1.py

Follows docs/6-畫面規範/風格規範.md:
- 128x128 for full-block architectural surfaces (concrete_plinth, floor_drain_grate)
- 64x64 for all equipment, props, consoles, tanks, drums, valves, and utility room signs
- Uses Level 2 north-base facing convention (facing=north -> y=0, east -> y=90, south -> y=180, west -> y=270)
- Outputs identical base & realistic labPBR textures so both vanilla and shaders render crisply.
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
    """Level 2 convention: base model faces NORTH (-Z), mounted toward z=16."""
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
# 1. Architectural 128x128 surfaces (concrete_plinth, floor_drain_grate)
# ---------------------------------------------------------------------------
def build_surfaces():
    sz = 128

    # 1a. concrete_plinth_top + concrete_plinth_side: chamfered machinery plinth with hazard curb
    n_top = fbm_noise(2101, sz)
    arr_t = np.zeros((sz, sz, 4), dtype=np.float32)
    h_t = n_top * 0.10
    ao_t = np.full((sz, sz), 255.0, dtype=np.float32)
    smooth_t = np.full((sz, sz), 48.0, dtype=np.float32)
    metal_t = np.full((sz, sz), 10.0, dtype=np.float32)

    for y in range(sz):
        for x in range(sz):
            edge = min(x, y, sz - 1 - x, sz - 1 - y)
            stripe = 3 <= edge < 11
            seam = edge in (0, 1, 11)
            anchor = (x in (20, 107) and y in (20, 107)) or (abs(x - 20) <= 2 and abs(y - 20) <= 2) or (
                abs(x - 107) <= 2 and abs(y - 20) <= 2) or (abs(x - 20) <= 2 and abs(y - 107) <= 2) or (
                abs(x - 107) <= 2 and abs(y - 107) <= 2)
            if seam:
                c = np.array([48.0, 50.0, 52.0])
                h_t[y, x] -= 0.42
                ao_t[y, x] = 178.0
                smooth_t[y, x] = 26.0
            elif stripe:
                band = ((x + y) // 10) % 2 == 0
                c = np.array([188.0, 146.0, 32.0]) if band else np.array([34.0, 35.0, 38.0])
                h_t[y, x] -= 0.08
                smooth_t[y, x] = 74.0
            elif anchor:
                c = np.array([112.0, 116.0, 120.0])
                h_t[y, x] += 0.25
                metal_t[y, x] = 195.0
                smooth_t[y, x] = 138.0
            else:
                c = np.array([94.0, 96.0, 94.0])
                if edge < 18:
                    ao_t[y, x] = 225.0
            arr_t[y, x, :3] = np.clip(c + n_top[y, x] * 7.0, 0, 255)
            arr_t[y, x, 3] = 255.0

    save_tex("concrete_plinth_top", Image.fromarray(arr_t.astype("uint8"), "RGBA"),
             height_to_normal(h_t, 2.5, ao_t), make_spec(sz, smooth_t, metal=metal_t, porosity=38))

    n_side = fbm_noise(2102, sz)
    arr_s = np.zeros((sz, sz, 4), dtype=np.float32)
    h_s = n_side * 0.10
    ao_s = np.full((sz, sz), 255.0, dtype=np.float32)
    smooth_s = np.full((sz, sz), 44.0, dtype=np.float32)
    for y in range(sz):
        for x in range(sz):
            if 4 <= y < 14:
                band = ((x + y) // 12) % 2 == 0
                c = np.array([186.0, 144.0, 32.0]) if band else np.array([34.0, 35.0, 38.0])
                smooth_s[y, x] = 70.0
            elif y in (3, 14, 126, 127):
                c = np.array([50.0, 52.0, 54.0])
                h_s[y, x] -= 0.35
                ao_s[y, x] = 175.0
            else:
                c = np.array([88.0, 90.0, 88.0])
            arr_s[y, x, :3] = np.clip(c + n_side[y, x] * 7.5, 0, 255)
            arr_s[y, x, 3] = 255.0

    save_tex("concrete_plinth_side", Image.fromarray(arr_s.astype("uint8"), "RGBA"),
             height_to_normal(h_s, 2.5, ao_s), make_spec(sz, smooth_s, metal=10, porosity=40))

    write_json(MODELS / "concrete_plinth.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {
            "top": f"{NS}concrete_plinth_top",
            "bottom": f"{NS}concrete_plinth_side",
            "side": f"{NS}concrete_plinth_side",
        }
    })
    write_json(BLOCKSTATES / "concrete_plinth.json", {"variants": {"": {"model": f"{NS}concrete_plinth"}}})
    flat_item_and_loot("concrete_plinth")

    # 1b. floor_drain_grate: 128x128 heavy cast-iron slotted grate over dark wet sump channel
    n_grate = fbm_noise(2103, sz)
    arr_g = np.zeros((sz, sz, 4), dtype=np.float32)
    h_g = n_grate * 0.06
    ao_g = np.full((sz, sz), 255.0, dtype=np.float32)
    smooth_g = np.full((sz, sz), 118.0, dtype=np.float32)
    metal_g = np.full((sz, sz), 185.0, dtype=np.float32)

    for y in range(sz):
        for x in range(sz):
            frame = x < 8 or x >= sz - 8 or y < 8 or y >= sz - 8
            cross_rib = (60 <= y <= 67) or (60 <= x <= 67)
            slot_x = 12 <= x < sz - 12 and (x % 12 in (3, 4, 5, 6, 7))
            slot_y = (12 <= y < 56) or (72 <= y < sz - 12)
            pit = slot_x and slot_y and not cross_rib and not frame
            bolt = (x in (4, sz - 5) and y in (4, sz - 5))
            if pit:
                c = np.array([15.0, 21.0, 24.0])
                h_g[y, x] = -0.88
                ao_g[y, x] = 135.0
                smooth_g[y, x] = 200.0
                metal_g[y, x] = 15.0
            elif bolt:
                c = np.array([118.0, 122.0, 126.0])
                h_g[y, x] += 0.30
                smooth_g[y, x] = 150.0
            elif frame or cross_rib:
                c = np.array([70.0, 74.0, 78.0])
                h_g[y, x] += 0.14
            else:
                c = np.array([56.0, 60.0, 64.0])
                h_g[y, x] += 0.08
            rust = max(0.0, n_grate[y, x] - 0.35) * 32.0
            arr_g[y, x, :3] = np.clip(c + n_grate[y, x] * 6.0 + np.array([rust * 0.9, rust * 0.4, 0.0]), 0, 255)
            arr_g[y, x, 3] = 255.0

    save_tex("floor_drain_grate", Image.fromarray(arr_g.astype("uint8"), "RGBA"),
             height_to_normal(h_g, 3.0, ao_g), make_spec(sz, smooth_g, metal=metal_g, porosity=12))
    write_json(MODELS / "floor_drain_grate.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}floor_drain_grate"}})
    write_json(BLOCKSTATES / "floor_drain_grate.json", {"variants": {"": {"model": f"{NS}floor_drain_grate"}}})
    flat_item_and_loot("floor_drain_grate")


# ---------------------------------------------------------------------------
# 2. Utility Room Sign (utility_room_sign): 9 crisp industrial enamel plates
# ---------------------------------------------------------------------------
def build_room_signs():
    sz = 64
    specs = [
        ("pump", 0, "PUMP-01", (46, 128, 78), (118, 224, 148)),
        ("pump", 1, "PUMP-02", (54, 122, 82), (226, 186, 86)),
        ("pump", 2, "PUMP-03", (92, 82, 66), (218, 126, 78)),
        ("valve", 0, "VALVE-A", (176, 124, 34), (242, 206, 98)),
        ("valve", 1, "VALVE-B", (184, 112, 34), (245, 182, 84)),
        ("valve", 2, "VALVE-C", (102, 74, 52), (215, 116, 68)),
        ("wtp", 0, "WTP-01", (42, 118, 156), (112, 212, 240)),
        ("wtp", 1, "WTP-02", (46, 128, 148), (128, 224, 232)),
        ("wtp", 2, "WTP-03", (68, 86, 96), (156, 188, 198)),
    ]

    variants = {}
    for kind, code, label, band_col, led_col in specs:
        tex_name = f"utility_room_sign_{kind}_{code}"
        n_s = fbm_noise(2110 + code * 7 + len(kind), sz)
        img = Image.new("RGBA", (sz, sz), (40, 44, 48, 255))
        draw = ImageDraw.Draw(img)
        emit = np.zeros((sz, sz), dtype=np.float32)

        # Brushed steel housing border + recessed plate + color stripe
        draw.rectangle([2, 14, 61, 49], fill=(56, 60, 66, 255), outline=(28, 30, 34, 255))
        draw.rectangle([4, 16, 59, 47], fill=(24, 28, 32, 255), outline=(88, 94, 100, 255))
        draw.rectangle([4, 16, 59, 21], fill=(*band_col, 255))
        # Rivets in four corners
        for rx, ry in ((6, 18), (57, 18), (6, 45), (57, 45)):
            draw.point((rx, ry), fill=(150, 156, 162, 255))
        # Status beacon dot on left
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

        model_name = tex_name
        write_json(MODELS / f"{model_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}", "back": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(1.5, 5, 14.8, 14.5, 11.5, 16, "#back", faces={
                    "north": {"texture": "#front", "uv": [0, 3.5, 16, 12.5]},
                })
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"{NS}{model_name}"}
            if rot:
                entry["y"] = rot
            variants[f"facing={dir_name},kind={kind},code={code}"] = entry

    write_json(BLOCKSTATES / "utility_room_sign.json", {"variants": variants})
    flat_item_and_loot("utility_room_sign", f"{NS}utility_room_sign_pump_0")


# ---------------------------------------------------------------------------
# 3. Shared metallic/pipe trim & Booster Pump Room props (64x64)
# ---------------------------------------------------------------------------
def build_trim_and_pump_props():
    sz = 64

    # 3a. utility_metal_trim (shared backing steel texture for props)
    n0 = fbm_noise(2120, sz)
    arr0 = np.zeros((sz, sz, 4), dtype=np.float32)
    h0 = n0 * 0.12
    for y in range(sz):
        for x in range(sz):
            seam = x in (0, 63) or y in (0, 63)
            c = np.array([52.0, 56.0, 60.0]) if seam else np.array([76.0, 80.0, 84.0])
            if seam:
                h0[y, x] -= 0.32
            arr0[y, x, :3] = np.clip(c + n0[y, x] * 6.0, 0, 255)
            arr0[y, x, 3] = 255.0
    save_tex("utility_metal_trim", Image.fromarray(arr0.astype("uint8"), "RGBA"),
             height_to_normal(h0, 2.2), make_spec(sz, 108.0, metal=185, porosity=10))

    # 3b. booster_pump_body (styles 0, 1, 2)
    pump_variants = {}
    pump_palettes = [
        (0, (48, 96, 68), (220, 178, 52), False),
        (1, (54, 92, 72), (225, 172, 42), False),
        (2, (74, 72, 64), (138, 78, 48), True),
    ]
    for style, body_col, band_col, rusty in pump_palettes:
        tex_name = f"booster_pump_body_s{style}"
        n = fbm_noise(2130 + style, sz)
        img = Image.new("RGBA", (sz, sz), (*body_col, 255))
        draw = ImageDraw.Draw(img)
        # Ribbed volute flange bands & inspection plate
        draw.rectangle([0, 0, 63, 7], fill=(64, 68, 72, 255))
        draw.rectangle([0, 54, 63, 63], fill=(54, 58, 62, 255))
        draw.rectangle([0, 24, 63, 30], fill=(*band_col, 255))
        draw.rectangle([16, 12, 47, 46], fill=(body_col[0] - 8, body_col[1] - 8, body_col[2] - 8, 255),
                       outline=(36, 40, 44, 255))
        # Center impeller hub bolts
        draw.ellipse([22, 18, 41, 37], fill=(86, 92, 96, 255), outline=(34, 38, 42, 255))
        draw.ellipse([28, 24, 35, 31], fill=(138, 142, 146, 255))
        for bx, by in ((18, 14), (44, 14), (18, 42), (44, 42)):
            draw.rectangle([bx, by, bx + 1, by + 1], fill=(162, 166, 170, 255))
        if style == 1:
            # Caution diagonal band
            for x in range(0, 64, 8):
                draw.rectangle([x, 54, min(63, x + 3), 59], fill=(32, 34, 36, 255))

        arr = np.asarray(img, dtype=np.float32)
        if rusty:
            rust_mask = np.clip(n + 0.15, 0, 1)
            arr[..., 0] = np.clip(arr[..., 0] + rust_mask * 54.0, 0, 255)
            arr[..., 1] = np.clip(arr[..., 1] + rust_mask * 18.0, 0, 255)
            arr[..., 2] = np.clip(arr[..., 2] - rust_mask * 12.0, 0, 255)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 6.5, 0, 255)
        h = n * 0.14
        h[18:38, 22:42] += 0.25
        smooth = np.full((sz, sz), 68.0 if rusty else 112.0, dtype=np.float32)
        metal = np.full((sz, sz), 145.0 if rusty else 178.0, dtype=np.float32)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(h, 2.5), make_spec(sz, smooth, metal=metal, porosity=16))

        model_name = tex_name
        write_json(MODELS / f"{model_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "body": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                # Heavy bolt-down base plate
                make_box_element(1.5, 0, 1.5, 14.5, 2.2, 14.5, "#trim"),
                # Volute pump barrel
                make_box_element(3, 2.2, 2.5, 13, 12, 13.5, "#body"),
                # Front suction intake flange (facing -Z)
                make_box_element(5, 4, 0.5, 11, 10, 2.5, "#trim"),
                # Top discharge riser + top flange
                make_box_element(5.5, 12, 5.5, 10.5, 15, 10.5, "#body"),
                make_box_element(4.5, 14.8, 4.5, 11.5, 16, 11.5, "#trim"),
                # Rear shaft coupling toward motor housing (+Z)
                make_box_element(5.5, 4.5, 13.5, 10.5, 9.5, 16, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"{NS}{model_name}"}
            if rot:
                entry["y"] = rot
            pump_variants[f"facing={dir_name},style={style}"] = entry

    write_json(BLOCKSTATES / "booster_pump_body.json", {"variants": pump_variants})
    flat_item_and_loot("booster_pump_body", f"{NS}booster_pump_body_s0")

    # 3c. pump_motor_housing (exposed=false / true)
    motor_variants = {}
    for exposed in (False, True):
        tag = "exposed" if exposed else "sealed"
        tex_name = f"pump_motor_housing_{tag}"
        n = fbm_noise(2140 + (1 if exposed else 0), sz)
        img = Image.new("RGBA", (sz, sz), (56, 86, 72, 255))
        draw = ImageDraw.Draw(img)
        emit = np.zeros((sz, sz), dtype=np.float32)
        # Cooling fins across casing
        for fy in range(6, 56, 5):
            draw.rectangle([2, fy, 61, fy + 2], fill=(42, 66, 56, 255))
            draw.rectangle([2, fy + 2, 61, fy + 3], fill=(74, 104, 88, 255))
        # Terminal box emblem
        draw.rectangle([42, 10, 58, 24], fill=(82, 86, 90, 255), outline=(30, 34, 38, 255))
        if exposed:
            # Cutaway casing exposing copper stator windings
            draw.rectangle([10, 14, 42, 48], fill=(28, 24, 22, 255), outline=(118, 122, 126, 255))
            for wy in range(18, 46, 4):
                draw.rectangle([13, wy, 39, wy + 2], fill=(186, 108, 52, 255))
            draw.rectangle([20, 22, 32, 40], fill=(112, 118, 124, 255))
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 6.0, 0, 255)
        h = n * 0.10
        for fy in range(6, 56, 5):
            h[fy:fy + 2, 2:62] += 0.28
        if exposed:
            h[14:49, 10:43] -= 0.40
        smooth = np.full((sz, sz), 106.0, dtype=np.float32)
        metal = np.full((sz, sz), 182.0, dtype=np.float32)
        if exposed:
            metal[14:49, 10:43] = 224.0
            smooth[14:49, 10:43] = 154.0
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(h, 2.6), make_spec(sz, smooth, metal=metal, porosity=12, emissive=emit))

        model_elems = [
            make_box_element(2, 0, 2, 14, 2, 14, "#trim"),
            make_box_element(2.5, 2, 2.5, 13.5, 11.5, 13.5, "#motor"),
            make_box_element(6, 5, 0, 10, 9, 2.5, "#trim"),  # front coupling toward pump
            make_box_element(5.5, 11.5, 5.5, 10.5, 14, 10.5, "#trim"),  # top junction box
        ]
        if exposed:
            # Slightly smaller inner core reveal
            model_elems[1] = make_box_element(3, 2, 2.5, 13, 11, 13.5, "#motor")
        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "motor": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": model_elems,
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"{NS}{tex_name}"}
            if rot:
                entry["y"] = rot
            motor_variants[f"facing={dir_name},exposed={'true' if exposed else 'false'}"] = entry

    write_json(BLOCKSTATES / "pump_motor_housing.json", {"variants": motor_variants})
    flat_item_and_loot("pump_motor_housing", f"{NS}pump_motor_housing_sealed")

    # 3d. pump_starter_cabinet (styles 0, 1, 2)
    cab_variants = {}
    for style in range(3):
        tex_name = f"pump_starter_cabinet_s{style}"
        n = fbm_noise(2150 + style, sz)
        base_col = (94, 102, 98) if style < 2 else (78, 80, 76)
        img = Image.new("RGBA", (sz, sz), (*base_col, 255))
        draw = ImageDraw.Draw(img)
        emit = np.zeros((sz, sz), dtype=np.float32)

        # Cabinet door frame
        draw.rectangle([4, 4, 59, 60], fill=(base_col[0] - 8, base_col[1] - 8, base_col[2] - 8, 255), outline=(42, 46, 48, 255))
        # Analog ammeter dial
        draw.rectangle([10, 10, 30, 26], fill=(224, 226, 214, 255), outline=(34, 38, 40, 255))
        draw.line([20, 23, 25 if style == 0 else (16 if style == 1 else 14), 14], fill=(180, 42, 38, 255), width=1)
        emit[11:25, 11:29] = 60 if style < 2 else 25
        # Indicator lamps (green run / red trip)
        if style == 0:
            draw.rectangle([36, 12, 42, 17], fill=(76, 224, 118, 255))
            emit[12:18, 36:43] = 200
            draw.rectangle([47, 12, 53, 17], fill=(108, 42, 42, 255))
        elif style == 1:
            draw.rectangle([36, 12, 42, 17], fill=(235, 178, 62, 255))
            emit[12:18, 36:43] = 195
            draw.rectangle([47, 12, 53, 17], fill=(208, 62, 56, 255))
            emit[12:18, 47:54] = 140
        else:
            draw.rectangle([36, 12, 42, 17], fill=(42, 54, 46, 255))
            draw.rectangle([47, 12, 53, 17], fill=(214, 58, 44, 255))
            emit[12:18, 47:54] = 155
        # Push buttons + louver vents + rotary handle
        draw.rectangle([14, 32, 22, 38], fill=(48, 148, 76, 255))
        draw.rectangle([26, 32, 34, 38], fill=(184, 52, 46, 255))
        draw.rectangle([44, 28, 52, 40], fill=(38, 40, 44, 255))
        for vy in range(44, 57, 3):
            draw.rectangle([10, vy, 53, vy + 1], fill=(44, 48, 50, 255))

        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 5.5, 0, 255)
        h = n * 0.08
        h[10:27, 10:31] -= 0.18
        for vy in range(44, 57, 3):
            h[vy:vy + 2, 10:54] -= 0.25
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(h, 2.2), make_spec(sz, 104.0, metal=168, porosity=10, emissive=emit))

        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(1, 0, 4, 15, 16, 16, "#trim", faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
                make_box_element(1.5, 14.5, 3.2, 14.5, 16, 4.2, "#trim"),
                make_box_element(11, 6, 3.3, 13, 9, 4, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"{NS}{tex_name}"}
            if rot:
                entry["y"] = rot
            cab_variants[f"facing={dir_name},style={style}"] = entry

    write_json(BLOCKSTATES / "pump_starter_cabinet.json", {"variants": cab_variants})
    flat_item_and_loot("pump_starter_cabinet", f"{NS}pump_starter_cabinet_s0")


# ---------------------------------------------------------------------------
# 4. Valve Control Room props (pipe_schematic_board, valve_control_console, handwheel_manifold, lockout_valve_tag)
# ---------------------------------------------------------------------------
def build_valve_control_props():
    sz = 64

    # 4a. pipe_schematic_board (parts single/left/mid/right x styles 0..2)
    board_variants = {}
    for part in ("single", "left", "mid", "right"):
        for style in range(3):
            tex_name = f"pipe_schematic_board_{part}_s{style}"
            n = fbm_noise(2160 + style * 11 + len(part), sz)
            bg = (22, 34, 38) if style < 2 else (24, 24, 26)
            img = Image.new("RGBA", (sz, sz), (*bg, 255))
            draw = ImageDraw.Draw(img)
            emit = np.zeros((sz, sz), dtype=np.float32)

            # Frame edges
            draw.rectangle([0, 0, 63, 3], fill=(64, 68, 72, 255))
            draw.rectangle([0, 60, 63, 63], fill=(64, 68, 72, 255))
            if part in ("single", "left"):
                draw.rectangle([0, 0, 3, 63], fill=(64, 68, 72, 255))
            if part in ("single", "right"):
                draw.rectangle([60, 0, 63, 63], fill=(64, 68, 72, 255))

            pipe_col = (56, 164, 138) if style == 0 else ((188, 138, 48) if style == 1 else (58, 64, 68))
            node_col = (96, 238, 178) if style == 0 else ((245, 192, 74) if style == 1 else (218, 78, 48))
            pipe_emit = 95 if style < 2 else 0
            node_emit = 205 if style < 2 else 145

            # Schematic horizontal & vertical manifolds matching adjacent tiles cleanly
            x_start = 8 if part in ("single", "left") else 0
            x_end = 55 if part in ("single", "right") else 63
            for ry in (18, 34, 48):
                draw.rectangle([x_start, ry, x_end, ry + 2], fill=(*pipe_col, 255))
                if pipe_emit:
                    emit[ry:ry + 3, x_start:x_end + 1] = pipe_emit
            # Vertical risers + valve node squares
            for vx in (18, 34, 48):
                if vx < x_start + 2 or vx > x_end - 2:
                    continue
                draw.rectangle([vx, 14, vx + 2, 52], fill=(*pipe_col, 255))
                if pipe_emit:
                    emit[14:53, vx:vx + 3] = pipe_emit
            if style < 2 or part in ("single", "mid"):
                for nx, ny in ((17, 17), (33, 33), (47, 47)):
                    if nx < x_start + 2 or nx > x_end - 4:
                        continue
                    draw.rectangle([nx, ny, nx + 4, ny + 4], fill=(*node_col, 255))
                    emit[ny:ny + 5, nx:nx + 5] = node_emit
                    if style == 2:
                        break
            if style == 1:
                # Extra red alarm node
                draw.rectangle([26, 25, 31, 30], fill=(235, 68, 56, 255))
                emit[25:31, 26:32] = 220

            arr = np.asarray(img, dtype=np.float32)
            arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 4.5, 0, 255)
            h = n * 0.06
            h[0:4, :] += 0.2
            h[60:64, :] += 0.2
            save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                     height_to_normal(h, 2.0), make_spec(sz, 138.0, metal=48, porosity=6, emissive=emit))

            fx = 0.5 if part in ("single", "left") else 0.0
            tx = 15.5 if part in ("single", "right") else 16.0
            write_json(MODELS / f"{tex_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}{tex_name}", "front": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
                "elements": [
                    make_box_element(fx, 0.5, 13.5, tx, 15.5, 16, "#trim",
                                     faces={"north": {"texture": "#front", "uv": [0, 0, 16, 16]}}),
                ]
            })
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": f"{NS}{tex_name}"}
                if rot:
                    entry["y"] = rot
                board_variants[f"facing={dir_name},part={part},style={style}"] = entry

    write_json(BLOCKSTATES / "pipe_schematic_board.json", {"variants": board_variants})
    flat_item_and_loot("pipe_schematic_board", f"{NS}pipe_schematic_board_single_s0")

    # 4b. valve_control_console (parts single/left/mid/right x styles 0..2)
    con_variants = {}
    for part in ("single", "left", "mid", "right"):
        for style in range(3):
            tex_name = f"valve_control_console_{part}_s{style}"
            n = fbm_noise(2170 + style * 13 + len(part), sz)
            metal_col = (72, 78, 82) if style < 2 else (62, 64, 62)
            img = Image.new("RGBA", (sz, sz), (*metal_col, 255))
            draw = ImageDraw.Draw(img)
            emit = np.zeros((sz, sz), dtype=np.float32)

            # Upper console panel strip (y=6..28)
            draw.rectangle([2, 4, 61, 30], fill=(38, 42, 46, 255), outline=(92, 98, 102, 255))
            # Intercom speaker grille or analog meters
            if part in ("single", "mid"):
                for sy in range(8, 22, 3):
                    draw.rectangle([8, sy, 24, sy + 1], fill=(22, 24, 26, 255))
                # Status buttons
                bcol = (84, 218, 134) if style == 0 else ((238, 178, 64) if style == 1 else (204, 66, 52))
                draw.rectangle([30, 10, 36, 15], fill=(*bcol, 255))
                emit[10:16, 30:37] = 190 if style < 2 else 145
                if style < 2:
                    draw.rectangle([40, 10, 54, 22], fill=(222, 224, 206, 255))
                    emit[10:23, 40:55] = 85
            else:
                # Side toggle switch matrix & clipboard/paper detail
                for gx in range(8, 52, 8):
                    draw.rectangle([gx, 10, gx + 4, 16], fill=(168, 172, 176, 255))
                    if style < 2:
                        draw.rectangle([gx + 1, 20, gx + 3, 23], fill=(96, 216, 136) if style == 0 else (238, 184, 68))
                        emit[20:24, gx + 1:gx + 4] = 170
            # Lower desk cabinet doors
            draw.rectangle([3, 34, 60, 61], fill=(58, 64, 68, 255), outline=(34, 38, 40, 255))
            draw.rectangle([28, 38, 31, 48], fill=(138, 142, 146, 255))

            arr = np.asarray(img, dtype=np.float32)
            arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 5.5, 0, 255)
            h = n * 0.08
            h[4:31, 2:62] -= 0.14
            save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                     height_to_normal(h, 2.2), make_spec(sz, 98.0, metal=165, porosity=12, emissive=emit))

            fx = 0.5 if part in ("single", "left") else 0.0
            tx = 15.5 if part in ("single", "right") else 16.0
            write_json(MODELS / f"{tex_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}{tex_name}", "panel": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
                "elements": [
                    # Base desk cabinet
                    make_box_element(fx, 0, 3, tx, 10, 16, "#trim",
                                     faces={"north": {"texture": "#panel", "uv": [0, 8.5, 16, 16]}}),
                    # Desk overhang surface
                    make_box_element(fx, 10, 2, tx, 12, 16, "#trim"),
                    # Upper instrument console riser
                    make_box_element(fx, 12, 7.5, tx, 15, 16, "#trim",
                                     faces={"north": {"texture": "#panel", "uv": [0, 1, 16, 7.5]},
                                            "up": {"texture": "#panel", "uv": [0, 1, 16, 7.5]}}),
                ]
            })
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": f"{NS}{tex_name}"}
                if rot:
                    entry["y"] = rot
                con_variants[f"facing={dir_name},part={part},style={style}"] = entry

    write_json(BLOCKSTATES / "valve_control_console.json", {"variants": con_variants})
    flat_item_and_loot("valve_control_console", f"{NS}valve_control_console_single_s0")

    # 4c. handwheel_manifold (open=false/true x styles 0..2)
    hw_variants = {}
    for style in range(3):
        for is_open in (False, True):
            tag = "open" if is_open else "shut"
            tex_name = f"handwheel_manifold_{tag}_s{style}"
            n = fbm_noise(2180 + style * 5 + (1 if is_open else 0), sz)
            pipe_col = (78, 86, 88) if style < 2 else (86, 72, 62)
            wheel_col = (196, 48, 42) if style < 2 else (142, 52, 42)
            img = Image.new("RGBA", (sz, sz), (*pipe_col, 255))
            draw = ImageDraw.Draw(img)
            emit = np.zeros((sz, sz), dtype=np.float32)

            # Red spoked cast-iron wheel face
            draw.ellipse([6, 6, 57, 57], outline=(*wheel_col, 255), width=6)
            if is_open:
                # Diagonal spokes (rotated 45 deg) + green OPEN indicator dot
                draw.line([14, 14, 49, 49], fill=(*wheel_col, 255), width=4)
                draw.line([14, 49, 49, 14], fill=(*wheel_col, 255), width=4)
                draw.rectangle([28, 28, 35, 35], fill=(84, 224, 128, 255))
                emit[28:36, 28:36] = 165
            else:
                # Orthogonal spokes (+) + brass center nut
                draw.rectangle([29, 8, 34, 55], fill=(*wheel_col, 255))
                draw.rectangle([8, 29, 55, 34], fill=(*wheel_col, 255))
                draw.rectangle([27, 27, 36, 36], fill=(184, 152, 72, 255))

            arr = np.asarray(img, dtype=np.float32)
            arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 5.0, 0, 255)
            h = n * 0.12
            save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                     height_to_normal(h, 2.3), make_spec(sz, 118.0, metal=180, porosity=10, emissive=emit))

            # Handwheel offset subtly when open so 3D silhouette also shifts
            w_z0 = 4.6 if is_open else 6.0
            w_z1 = 6.2 if is_open else 7.5
            write_json(MODELS / f"{tex_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}{tex_name}", "wheel": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
                "elements": [
                    # Two vertical steel pipes
                    make_box_element(2.5, 0, 10, 5.5, 16, 13, "#trim"),
                    make_box_element(10.5, 0, 10, 13.5, 16, 13, "#trim"),
                    # Cross manifold block + wall brackets
                    make_box_element(1.5, 5.5, 9, 14.5, 9.5, 13.5, "#trim"),
                    make_box_element(1.5, 2, 13, 14.5, 4, 16, "#trim"),
                    make_box_element(1.5, 12, 13, 14.5, 14, 16, "#trim"),
                    # Twin brass valve stems
                    make_box_element(3.2, 6.5, w_z1, 4.8, 8.5, 9, "#trim"),
                    make_box_element(11.2, 6.5, w_z1, 12.8, 8.5, 9, "#trim"),
                    # Twin red handwheels
                    make_box_element(1.5, 5, w_z0, 6.5, 10, w_z1, "#wheel"),
                    make_box_element(9.5, 5, w_z0, 14.5, 10, w_z1, "#wheel"),
                ]
            })
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": f"{NS}{tex_name}"}
                if rot:
                    entry["y"] = rot
                hw_variants[f"facing={dir_name},open={'true' if is_open else 'false'},style={style}"] = entry

    write_json(BLOCKSTATES / "handwheel_manifold.json", {"variants": hw_variants})
    flat_item_and_loot("handwheel_manifold", f"{NS}handwheel_manifold_shut_s0")

    # 4d. lockout_valve_tag
    n_loto = fbm_noise(2195, sz)
    img_l = Image.new("RGBA", (sz, sz), (218, 42, 42, 255))
    draw_l = ImageDraw.Draw(img_l)
    emit_l = np.zeros((sz, sz), dtype=np.float32)
    draw_l.rectangle([4, 4, 59, 59], fill=(214, 38, 38, 255), outline=(235, 232, 224, 255))
    draw_l.rectangle([8, 20, 55, 52], fill=(236, 232, 222, 255))
    draw_pixel_text(draw_l, 14, 10, "LOTO", (245, 240, 230, 255), scale=1, emissive_arr=emit_l, emit_val=70)
    draw_pixel_text(draw_l, 12, 28, "LOCK", (196, 32, 32, 255), scale=2)
    arr_l = np.asarray(img_l, dtype=np.float32)
    arr_l[..., :3] = np.clip(arr_l[..., :3] + n_loto[..., None] * 5.0, 0, 255)
    save_tex("lockout_valve_tag", Image.fromarray(arr_l.astype("uint8"), "RGBA"),
             height_to_normal(n_loto * 0.08, 2.0), make_spec(sz, 92.0, metal=24, porosity=16, emissive=emit_l))
    write_json(MODELS / "lockout_valve_tag.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}lockout_valve_tag", "tag": f"{NS}lockout_valve_tag", "trim": f"{NS}utility_metal_trim"},
        "elements": [
            make_box_element(6, 0, 11, 10, 16, 15, "#trim"),
            make_box_element(4, 5, 9, 12, 13, 16, "#trim"),
            make_box_element(5, 6, 7.5, 11, 11.5, 9, "#trim"),
            make_box_element(6, 1.5, 7, 10, 6.5, 7.8, "#tag"),
        ]
    })
    write_json(BLOCKSTATES / "lockout_valve_tag.json", {"variants": facing_variants_north_base(f"{NS}lockout_valve_tag")})
    flat_item_and_loot("lockout_valve_tag")


# ---------------------------------------------------------------------------
# 5. Water Treatment Room props (filtration_tank_lower/upper, chemical_dosing_drum, sampling_sink)
# ---------------------------------------------------------------------------
def build_water_treatment_props():
    sz = 64

    # 5a. filtration_tank_lower & filtration_tank_upper (styles 0..2)
    lower_variants = {}
    upper_variants = {}
    tank_colors = [
        (0, (56, 102, 138), False),
        (1, (62, 114, 142), False),
        (2, (74, 86, 88), True),
    ]
    for style, col, scaled in tank_colors:
        n1 = fbm_noise(2200 + style, sz)
        # Clean cylindrical shell texture (no sight glass, no dial, zero emission)
        tex_body = f"filtration_tank_body_s{style}"
        img_body = Image.new("RGBA", (sz, sz), (*col, 255))
        draw_b = ImageDraw.Draw(img_body)
        draw_b.rectangle([0, 6, 63, 12], fill=(42, 54, 66, 255))
        draw_b.rectangle([0, 48, 63, 54], fill=(42, 54, 66, 255))
        arr_b = np.asarray(img_body, dtype=np.float32)
        if scaled:
            scale_mask = np.clip((n1 + 0.15) * 1.1, 0, 1)
            grad = np.linspace(0.2, 1.0, sz)[:, None]
            crust = np.clip(scale_mask * grad, 0, 0.85)[..., None]
            arr_b[..., :3] = arr_b[..., :3] * (1.0 - crust) + np.array([212.0, 206.0, 194.0]) * crust
        arr_b[..., :3] = np.clip(arr_b[..., :3] + n1[..., None] * 6.0, 0, 255)
        h1 = n1 * 0.12
        spec_tank = make_spec(sz, 82.0 if scaled else 132.0, metal=110 if scaled else 165, porosity=26 if scaled else 10)
        save_tex(tex_body, Image.fromarray(arr_b.astype("uint8"), "RGBA"), height_to_normal(h1, 2.4), spec_tank)

        # Front sight-glass panel (mapped ONLY to north face of front tank panel)
        tex_low = f"filtration_tank_lower_s{style}"
        img1 = Image.fromarray(arr_b.astype("uint8"), "RGBA")
        draw1 = ImageDraw.Draw(img1)
        # Sight glass positioned at y=12..34 so lower front sample port [y=4.8..7.6] sits cleanly below it
        draw1.rectangle([26, 12, 37, 34], fill=(26, 36, 44, 255), outline=(146, 152, 156, 255))
        draw1.rectangle([28, 15, 35, 31], fill=(96, 164, 198, 255) if not scaled else (138, 122, 92, 255))
        save_tex(tex_low, img1, height_to_normal(h1, 2.4), spec_tank)

        write_json(MODELS / f"{tex_low}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}{tex_body}",
                "body": f"{NS}{tex_body}",
                "tank": f"{NS}{tex_low}",
                "trim": f"{NS}utility_metal_trim",
            },
            "elements": [
                # Three steel tripod legs
                make_box_element(2.5, 0, 2.5, 5, 4, 5, "#trim"),
                make_box_element(11, 0, 2.5, 13.5, 4, 5, "#trim"),
                make_box_element(6.75, 0, 11, 9.25, 4, 13.5, "#trim"),
                # Cylindrical pressure shell approximation (clean body on sides/back; sight glass ONLY on north face)
                make_box_element(2.5, 3.5, 2.5, 13.5, 16, 13.5, "#body"),
                make_box_element(2, 4.5, 3.5, 14, 16, 12.5, "#body"),
                make_box_element(3.5, 4.5, 2, 12.5, 16, 14, "#body",
                                 faces={"north": {"texture": "#tank", "uv": [0, 0, 16, 16]}}),
                # Front brass sample port below sight glass
                make_box_element(6.5, 4.8, 1.2, 9.5, 7.6, 2.2, "#trim"),
            ]
        })

        # Clean upper shell texture (horizontal band + optional limescale, NO dial and ZERO emission)
        tex_up = f"filtration_tank_upper_s{style}"
        n2 = fbm_noise(2210 + style, sz)
        img2 = Image.new("RGBA", (sz, sz), (*col, 255))
        draw2 = ImageDraw.Draw(img2)
        draw2.rectangle([0, 44, 63, 52], fill=(42, 54, 66, 255))
        arr2 = np.asarray(img2, dtype=np.float32)
        if scaled:
            crust2 = np.clip((n2 + 0.1) * 0.75, 0, 0.75)[..., None]
            arr2[..., :3] = arr2[..., :3] * (1.0 - crust2) + np.array([208.0, 202.0, 190.0]) * crust2
        arr2[..., :3] = np.clip(arr2[..., :3] + n2[..., None] * 6.0, 0, 255)
        save_tex(tex_up, Image.fromarray(arr2.astype("uint8"), "RGBA"),
                 height_to_normal(n2 * 0.12, 2.4),
                 make_spec(sz, 82.0 if scaled else 132.0, metal=110 if scaled else 165, porosity=22 if scaled else 10, emissive=0))

        # Dedicated small pressure gauge dial texture (subtle glow ONLY inside inner dial circle for style=2)
        tex_gauge = f"filtration_tank_gauge_s{style}"
        img_g = Image.new("RGBA", (sz, sz), (46, 52, 56, 255))
        draw_g = ImageDraw.Draw(img_g)
        emit_g = np.zeros((sz, sz), dtype=np.float32)
        draw_g.rectangle([2, 2, 61, 61], fill=(56, 62, 68, 255), outline=(28, 32, 36, 255))
        draw_g.ellipse([8, 8, 55, 55], fill=(224, 224, 214, 255), outline=(36, 40, 44, 255), width=3)
        draw_g.line([32, 32, 46 if style < 2 else 18, 19], fill=(196, 46, 42, 255), width=3)
        draw_g.ellipse([28, 28, 35, 35], fill=(44, 48, 52, 255))
        if style == 2:
            yy, xx = np.ogrid[:sz, :sz]
            dial_mask = ((xx - 31.5) ** 2 + (yy - 31.5) ** 2) <= (16.0 ** 2)
            emit_g[dial_mask] = 48
        save_tex(tex_gauge, img_g,
                 height_to_normal(n2 * 0.05, 1.8),
                 make_spec(sz, 165.0, metal=120, porosity=8, emissive=emit_g))

        hatch_x0 = 6.2 if scaled else 5.5
        hatch_x1 = 11.2 if scaled else 10.5
        write_json(MODELS / f"{tex_up}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}{tex_up}",
                "tank": f"{NS}{tex_up}",
                "gauge": f"{NS}{tex_gauge}",
                "trim": f"{NS}utility_metal_trim",
            },
            "elements": [
                make_box_element(2.5, 0, 2.5, 13.5, 9, 13.5, "#tank"),
                make_box_element(2, 0, 3.5, 14, 8.5, 12.5, "#tank"),
                make_box_element(3.5, 0, 2, 12.5, 8.5, 14, "#tank"),
                make_box_element(3.5, 9, 3.5, 12.5, 12, 12.5, "#tank"),
                make_box_element(hatch_x0, 12, 5.5, hatch_x1, 14, 10.5, "#trim"),
                # Small protruding front gauge box: dial ONLY on north face
                make_box_element(6.2, 4.0, 1.3, 9.8, 7.6, 2.2, "#trim",
                                 faces={"north": {"texture": "#gauge", "uv": [0, 0, 16, 16]}}),
                make_box_element(6.5, 10, 12.5, 9.5, 12.5, 16, "#trim"),
            ]
        })

        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e_low = {"model": f"{NS}{tex_low}"}
            e_up = {"model": f"{NS}{tex_up}"}
            if rot:
                e_low["y"] = rot
                e_up["y"] = rot
            lower_variants[f"facing={dir_name},style={style}"] = e_low
            upper_variants[f"facing={dir_name},style={style}"] = e_up

    write_json(BLOCKSTATES / "filtration_tank_lower.json", {"variants": lower_variants})
    flat_item_and_loot("filtration_tank_lower", f"{NS}filtration_tank_lower_s0")
    write_json(BLOCKSTATES / "filtration_tank_upper.json", {"variants": upper_variants})
    flat_item_and_loot("filtration_tank_upper", f"{NS}filtration_tank_upper_s0")

    # 5b. chemical_dosing_drum (styles 0..2)
    drum_variants = {}
    for style in range(3):
        tex_name = f"chemical_dosing_drum_s{style}"
        n = fbm_noise(2220 + style, sz)
        blue = (32, 92, 168) if style < 2 else (44, 78, 122)
        img = Image.new("RGBA", (sz, sz), (*blue, 255))
        draw = ImageDraw.Draw(img)
        draw.rectangle([0, 14, 63, 19], fill=(24, 68, 128, 255))
        draw.rectangle([0, 42, 63, 47], fill=(24, 68, 128, 255))
        # White HDPE sight level strip on front
        draw.rectangle([26, 8, 37, 56], fill=(208, 214, 218, 255), outline=(20, 42, 74, 255))
        fill_top = 18 if style == 0 else (30 if style == 1 else 50)
        reagent = (64, 178, 212) if style < 2 else (136, 124, 84)
        draw.rectangle([28, fill_top, 35, 54], fill=(*reagent, 255))
        for ry in range(14, 54, 6):
            draw.rectangle([27, ry, 30, ry], fill=(42, 48, 56, 255))
        arr = np.asarray(img, dtype=np.float32)
        arr[..., :3] = np.clip(arr[..., :3] + n[..., None] * 6.0, 0, 255)
        save_tex(tex_name, Image.fromarray(arr.astype("uint8"), "RGBA"),
                 height_to_normal(n * 0.10, 2.2), make_spec(sz, 128.0, metal=16, porosity=12))

        shell_faces = {d: {"texture": "#drum", "uv": [0, 0, 6, 16]} for d in ("north", "south", "east", "west", "up", "down")}
        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "drum": f"{NS}{tex_name}", "trim": f"{NS}utility_metal_trim"},
            "elements": [
                make_box_element(3, 0, 3, 13, 14, 13, "#drum", faces=shell_faces),
                make_box_element(2.5, 3.5, 2.5, 13.5, 5, 13.5, "#drum", faces=shell_faces),
                make_box_element(2.5, 9.5, 2.5, 13.5, 11, 13.5, "#drum", faces=shell_faces),
                make_box_element(6.8, 2, 2.2, 9.2, 12, 3, "#trim", faces={"north": {"texture": "#drum", "uv": [6.5, 2, 9.5, 14]}}),
                make_box_element(5.5, 14, 5.5, 10.5, 15.8, 10.5, "#trim"),
            ]
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{tex_name}"}
            if rot:
                e["y"] = rot
            drum_variants[f"facing={dir_name},style={style}"] = e

    write_json(BLOCKSTATES / "chemical_dosing_drum.json", {"variants": drum_variants})
    flat_item_and_loot("chemical_dosing_drum", f"{NS}chemical_dosing_drum_s0")

    # 5c. sampling_sink (running=false/true)
    n_sink = fbm_noise(2230, sz)
    img_sink = Image.new("RGBA", (sz, sz), (146, 152, 156, 255))
    draw_s = ImageDraw.Draw(img_sink)
    draw_s.rectangle([4, 4, 59, 59], fill=(134, 140, 144, 255), outline=(74, 78, 82, 255))
    draw_s.rectangle([10, 10, 53, 53], fill=(92, 98, 102, 255))
    draw_s.ellipse([28, 28, 35, 35], fill=(32, 36, 40, 255))
    arr_sink = np.asarray(img_sink, dtype=np.float32)
    arr_sink[..., :3] = np.clip(arr_sink[..., :3] + n_sink[..., None] * 5.0, 0, 255)
    save_tex("sampling_sink", Image.fromarray(arr_sink.astype("uint8"), "RGBA"),
             height_to_normal(n_sink * 0.08, 2.0), make_spec(sz, 168.0, metal=215, porosity=6))

    # Subtle dark translucent water stream/basin texture
    img_wat = Image.new("RGBA", (sz, sz), (46, 118, 148, 195))
    arr_wat = np.asarray(img_wat, dtype=np.float32)
    arr_wat[..., :3] = np.clip(arr_wat[..., :3] + n_sink[..., None] * 10.0, 0, 255)
    save_tex("sampling_sink_water", Image.fromarray(arr_wat.astype("uint8"), "RGBA"),
             height_to_normal(n_sink * 0.14, 2.0), make_spec(sz, 224.0, metal=8, porosity=4))

    sink_variants = {}
    for running in (False, True):
        tag = "running" if running else "dry"
        model_name = f"sampling_sink_{tag}"
        elems = [
            # 4 legs
            make_box_element(1.5, 0, 3.5, 3, 8, 5, "#trim"),
            make_box_element(13, 0, 3.5, 14.5, 8, 5, "#trim"),
            make_box_element(1.5, 0, 13.5, 3, 8, 15, "#trim"),
            make_box_element(13, 0, 13.5, 14.5, 8, 15, "#trim"),
            # Basin outer shell (open top)
            make_box_element(1, 8, 3, 15, 9, 15, "#sink"),
            make_box_element(1, 9, 3, 15, 12, 4, "#sink"),
            make_box_element(1, 9, 4, 2, 12, 14, "#sink"),
            make_box_element(14, 9, 4, 15, 12, 14, "#sink"),
            # Splashback
            make_box_element(1, 9, 14, 15, 16, 16, "#sink"),
            # Twin gooseneck taps
            make_box_element(4.5, 12, 12, 5.5, 15, 14, "#sink"),
            make_box_element(4.5, 14.5, 10, 5.5, 15.5, 12, "#sink"),
            make_box_element(10.5, 12, 12, 11.5, 15, 14, "#sink"),
            make_box_element(10.5, 14.5, 10, 11.5, 15.5, 12, "#sink"),
        ]
        if running:
            elems.append(make_box_element(2, 9.2, 4, 14, 10.6, 14, "#water"))
            elems.append(make_box_element(4.7, 10.6, 10.2, 5.3, 14.5, 10.8, "#water"))
        write_json(MODELS / f"{model_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}sampling_sink",
                "sink": f"{NS}sampling_sink",
                "trim": f"{NS}utility_metal_trim",
                "water": f"{NS}sampling_sink_water",
            },
            "elements": elems,
        })
        for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}{model_name}"}
            if rot:
                e["y"] = rot
            sink_variants[f"facing={dir_name},running={'true' if running else 'false'}"] = e

    write_json(BLOCKSTATES / "sampling_sink.json", {"variants": sink_variants})
    flat_item_and_loot("sampling_sink", f"{NS}sampling_sink_dry")


def main():
    build_surfaces()
    build_room_signs()
    build_trim_and_pump_props()
    build_valve_control_props()
    build_water_treatment_props()
    print("Generated Level 2 Phase 1 textures (base + realistic labPBR), models, blockstates, items, and loot tables.")


if __name__ == "__main__":
    main()
