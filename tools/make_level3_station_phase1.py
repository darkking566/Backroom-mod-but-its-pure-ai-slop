"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 3 Phase 1 realistic power-station halls (CONTROL_ROOM, TRANSFORMER_BAY, PUMP_ROOM + Room Signs).

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level3_station_phase1.py

Follows docs/6-畫面規範/風格規範.md:
- 128x128 for full-block architectural surfaces (station_control_floor, station_grate_floor, station_hazard_floor, station_wire_glass)
- 64x64 for all equipment, props, gauges, valves, and industrial room signs
- Outputs identical base & realistic labPBR textures so both vanilla and shaders render crisply.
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


def blend_wear(rgba: Image.Image, noise: np.ndarray, amt: float = 7.0) -> Image.Image:
    arr = np.asarray(rgba.convert("RGBA"), dtype=np.float32)
    alpha = arr[..., 3:4]
    arr[..., :3] = np.clip(arr[..., :3] + (noise * amt)[..., None], 0, 255)
    arr[..., 3:4] = alpha
    return Image.fromarray(np.rint(arr).astype("uint8"), "RGBA")


def save_tex(name: str, rgba: Image.Image, n_img: Image.Image, s_img: Image.Image):
    for folder in (TEXTURES, REALISTIC_TEX):
        folder.mkdir(parents=True, exist_ok=True)
        rgba.save(folder / f"{name}.png", optimize=True)
        n_img.save(folder / f"{name}_n.png", optimize=True)
        s_img.save(folder / f"{name}_s.png", optimize=True)


def flat_item_and_loot(name: str, model_parent: str | None = None, has_loot: bool = True):
    parent = model_parent or f"{NS}{name}"
    write_json(ITEM_MODELS / f"{name}.json", {"parent": parent})
    write_json(ITEMS_DEF / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}})
    if has_loot:
        write_json(LOOT / f"{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}]
            }]
        })


def facing_variants_south_base(model_for_south: str) -> dict:
    """Level 3 convention: base model faces SOUTH (+Z), mounted at z=0."""
    return {
        "facing=south": {"model": model_for_south},
        "facing=west": {"model": model_for_south, "y": 90},
        "facing=north": {"model": model_for_south, "y": 180},
        "facing=east": {"model": model_for_south, "y": 270},
    }


def make_box_element(fx, fy, fz, tx, ty, tz, tex_all: str, faces: dict | None = None) -> dict:
    assert 0.0 <= fx <= 16.0 and 0.0 <= fy <= 16.0 and 0.0 <= fz <= 16.0, f"OOB from: {(fx, fy, fz)}"
    assert 0.0 <= tx <= 16.0 and 0.0 <= ty <= 16.0 and 0.0 <= tz <= 16.0, f"OOB to: {(tx, ty, tz)}"
    default_faces = {d: {"texture": tex_all} for d in ("north", "south", "east", "west", "up", "down")}
    if faces:
        for k, v in faces.items():
            if v is None:
                default_faces.pop(k, None)
            else:
                default_faces[k] = v
    return {"from": [fx, fy, fz], "to": [tx, ty, tz], "faces": default_faces}


# Tiny 3x5 bitmap font for crisp 64px industrial signage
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
    "X": ["101", "101", "010", "101", "101"],
    "Y": ["101", "101", "010", "010", "010"],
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
# 1. Architectural 128x128 surfaces + Wire Glass
# ---------------------------------------------------------------------------
def build_surfaces():
    sz = 128

    # 1a. station_control_floor: dark anti-static raised floor tiles with micro-perforated grid
    n1 = fbm_noise(3101, sz)
    arr = np.zeros((sz, sz, 4), dtype=np.float32)
    h = n1 * 0.08
    ao = np.full((sz, sz), 255.0, dtype=np.float32)
    smooth = np.full((sz, sz), 98.0, dtype=np.float32)
    metal = np.full((sz, sz), 45.0, dtype=np.float32)

    for y in range(sz):
        py = y % 64
        for x in range(sz):
            px = x % 64
            seam = px == 0 or py == 0 or px == 63 or py == 63
            bevel = px == 1 or py == 1 or px == 62 or py == 62
            perf = (6 <= px <= 57 and 6 <= py <= 57) and (px % 4 == 2 and py % 4 == 2)
            screw = (px in (4, 59) and py in (4, 59))
            if seam:
                c = np.array([32.0, 36.0, 42.0])
                h[y, x] -= 0.55
                ao[y, x] = 165.0
                smooth[y, x] = 35.0
            elif screw:
                c = np.array([128.0, 134.0, 140.0])
                h[y, x] += 0.25
                metal[y, x] = 195.0
                smooth[y, x] = 155.0
            elif perf:
                c = np.array([40.0, 45.0, 52.0])
                h[y, x] -= 0.38
                ao[y, x] = 195.0
                smooth[y, x] = 28.0
            elif bevel:
                c = np.array([76.0, 82.0, 90.0])
                h[y, x] -= 0.12
                ao[y, x] = 225.0
                metal[y, x] = 110.0
            else:
                c = np.array([62.0, 68.0, 76.0])
                smooth[y, x] += n1[y, x] * 12.0
            arr[y, x, :3] = np.clip(c + n1[y, x] * 5.0, 0, 255)
            arr[y, x, 3] = 255.0

    save_tex("station_control_floor", Image.fromarray(arr.astype("uint8"), "RGBA"),
             height_to_normal(h, 2.8, ao), make_spec(sz, smooth, metal=metal, porosity=10))
    write_json(MODELS / "station_control_floor.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}station_control_floor"}})
    write_json(BLOCKSTATES / "station_control_floor.json",
               {"variants": {"": {"model": f"{NS}station_control_floor"}}})
    flat_item_and_loot("station_control_floor")

    # 1b. station_grate_floor: galvanized steel floor grating over dark drainage trench
    n2 = fbm_noise(3102, sz)
    arr2 = np.zeros((sz, sz, 4), dtype=np.float32)
    h2 = n2 * 0.08
    ao2 = np.full((sz, sz), 255.0, dtype=np.float32)
    sm2 = np.full((sz, sz), 120.0, dtype=np.float32)
    mt2 = np.full((sz, sz), 185.0, dtype=np.float32)

    for y in range(sz):
        py = y % 16
        for x in range(sz):
            px = x % 16
            frame = (x < 4 or x >= sz - 4 or y < 4 or y >= sz - 4)
            bar_x = (px in (0, 1, 7, 8))
            bar_y = (py in (0, 1, 7, 8))
            if frame:
                c = np.array([104.0, 110.0, 116.0])
                h2[y, x] += 0.25
                sm2[y, x] = 148.0
            elif bar_x or bar_y:
                c = np.array([118.0, 124.0, 130.0]) if bar_x else np.array([96.0, 102.0, 108.0])
                h2[y, x] += 0.15 if bar_x else 0.05
            else:
                c = np.array([22.0, 26.0, 28.0])
                h2[y, x] -= 0.70
                ao2[y, x] = 135.0
                sm2[y, x] = 30.0
                mt2[y, x] = 20.0
            arr2[y, x, :3] = np.clip(c + n2[y, x] * 7.0, 0, 255)
            arr2[y, x, 3] = 255.0

    save_tex("station_grate_floor", Image.fromarray(arr2.astype("uint8"), "RGBA"),
             height_to_normal(h2, 3.0, ao2), make_spec(sz, sm2, metal=mt2, porosity=12))
    write_json(MODELS / "station_grate_floor.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}station_grate_floor"}})
    write_json(BLOCKSTATES / "station_grate_floor.json",
               {"variants": {"": {"model": f"{NS}station_grate_floor"}}})
    flat_item_and_loot("station_grate_floor")

    # 1c. station_hazard_floor: worn industrial concrete slab with yellow/black diagonal hazard perimeter
    n3 = fbm_noise(3103, sz)
    arr3 = np.zeros((sz, sz, 4), dtype=np.float32)
    h3 = n3 * 0.16
    ao3 = np.full((sz, sz), 255.0, dtype=np.float32)
    sm3 = np.full((sz, sz), 62.0, dtype=np.float32)

    for y in range(sz):
        for x in range(sz):
            border = (y < 22 or y >= sz - 22 or x < 22 or x >= sz - 22)
            inner_seam = (y == 22 or y == sz - 23 or x == 22 or x == sz - 23)
            if border:
                stripe = ((x + y) // 12) % 2 == 0
                c = np.array([204.0, 158.0, 32.0]) if stripe else np.array([34.0, 34.0, 36.0])
                sm3[y, x] = 88.0 if stripe else 55.0
                # Scuff wear along concrete traffic
                if n3[y, x] > 0.42:
                    c = c * 0.65 + np.array([96.0, 96.0, 96.0]) * 0.35
            elif inner_seam:
                c = np.array([58.0, 60.0, 62.0])
                h3[y, x] -= 0.35
                ao3[y, x] = 185.0
            else:
                c = np.array([104.0, 106.0, 108.0])
            arr3[y, x, :3] = np.clip(c + n3[y, x] * 9.0, 0, 255)
            arr3[y, x, 3] = 255.0

    save_tex("station_hazard_floor", Image.fromarray(arr3.astype("uint8"), "RGBA"),
             height_to_normal(h3, 2.5, ao3), make_spec(sz, sm3, metal=10, porosity=42))
    write_json(MODELS / "station_hazard_floor.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}station_hazard_floor"}})
    write_json(BLOCKSTATES / "station_hazard_floor.json",
               {"variants": {"": {"model": f"{NS}station_hazard_floor"}}})
    flat_item_and_loot("station_hazard_floor")

    # 1d. station_wire_glass: reinforced steel frame + diamond wire mesh embedded in translucent safety glass
    n4 = fbm_noise(3104, sz)
    arr4 = np.zeros((sz, sz, 4), dtype=np.float32)
    h4 = n4 * 0.04
    sm4 = np.full((sz, sz), 228.0, dtype=np.float32)
    mt4 = np.full((sz, sz), 14.0, dtype=np.float32)

    for y in range(sz):
        for x in range(sz):
            frame = (x < 6 or x >= sz - 6 or y < 6 or y >= sz - 6)
            rivet = (x in (3, sz - 4) and y in (12, 64, sz - 13)) or (y in (3, sz - 4) and x in (12, 64, sz - 13))
            d1 = (x + y) % 16
            d2 = (x - y) % 16
            wire = (d1 == 0 or d2 == 0)
            if frame:
                c = np.array([128.0, 134.0, 140.0]) if rivet else np.array([72.0, 78.0, 84.0])
                a = 255.0
                h4[y, x] += 0.35
                sm4[y, x] = 135.0
                mt4[y, x] = 185.0
            elif wire:
                c = np.array([86.0, 94.0, 100.0])
                a = 225.0
                h4[y, x] += 0.08
                sm4[y, x] = 165.0
                mt4[y, x] = 190.0
            else:
                c = np.array([154.0, 178.0, 184.0])
                a = 96.0
            arr4[y, x, :3] = np.clip(c + n4[y, x] * 5.0, 0, 255)
            arr4[y, x, 3] = a

    save_tex("station_wire_glass", Image.fromarray(arr4.astype("uint8"), "RGBA"),
             height_to_normal(h4, 2.0), make_spec(sz, sm4, metal=mt4, porosity=2))
    write_json(MODELS / "station_wire_glass.json",
               {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}station_wire_glass"}})
    write_json(BLOCKSTATES / "station_wire_glass.json",
               {"variants": {"": {"model": f"{NS}station_wire_glass"}}})
    flat_item_and_loot("station_wire_glass")


# ---------------------------------------------------------------------------
# 2. Control Room Props (64x64)
# ---------------------------------------------------------------------------
def build_control_desk():
    sz = 64
    n = fbm_noise(3110, sz)

    # Shared brushed steel cabinet texture
    steel = np.full((sz, sz, 4), [88, 96, 106, 255], dtype=np.float32) + (n * 6.0)[..., None]
    steel[..., 3] = 255.0
    steel_img = Image.fromarray(np.clip(steel, 0, 255).astype("uint8"), "RGBA")
    sd = ImageDraw.Draw(steel_img)
    sd.rectangle([0, 0, 63, 3], fill=(116, 124, 134, 255))
    sd.rectangle([4, 8, 59, 58], outline=(58, 64, 72, 255), width=2)
    sd.rectangle([10, 18, 53, 24], fill=(48, 54, 62, 255))
    save_tex("station_control_desk_body", steel_img, height_to_normal(n * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 118.0), metal=165, porosity=10))

    # Console top apron texture (switches, pushbuttons, rotary dials)
    top = Image.new("RGBA", (sz, sz), (74, 82, 90, 255))
    td = ImageDraw.Draw(top)
    td.rectangle([2, 2, 61, 61], outline=(84, 92, 100, 255), width=2)
    for cx in range(8, 56, 8):
        td.rectangle([cx, 12, cx + 5, 18], fill=(32, 148, 72, 255) if cx % 16 == 8 else (188, 54, 42, 255))
        td.ellipse([cx + 1, 28, cx + 5, 32], fill=(28, 30, 34, 255), outline=(145, 150, 156, 255))
    td.rectangle([10, 42, 34, 54], fill=(42, 46, 52, 255), outline=(98, 104, 112, 255))
    td.rectangle([40, 42, 54, 54], fill=(168, 42, 36, 255), outline=(210, 170, 58, 255))
    top = blend_wear(top, n, 5.0)
    save_tex("station_control_desk_top", top, height_to_normal(n * 0.12, 1.8),
             make_spec(sz, np.full((sz, sz), 108.0), metal=130, porosity=12))

    # Gauge riser face per style (0=normal green/amber, 1=overload red/orange, 2=dead dark)
    bs_variants = {}
    for style in (0, 1, 2):
        em = np.zeros((sz, sz), dtype=np.float32)
        face = Image.new("RGBA", (sz, sz), (52, 58, 64, 255))
        fd = ImageDraw.Draw(face)
        fd.rectangle([0, 0, 63, 4], fill=(82, 90, 98, 255))
        fd.rectangle([0, 58, 63, 63], fill=(38, 42, 48, 255))

        for gx in (6, 24, 42):
            fd.rectangle([gx, 10, gx + 15, 34], fill=(24, 28, 30, 255), outline=(112, 118, 124, 255))
            if style == 0:
                fd.rectangle([gx + 2, 12, gx + 13, 25], fill=(46, 168, 96, 255))
                fd.line([(gx + 7, 25), (gx + 11, 15)], fill=(235, 245, 220, 255), width=1)
                em[12:26, gx + 2:gx + 14] = 175
            elif style == 1:
                fd.rectangle([gx + 2, 12, gx + 13, 25], fill=(224, 82, 34, 255))
                fd.line([(gx + 7, 25), (gx + 13, 14)], fill=(255, 232, 170, 255), width=1)
                em[12:26, gx + 2:gx + 14] = 225
            else:
                fd.rectangle([gx + 2, 12, gx + 13, 25], fill=(30, 34, 36, 255))
                fd.line([(gx + 2, 13), (gx + 12, 24)], fill=(78, 82, 86, 255), width=1)

        # Status LED row
        for lx in range(8, 56, 6):
            if style == 0:
                col = (68, 232, 118, 255) if (lx // 6) % 3 != 0 else (238, 186, 48, 255)
                ev = 210
            elif style == 1:
                col = (248, 58, 44, 255)
                ev = 235
            else:
                col = (58, 34, 34, 255)
                ev = 0
            fd.rectangle([lx, 42, lx + 3, 46], fill=col)
            if ev > 0:
                em[42:47, lx:lx + 4] = ev

        face = blend_wear(face, n, 4.0)
        tex_name = f"station_control_desk_s{style}"
        save_tex(tex_name, face, height_to_normal(n * 0.10, 1.6),
                 make_spec(sz, np.full((sz, sz), 130.0), metal=85, porosity=8, emissive=em))

        for shape in ("single", "left", "mid", "right"):
            x0 = 1.0 if shape in ("single", "left") else 0.0
            x1 = 15.0 if shape in ("single", "right") else 16.0
            mname = f"station_control_desk_s{style}_{shape}"
            write_json(MODELS / f"{mname}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}station_control_desk_body",
                    "body": f"{NS}station_control_desk_body",
                    "top": f"{NS}station_control_desk_top",
                    "face": f"{NS}{tex_name}",
                },
                "elements": [
                    make_box_element(x0, 0.0, 1.0, x1, 10.0, 12.0, "#body"),
                    make_box_element(x0, 9.5, 6.0, x1, 11.5, 14.0, "#body", faces={"up": {"texture": "#top"}}),
                    make_box_element(x0, 10.0, 0.0, x1, 15.0, 6.0, "#body", faces={"south": {"texture": "#face"}}),
                ],
            })
            for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                key = f"facing={facing},shape={shape},style={style}"
                entry = {"model": f"{NS}{mname}"}
                if y_rot:
                    entry["y"] = y_rot
                bs_variants[key] = entry

    write_json(BLOCKSTATES / "station_control_desk.json", {"variants": bs_variants})
    flat_item_and_loot("station_control_desk", model_parent=f"{NS}station_control_desk_s0_single")


def build_grid_board():
    sz = 64
    n = fbm_noise(3112, sz)

    frame = np.full((sz, sz, 4), [52, 58, 64, 255], dtype=np.float32) + (n * 5.0)[..., None]
    frame[..., 3] = 255.0
    save_tex("station_grid_board_frame", Image.fromarray(np.clip(frame, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n * 0.12, 1.6), make_spec(sz, np.full((sz, sz), 115.0), metal=180, porosity=8))

    bs_variants = {}
    for style in (0, 1, 2):
        for part in ("single", "left", "mid", "right"):
            em = np.zeros((sz, sz), dtype=np.float32)
            img = Image.new("RGBA", (sz, sz), (24, 30, 34, 255))
            d = ImageDraw.Draw(img)
            # Top/bottom bezel rails
            d.rectangle([0, 0, 63, 3], fill=(74, 82, 90, 255))
            d.rectangle([0, 60, 63, 63], fill=(74, 82, 90, 255))
            if part in ("single", "left"):
                d.rectangle([0, 0, 3, 63], fill=(74, 82, 90, 255))
            if part in ("single", "right"):
                d.rectangle([60, 0, 63, 63], fill=(74, 82, 90, 255))

            # Subtle grid markings
            for gx in range(8, 64, 16):
                d.line([(gx, 4), (gx, 59)], fill=(34, 42, 46, 255), width=1)
            for gy in range(12, 60, 16):
                d.line([(4, gy), (59, gy)], fill=(34, 42, 46, 255), width=1)

            if style == 0:
                line_col = (54, 214, 134, 255)
                node_col = (118, 248, 178, 255)
                ev_line, ev_node = 165, 225
            elif style == 1:
                line_col = (228, 118, 36, 255)
                node_col = (252, 62, 48, 255)
                ev_line, ev_node = 195, 240
            else:
                line_col = (46, 54, 58, 255)
                node_col = (118, 42, 42, 255)
                ev_line, ev_node = 0, 95

            # Horizontal schematic bus lines spanning across left/mid/right cleanly
            x_start = 10 if part in ("single", "left") else 0
            x_end = 53 if part in ("single", "right") else 63
            d.rectangle([x_start, 20, x_end, 22], fill=line_col)
            d.rectangle([x_start, 42, x_end, 44], fill=line_col)
            if ev_line > 0:
                em[20:23, x_start:x_end + 1] = ev_line
                em[42:45, x_start:x_end + 1] = ev_line

            # Vertical drop branches & substation indicator squares
            for bx in (18, 44):
                d.rectangle([bx, 22, bx + 1, 42], fill=line_col)
                d.rectangle([bx - 3, 17, bx + 4, 24], fill=node_col, outline=(220, 225, 228, 255))
                if ev_line > 0:
                    em[22:43, bx:bx + 2] = ev_line
                if ev_node > 0 and (style != 2 or bx == 18):
                    em[17:25, bx - 3:bx + 5] = ev_node

            img = blend_wear(img, n, 3.5)
            tex_name = f"station_grid_board_s{style}_{part}"
            save_tex(tex_name, img, height_to_normal(n * 0.08, 1.4),
                     make_spec(sz, np.full((sz, sz), 140.0), metal=45, porosity=4, emissive=em))

            fx = 0.5 if part in ("single", "left") else 0.0
            tx = 15.5 if part in ("single", "right") else 16.0
            fy = 0.5 if part == "single" else 0.0
            ty = 15.5 if part == "single" else 16.0
            mname = f"station_grid_board_s{style}_{part}"
            write_json(MODELS / f"{mname}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}{tex_name}",
                    "frame": f"{NS}station_grid_board_frame",
                    "front": f"{NS}{tex_name}",
                },
                "elements": [
                    make_box_element(fx, fy, 0.0, tx, ty, 2.5, "#frame", faces={"south": {"texture": "#front"}}),
                ],
            })
            for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                key = f"facing={facing},part={part},style={style}"
                entry = {"model": f"{NS}{mname}"}
                if y_rot:
                    entry["y"] = y_rot
                bs_variants[key] = entry

    write_json(BLOCKSTATES / "station_grid_board.json", {"variants": bs_variants})
    flat_item_and_loot("station_grid_board", model_parent=f"{NS}station_grid_board_s0_single")


def build_monitor_wall():
    sz = 64
    n = fbm_noise(3114, sz)

    rack = np.full((sz, sz, 4), [48, 52, 58, 255], dtype=np.float32) + (n * 5.0)[..., None]
    rack[..., 3] = 255.0
    rack_img = Image.fromarray(np.clip(rack, 0, 255).astype("uint8"), "RGBA")
    rd = ImageDraw.Draw(rack_img)
    rd.rectangle([2, 2, 61, 61], outline=(78, 84, 90, 255), width=2)
    save_tex("station_monitor_rack", rack_img, height_to_normal(n * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 110.0), metal=175, porosity=10))

    bs_variants = {}
    for style in (0, 1, 2):
        em = np.zeros((sz, sz), dtype=np.float32)
        scr = Image.new("RGBA", (sz, sz), (42, 46, 52, 255))
        sd = ImageDraw.Draw(scr)
        sd.rectangle([2, 2, 61, 61], fill=(18, 24, 24, 255), outline=(88, 94, 100, 255), width=3)
        if style == 0:
            for sy in range(8, 56, 4):
                sd.line([(7, sy), (56, sy)], fill=(38, 128, 78, 255), width=1)
            sd.line([(8, 36), (18, 26), (28, 40), (38, 22), (48, 34), (55, 28)], fill=(124, 246, 168, 255), width=2)
            em[6:57, 6:57] = 175
        elif style == 1:
            for sy in range(8, 56, 4):
                sd.line([(7, sy), (56, sy)], fill=(148, 42, 32, 255), width=1)
            sd.rectangle([16, 18, 48, 44], outline=(248, 182, 58, 255), width=2)
            draw_pixel_text(sd, 20, 26, "ERR", (255, 86, 62, 255), scale=2)
            em[6:57, 6:57] = 220
        else:
            sd.line([(12, 14), (44, 48)], fill=(58, 62, 66, 255), width=1)
            sd.rectangle([50, 52, 54, 55], fill=(138, 38, 38, 255))
            em[52:56, 50:55] = 95

        scr = blend_wear(scr, n, 4.0)
        tex_name = f"station_monitor_screen_s{style}"
        save_tex(tex_name, scr, height_to_normal(n * 0.06, 1.2),
                 make_spec(sz, np.full((sz, sz), 215.0), metal=15, porosity=0, emissive=em))

        mname = f"station_monitor_wall_s{style}"
        write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}station_monitor_rack",
                "rack": f"{NS}station_monitor_rack",
                "scr": f"{NS}{tex_name}",
            },
            "elements": [
                make_box_element(1.0, 1.0, 0.0, 15.0, 15.0, 5.5, "#rack"),
                make_box_element(2.0, 8.5, 5.5, 7.5, 14.0, 7.0, "#rack", faces={"south": {"texture": "#scr"}}),
                make_box_element(8.5, 8.5, 5.5, 14.0, 14.0, 7.0, "#rack", faces={"south": {"texture": "#scr"}}),
                make_box_element(2.0, 2.0, 5.5, 7.5, 7.5, 7.0, "#rack", faces={"south": {"texture": "#scr"}}),
                make_box_element(8.5, 2.0, 5.5, 14.0, 7.5, 7.0, "#rack", faces={"south": {"texture": "#scr"}}),
            ],
        })
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            bs_variants[f"facing={facing},style={style}"] = entry

    write_json(BLOCKSTATES / "station_monitor_wall.json", {"variants": bs_variants})
    flat_item_and_loot("station_monitor_wall", model_parent=f"{NS}station_monitor_wall_s0")


def build_emergency_phone():
    sz = 64
    n = fbm_noise(3116, sz)
    em = np.zeros((sz, sz), dtype=np.float32)

    box = Image.new("RGBA", (sz, sz), (196, 142, 28, 255))
    bd = ImageDraw.Draw(box)
    bd.rectangle([2, 2, 61, 61], outline=(112, 78, 18, 255), width=3)
    bd.rectangle([10, 10, 53, 53], fill=(168, 44, 34, 255), outline=(44, 46, 50, 255), width=2)
    draw_pixel_text(bd, 16, 15, "SOS", (245, 236, 210, 255), scale=2)
    bd.rectangle([20, 38, 43, 46], fill=(32, 34, 38, 255))
    box = blend_wear(box, n, 6.0)
    save_tex("station_emergency_phone", box, height_to_normal(n * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 110.0), metal=125, porosity=12))

    handset = Image.new("RGBA", (sz, sz), (28, 30, 34, 255))
    hd = ImageDraw.Draw(handset)
    hd.rectangle([8, 8, 55, 20], fill=(42, 46, 52, 255))
    hd.rectangle([8, 44, 55, 56], fill=(42, 46, 52, 255))
    save_tex("station_emergency_handset", handset, height_to_normal(n * 0.1, 1.5),
             make_spec(sz, np.full((sz, sz), 96.0), metal=25, porosity=15))

    beacon = Image.new("RGBA", (sz, sz), (242, 74, 44, 255))
    em[:, :] = 215
    save_tex("station_emergency_beacon", beacon, height_to_normal(n * 0.08, 1.2),
             make_spec(sz, np.full((sz, sz), 210.0), metal=10, porosity=0, emissive=em))

    write_json(MODELS / "station_emergency_phone.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_emergency_phone",
            "box": f"{NS}station_emergency_phone",
            "hand": f"{NS}station_emergency_handset",
            "beacon": f"{NS}station_emergency_beacon",
        },
        "elements": [
            make_box_element(4.0, 3.0, 0.0, 12.0, 14.0, 3.8, "#box"),
            make_box_element(5.5, 5.0, 3.8, 8.2, 12.0, 4.8, "#hand"),
            make_box_element(6.5, 14.0, 1.0, 9.5, 15.5, 3.4, "#beacon"),
        ],
    })
    write_json(BLOCKSTATES / "station_emergency_phone.json",
               {"variants": facing_variants_south_base(f"{NS}station_emergency_phone")})
    flat_item_and_loot("station_emergency_phone")


# ---------------------------------------------------------------------------
# 3. Transformer Bay Props (64x64)
# ---------------------------------------------------------------------------
def build_transformer_core():
    sz = 64
    n = fbm_noise(3120, sz)

    # Heavy olive-grey painted steel oil tank
    tank = np.full((sz, sz, 4), [96, 108, 100, 255], dtype=np.float32) + (n * 7.0)[..., None]
    tank[..., 3] = 255.0
    t_img = Image.fromarray(np.clip(tank, 0, 255).astype("uint8"), "RGBA")
    td = ImageDraw.Draw(t_img)
    td.rectangle([0, 0, 63, 4], fill=(118, 130, 122, 255))
    td.rectangle([0, 58, 63, 63], fill=(66, 74, 70, 255))
    for rx in (6, 56):
        for ry in range(8, 56, 12):
            td.ellipse([rx - 1, ry - 1, rx + 2, ry + 2], fill=(146, 152, 154, 255))
    save_tex("station_transformer_tank", t_img, height_to_normal(n * 0.16, 2.0),
             make_spec(sz, np.full((sz, sz), 102.0), metal=168, porosity=14))

    # Front panel with HV nameplate & oil sight gauge + pilot indicator LED
    front = t_img.copy()
    fd = ImageDraw.Draw(front)
    em_tf = np.zeros((sz, sz), dtype=np.float32)
    fd.rectangle([14, 16, 49, 32], fill=(214, 168, 36, 255), outline=(34, 34, 36, 255), width=2)
    draw_pixel_text(fd, 19, 19, "HV-3", (28, 28, 30, 255), scale=2)
    fd.rectangle([26, 38, 37, 54], fill=(32, 36, 40, 255), outline=(120, 126, 132, 255))
    fd.rectangle([29, 41, 34, 51], fill=(184, 132, 42, 255))
    fd.rectangle([42, 40, 47, 45], fill=(246, 164, 42, 255))
    em_tf[40:46, 42:48] = 185
    save_tex("station_transformer_front", front, height_to_normal(n * 0.16, 2.0),
             make_spec(sz, np.full((sz, sz), 112.0), metal=155, porosity=12, emissive=em_tf))

    # Cooling radiator fins
    fins = Image.new("RGBA", (sz, sz), (56, 64, 60, 255))
    fnd = ImageDraw.Draw(fins)
    fh = n * 0.08
    for x in range(0, 64, 6):
        fnd.rectangle([x, 0, x + 2, 63], fill=(88, 96, 92, 255))
        fnd.rectangle([x + 3, 0, x + 5, 63], fill=(34, 38, 36, 255))
        fh[:, x:x + 3] += 0.35
        fh[:, x + 3:x + 6] -= 0.35
    fins = blend_wear(fins, n, 5.0)
    save_tex("station_transformer_fins", fins, height_to_normal(fh, 2.6),
             make_spec(sz, np.full((sz, sz), 118.0), metal=185, porosity=10))

    write_json(MODELS / "station_transformer_core_lower.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_transformer_tank",
            "tank": f"{NS}station_transformer_tank",
            "front": f"{NS}station_transformer_front",
            "fins": f"{NS}station_transformer_fins",
        },
        "elements": [
            make_box_element(1.5, 0.0, 1.5, 14.5, 16.0, 14.5, "#tank", faces={"south": {"texture": "#front"}}),
            make_box_element(0.5, 2.0, 3.0, 1.5, 14.0, 13.0, "#fins"),
            make_box_element(14.5, 2.0, 3.0, 15.5, 14.0, 13.0, "#fins"),
        ],
    })
    write_json(MODELS / "station_transformer_core_upper.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_transformer_tank",
            "tank": f"{NS}station_transformer_tank",
            "fins": f"{NS}station_transformer_fins",
        },
        "elements": [
            make_box_element(1.5, 0.0, 1.5, 14.5, 12.0, 14.5, "#tank"),
            make_box_element(0.5, 1.0, 3.0, 1.5, 10.0, 13.0, "#fins"),
            make_box_element(14.5, 1.0, 3.0, 15.5, 10.0, 13.0, "#fins"),
            make_box_element(3.0, 12.0, 4.0, 13.0, 16.0, 12.0, "#tank"),
        ],
    })

    bs_variants = {}
    for upper in ("false", "true"):
        mname = "station_transformer_core_upper" if upper == "true" else "station_transformer_core_lower"
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            bs_variants[f"facing={facing},upper={upper}"] = entry
    write_json(BLOCKSTATES / "station_transformer_core.json", {"variants": bs_variants})
    flat_item_and_loot("station_transformer_core", model_parent=f"{NS}station_transformer_core_lower")


def build_hv_bushing_and_busbar():
    sz = 64
    n = fbm_noise(3124, sz)

    # Ceramic insulator sheds (glazed brown porcelain vs arc-damaged cracked)
    for damaged in (False, True):
        em = np.zeros((sz, sz), dtype=np.float32)
        base_col = [98, 56, 40, 255] if not damaged else [58, 42, 38, 255]
        cer = np.full((sz, sz, 4), base_col, dtype=np.float32) + (n * 6.0)[..., None]
        cer[..., 3] = 255.0
        c_img = Image.fromarray(np.clip(cer, 0, 255).astype("uint8"), "RGBA")
        cd = ImageDraw.Draw(c_img)
        for y in range(4, 60, 12):
            cd.rectangle([0, y, 63, y + 3], fill=(132, 78, 54, 255) if not damaged else (76, 54, 48, 255))
        if damaged:
            cd.line([(10, 12), (38, 38), (52, 56)], fill=(22, 22, 24, 255), width=3)
            cd.rectangle([28, 24, 38, 34], fill=(246, 152, 54, 255))
            em[24:35, 28:39] = 220
        tex_name = "station_hv_bushing_damaged" if damaged else "station_hv_bushing"
        save_tex(tex_name, c_img, height_to_normal(n * 0.14, 1.8),
                 make_spec(sz, np.full((sz, sz), 165.0 if not damaged else 95.0), metal=12, porosity=4, emissive=em))

    # Brushed copper busbar & terminal cap texture
    cop = np.full((sz, sz, 4), [184, 108, 66, 255], dtype=np.float32) + (n * 7.0)[..., None]
    cop[..., 3] = 255.0
    cop_img = Image.fromarray(np.clip(cop, 0, 255).astype("uint8"), "RGBA")
    save_tex("station_copper_busbar", cop_img, height_to_normal(n * 0.12, 1.6),
             make_spec(sz, np.full((sz, sz), 192.0), metal=240, porosity=4))

    for damaged, suffix in ((False, ""), (True, "_damaged")):
        t_cer = f"{NS}station_hv_bushing{suffix}"
        write_json(MODELS / f"station_hv_bushing{suffix}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": t_cer,
                "cer": t_cer,
                "cop": f"{NS}station_copper_busbar",
            },
            "elements": [
                make_box_element(4.0, 0.0, 4.0, 12.0, 2.5, 12.0, "#cop"),
                make_box_element(5.0, 2.5, 5.0, 11.0, 5.5, 11.0, "#cer"),
                make_box_element(4.2, 5.5, 4.2, 11.8, 7.0, 11.8, "#cer"),
                make_box_element(5.0, 7.0, 5.0, 11.0, 10.0, 11.0, "#cer"),
                make_box_element(4.2, 10.0, 4.2, 11.8, 11.5, 11.8, "#cer"),
                make_box_element(5.5, 11.5, 5.5, 10.5, 14.0, 10.5, "#cer"),
                make_box_element(6.5, 14.0, 6.5, 9.5, 16.0, 9.5, "#cop"),
            ],
        })

    write_json(BLOCKSTATES / "station_hv_bushing.json", {
        "variants": {
            "damaged=false": {"model": f"{NS}station_hv_bushing"},
            "damaged=true": {"model": f"{NS}station_hv_bushing_damaged"},
        }
    })
    flat_item_and_loot("station_hv_bushing")

    # Copper Busbar (AxisBlock: axis=x -> y=0, axis=z -> y=90)
    write_json(MODELS / "station_copper_busbar.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_copper_busbar",
            "cop": f"{NS}station_copper_busbar",
            "cer": f"{NS}station_hv_bushing",
        },
        "elements": [
            make_box_element(0.0, 11.0, 2.5, 16.0, 13.5, 4.5, "#cop"),
            make_box_element(0.0, 11.0, 7.0, 16.0, 13.5, 9.0, "#cop"),
            make_box_element(0.0, 11.0, 11.5, 16.0, 13.5, 13.5, "#cop"),
            make_box_element(6.5, 13.5, 1.5, 9.5, 16.0, 14.5, "#cer"),
        ],
    })
    write_json(BLOCKSTATES / "station_copper_busbar.json", {
        "variants": {
            "axis=x": {"model": f"{NS}station_copper_busbar"},
            "axis=z": {"model": f"{NS}station_copper_busbar", "y": 90},
        }
    })
    flat_item_and_loot("station_copper_busbar")


def build_hv_fence():
    sz = 64
    n = fbm_noise(3128, sz)

    # Yellow/black hazard safety fence post
    post = Image.new("RGBA", (sz, sz), (212, 164, 34, 255))
    pd = ImageDraw.Draw(post)
    for y in range(0, 64, 16):
        pd.rectangle([0, y, 63, y + 7], fill=(32, 34, 36, 255))
    post = blend_wear(post, n, 6.0)
    save_tex("station_hv_fence_post", post, height_to_normal(n * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 115.0), metal=165, porosity=12))

    # Translucent / open wire mesh texture for fence panel
    mesh = Image.new("RGBA", (sz, sz), (0, 0, 0, 0))
    md = ImageDraw.Draw(mesh)
    md.rectangle([0, 0, 63, 4], fill=(212, 164, 34, 255))
    md.rectangle([0, 58, 63, 63], fill=(212, 164, 34, 255))
    for i in range(-64, 128, 8):
        md.line([(i, 5), (i + 54, 58)], fill=(68, 72, 76, 255), width=1)
        md.line([(i + 54, 5), (i, 58)], fill=(68, 72, 76, 255), width=1)
    save_tex("station_hv_fence_mesh", mesh, height_to_normal(n * 0.10, 1.5),
             make_spec(sz, np.full((sz, sz), 125.0), metal=185, porosity=6))

    write_json(MODELS / "station_hv_fence_post.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_hv_fence_post",
            "post": f"{NS}station_hv_fence_post",
        },
        "elements": [make_box_element(6.5, 0.0, 6.5, 9.5, 16.0, 9.5, "#post")],
    })
    write_json(MODELS / "station_hv_fence_side.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_hv_fence_post",
            "post": f"{NS}station_hv_fence_post",
            "mesh": f"{NS}station_hv_fence_mesh",
        },
        "elements": [
            make_box_element(7.0, 13.5, 0.0, 9.0, 15.5, 6.5, "#post"),
            make_box_element(7.0, 0.5, 0.0, 9.0, 2.5, 6.5, "#post"),
            make_box_element(7.6, 2.5, 0.0, 8.4, 13.5, 6.5, "#mesh"),
        ],
    })
    write_json(MODELS / "station_hv_fence_item.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_hv_fence_post",
            "post": f"{NS}station_hv_fence_post",
            "mesh": f"{NS}station_hv_fence_mesh",
        },
        "elements": [
            make_box_element(6.5, 0.0, 6.5, 9.5, 16.0, 9.5, "#post"),
            make_box_element(0.0, 13.5, 7.0, 16.0, 15.5, 9.0, "#post"),
            make_box_element(0.0, 0.5, 7.0, 16.0, 2.5, 9.0, "#post"),
            make_box_element(0.0, 2.5, 7.6, 16.0, 13.5, 8.4, "#mesh"),
        ],
    })
    write_json(BLOCKSTATES / "station_hv_fence.json", {
        "multipart": [
            {"apply": {"model": f"{NS}station_hv_fence_post"}},
            {"when": {"north": "true"}, "apply": {"model": f"{NS}station_hv_fence_side"}},
            {"when": {"east": "true"}, "apply": {"model": f"{NS}station_hv_fence_side", "y": 90}},
            {"when": {"south": "true"}, "apply": {"model": f"{NS}station_hv_fence_side", "y": 180}},
            {"when": {"west": "true"}, "apply": {"model": f"{NS}station_hv_fence_side", "y": 270}},
        ]
    })
    flat_item_and_loot("station_hv_fence", model_parent=f"{NS}station_hv_fence_item")


# ---------------------------------------------------------------------------
# 4. Pump Room Props + Industrial Room Signs (64x64)
# ---------------------------------------------------------------------------
def build_pump_room_props():
    sz = 64
    n = fbm_noise(3130, sz)

    # Cast-iron teal industrial pump casing
    pump = np.full((sz, sz, 4), [62, 124, 132, 255], dtype=np.float32) + (n * 7.0)[..., None]
    pump[..., 3] = 255.0
    p_img = Image.fromarray(np.clip(pump, 0, 255).astype("uint8"), "RGBA")
    pd = ImageDraw.Draw(p_img)
    for y in range(4, 60, 8):
        pd.line([(0, y), (63, y)], fill=(40, 86, 92, 255), width=2)
    em_pump = np.zeros((sz, sz), dtype=np.float32)
    pd.rectangle([28, 12, 34, 18], fill=(64, 224, 132, 255))
    em_pump[12:19, 28:35] = 165
    save_tex("station_centrifugal_pump", p_img, height_to_normal(n * 0.16, 2.0),
             make_spec(sz, np.full((sz, sz), 118.0), metal=175, porosity=12, emissive=em_pump))

    skid = np.full((sz, sz, 4), [64, 70, 76, 255], dtype=np.float32) + (n * 5.0)[..., None]
    skid[..., 3] = 255.0
    save_tex("station_pump_skid", Image.fromarray(np.clip(skid, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n * 0.14, 1.8), make_spec(sz, np.full((sz, sz), 96.0), metal=185, porosity=14))

    for shape in ("single", "left", "mid", "right"):
        x0 = 1.0 if shape in ("single", "left") else 0.0
        x1 = 15.0 if shape in ("single", "right") else 16.0
        elems = [make_box_element(x0, 0.0, 2.0, x1, 2.5, 14.0, "#skid")]
        if shape == "single":
            elems.append(make_box_element(1.5, 2.5, 3.5, 8.5, 11.0, 12.5, "#pump"))
            elems.append(make_box_element(8.5, 2.5, 3.0, 14.5, 13.0, 13.0, "#pump"))
            elems.append(make_box_element(9.5, 13.0, 5.0, 13.5, 16.0, 11.0, "#skid"))
        elif shape == "left":
            elems.append(make_box_element(1.0, 2.5, 3.5, 16.0, 11.5, 12.5, "#pump"))
        elif shape == "mid":
            elems.append(make_box_element(0.0, 4.5, 5.5, 16.0, 9.5, 10.5, "#skid"))
        else:
            elems.append(make_box_element(0.0, 2.5, 3.0, 13.5, 13.0, 13.0, "#pump"))
            elems.append(make_box_element(4.0, 13.0, 5.0, 10.0, 16.0, 11.0, "#skid"))
        mname = f"station_centrifugal_pump_{shape}"
        write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}station_centrifugal_pump",
                "pump": f"{NS}station_centrifugal_pump",
                "skid": f"{NS}station_pump_skid",
            },
            "elements": elems,
        })

    pump_variants = {}
    for shape in ("single", "left", "mid", "right"):
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}station_centrifugal_pump_{shape}"}
            if y_rot:
                entry["y"] = y_rot
            pump_variants[f"facing={facing},shape={shape}"] = entry
    write_json(BLOCKSTATES / "station_centrifugal_pump.json", {"variants": pump_variants})
    flat_item_and_loot("station_centrifugal_pump", model_parent=f"{NS}station_centrifugal_pump_single")

    # Brass rim + 3 Pressure Gauge dials
    brass = np.full((sz, sz, 4), [182, 146, 72, 255], dtype=np.float32) + (n * 6.0)[..., None]
    brass[..., 3] = 255.0
    save_tex("station_gauge_brass", Image.fromarray(np.clip(brass, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n * 0.12, 1.5), make_spec(sz, np.full((sz, sz), 198.0), metal=230, porosity=4))

    gauge_variants = {}
    for style in (0, 1, 2):
        em = np.zeros((sz, sz), dtype=np.float32)
        dial = Image.new("RGBA", (sz, sz), (178, 142, 68, 255))
        dd = ImageDraw.Draw(dial)
        dd.ellipse([5, 5, 58, 58], fill=(228, 224, 212, 255), outline=(54, 46, 32, 255), width=3)
        dd.arc([12, 12, 51, 51], start=140, end=270, fill=(44, 152, 74, 255), width=4)
        dd.arc([12, 12, 51, 51], start=270, end=40, fill=(214, 52, 42, 255), width=4)
        if style == 0:
            dd.line([(32, 32), (24, 16)], fill=(28, 30, 32, 255), width=3)
            em[28:36, 28:36] = 135
        elif style == 1:
            dd.line([(32, 32), (48, 22)], fill=(196, 32, 28, 255), width=3)
            em[18:36, 30:50] = 175
        else:
            dd.line([(32, 32), (16, 44)], fill=(48, 48, 50, 255), width=2)
            dd.line([(14, 16), (44, 48)], fill=(96, 96, 98, 255), width=1)
        dd.ellipse([28, 28, 35, 35], fill=(42, 44, 48, 255))
        dial = blend_wear(dial, n, 3.0)
        tex_name = f"station_pressure_gauge_s{style}"
        save_tex(tex_name, dial, height_to_normal(n * 0.08, 1.4),
                 make_spec(sz, np.full((sz, sz), 185.0), metal=25, porosity=4, emissive=em))

        mname = f"station_pressure_gauge_s{style}"
        write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}station_gauge_brass",
                "brass": f"{NS}station_gauge_brass",
                "dial": f"{NS}{tex_name}",
            },
            "elements": [
                make_box_element(7.0, 0.0, 1.0, 9.0, 4.5, 3.0, "#brass"),
                make_box_element(4.5, 4.5, 0.0, 11.5, 11.5, 3.8, "#brass", faces={"south": {"texture": "#dial"}}),
            ],
        })
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            gauge_variants[f"facing={facing},style={style}"] = entry

    write_json(BLOCKSTATES / "station_pressure_gauge.json", {"variants": gauge_variants})
    flat_item_and_loot("station_pressure_gauge", model_parent=f"{NS}station_pressure_gauge_s0")

    # Red industrial handwheel gate valve (open=false vs open=true)
    red = np.full((sz, sz, 4), [182, 36, 32, 255], dtype=np.float32) + (n * 6.0)[..., None]
    red[..., 3] = 255.0
    save_tex("station_red_valve", Image.fromarray(np.clip(red, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n * 0.14, 1.8), make_spec(sz, np.full((sz, sz), 125.0), metal=145, porosity=10))

    write_json(MODELS / "station_red_valve_closed.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_red_valve",
            "red": f"{NS}station_red_valve",
            "stem": f"{NS}station_pump_skid",
        },
        "elements": [
            make_box_element(6.5, 6.5, 0.0, 9.5, 9.5, 4.5, "#stem"),
            make_box_element(3.0, 11.5, 4.5, 13.0, 13.0, 6.0, "#red"),
            make_box_element(3.0, 3.0, 4.5, 13.0, 4.5, 6.0, "#red"),
            make_box_element(3.0, 4.5, 4.5, 4.5, 11.5, 6.0, "#red"),
            make_box_element(11.5, 4.5, 4.5, 13.0, 11.5, 6.0, "#red"),
            make_box_element(4.5, 7.2, 4.6, 11.5, 8.8, 5.8, "#red"),
            make_box_element(7.2, 4.5, 4.6, 8.8, 11.5, 5.8, "#red"),
        ],
    })
    write_json(MODELS / "station_red_valve_open.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}station_red_valve",
            "red": f"{NS}station_red_valve",
            "stem": f"{NS}station_pump_skid",
        },
        "elements": [
            make_box_element(6.5, 6.5, 0.0, 9.5, 9.5, 5.2, "#stem"),
            make_box_element(3.0, 11.5, 4.8, 13.0, 13.0, 6.0, "#red"),
            make_box_element(3.0, 3.0, 4.8, 13.0, 4.5, 6.0, "#red"),
            make_box_element(3.0, 4.5, 4.8, 4.5, 11.5, 6.0, "#red"),
            make_box_element(11.5, 4.5, 4.8, 13.0, 11.5, 6.0, "#red"),
            make_box_element(4.5, 4.5, 4.9, 6.2, 6.2, 5.9, "#red"),
            make_box_element(9.8, 9.8, 4.9, 11.5, 11.5, 5.9, "#red"),
            make_box_element(9.8, 4.5, 4.9, 11.5, 6.2, 5.9, "#red"),
            make_box_element(4.5, 9.8, 4.9, 6.2, 11.5, 5.9, "#red"),
            make_box_element(6.8, 6.8, 4.9, 9.2, 9.2, 6.0, "#stem"),
        ],
    })
    valve_variants = {}
    for open_flag, mname in (("false", "station_red_valve_closed"), ("true", "station_red_valve_open")):
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            valve_variants[f"facing={facing},open={open_flag}"] = entry
    write_json(BLOCKSTATES / "station_red_valve.json", {"variants": valve_variants})
    flat_item_and_loot("station_red_valve", model_parent=f"{NS}station_red_valve_closed")


def build_room_signs():
    sz = 64
    n = fbm_noise(3140, sz)

    plate = np.full((sz, sz, 4), [42, 46, 52, 255], dtype=np.float32) + (n * 5.0)[..., None]
    plate[..., 3] = 255.0
    save_tex("station_room_sign_back", Image.fromarray(np.clip(plate, 0, 255).astype("uint8"), "RGBA"),
             height_to_normal(n * 0.12, 1.5), make_spec(sz, np.full((sz, sz), 110.0), metal=170, porosity=10))

    signs = [
        ("control", (36, 98, 128), "CTRL", "DISPATCH"),
        ("hv", (204, 154, 28), "HV", "TRANSFMR"),
        ("pump", (38, 124, 96), "PUMP", "COOLING"),
        ("gen", (184, 78, 36), "GEN", "TURBINE"),
        ("boiler", (166, 54, 42), "BOIL", "STEAM"),
        ("assembly", (82, 108, 134), "ASSY", "CONVEYOR"),
    ]
    bs_variants = {}
    for kind, accent, top_txt, bot_txt in signs:
        em = np.zeros((sz, sz), dtype=np.float32)
        img = Image.new("RGBA", (sz, sz), (28, 32, 36, 255))
        d = ImageDraw.Draw(img)
        d.rectangle([1, 12, 62, 51], fill=(32, 36, 40, 255), outline=(146, 152, 158, 255), width=2)
        d.rectangle([3, 14, 60, 24], fill=accent + (255,))
        draw_pixel_text(d, 6, 17, top_txt, (242, 244, 246, 255), scale=1, emissive_arr=em, emit_val=155)
        draw_pixel_text(d, 6, 30, bot_txt, (232, 236, 238, 255), scale=1, emissive_arr=em, emit_val=170)
        # Rivet dots
        for rx in (5, 58):
            for ry in (15, 48):
                d.point((rx, ry), fill=(182, 188, 194, 255))
        img = blend_wear(img, n, 3.5)
        tex_name = f"station_room_sign_{kind}"
        save_tex(tex_name, img, height_to_normal(n * 0.10, 1.5),
                 make_spec(sz, np.full((sz, sz), 148.0), metal=125, porosity=6, emissive=em))

        mname = f"station_room_sign_{kind}"
        write_json(MODELS / f"{mname}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}{tex_name}",
                "back": f"{NS}station_room_sign_back",
                "front": f"{NS}{tex_name}",
            },
            "elements": [
                make_box_element(1.5, 5.0, 0.0, 14.5, 11.0, 1.0, "#back", faces={"south": {"texture": "#front", "uv": [0, 3, 16, 13]}}),
            ],
        })
        for facing, y_rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            entry = {"model": f"{NS}{mname}"}
            if y_rot:
                entry["y"] = y_rot
            bs_variants[f"facing={facing},kind={kind}"] = entry

    write_json(BLOCKSTATES / "station_room_sign.json", {"variants": bs_variants})
    flat_item_and_loot("station_room_sign", model_parent=f"{NS}station_room_sign_control")


def main():
    build_surfaces()
    build_control_desk()
    build_grid_board()
    build_monitor_wall()
    build_emergency_phone()
    build_transformer_core()
    build_hv_bushing_and_busbar()
    build_hv_fence()
    build_pump_room_props()
    build_room_signs()
    print("Generated Level 3 Phase 1 textures, labPBR maps, models, blockstates, items, and base loot tables.")


if __name__ == "__main__":
    main()
