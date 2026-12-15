"""Generates Phase 3 corridor utility_room_sign variants (STOR-01..03, ELEC-01..03, CORN-01..03)
with base + realistic labPBR textures, and updates blockstates/utility_room_sign.json for all 9 rooms.

NEVER runs or touches tools/make_level2.py.

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level2_utility_phase3.py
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
REALISTIC_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level2"
TEXTURES = ASSETS / "textures/block/level2"
MODELS = ASSETS / "models/block/level2"
BLOCKSTATES = ASSETS / "blockstates"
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


def make_spec(size: int, smooth, metal=12, porosity=18, emissive=0) -> Image.Image:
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


FONT_3X5 = {
    "C": ["011", "100", "100", "100", "011"],
    "E": ["111", "100", "110", "100", "111"],
    "L": ["100", "100", "100", "100", "111"],
    "N": ["101", "111", "111", "111", "101"],
    "O": ["010", "101", "101", "101", "010"],
    "R": ["110", "101", "110", "101", "101"],
    "S": ["011", "100", "010", "001", "110"],
    "T": ["111", "010", "010", "010", "010"],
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


def main():
    sz = 64
    phase3_specs = [
        ("stor", 0, "STOR-01", (128, 92, 52), (232, 198, 134)),
        ("stor", 1, "STOR-02", (156, 118, 34), (242, 206, 98)),
        ("stor", 2, "STOR-03", (88, 76, 62), (178, 152, 116)),
        ("elec", 0, "ELEC-01", (48, 108, 136), (132, 218, 240)),
        ("elec", 1, "ELEC-02", (168, 128, 38), (244, 212, 108)),
        ("elec", 2, "ELEC-03", (98, 48, 48), (218, 86, 74)),
        ("corn", 0, "CORN-01", (56, 118, 92), (144, 224, 178)),
        ("corn", 1, "CORN-02", (112, 104, 52), (226, 208, 124)),
        ("corn", 2, "CORN-03", (72, 82, 88), (156, 182, 194)),
    ]

    for kind, code, label, band_col, led_col in phase3_specs:
        tex_name = f"utility_room_sign_{kind}_{code}"
        n_s = fbm_noise(2510 + code * 7 + len(kind), sz)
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
            "elements": [{
                "from": [1.5, 5, 14.8],
                "to": [14.5, 11.5, 16],
                "faces": {
                    "north": {"texture": "#front", "uv": [0, 3.5, 16, 12.5]},
                    "south": {"texture": "#back"},
                    "east": {"texture": "#back"},
                    "west": {"texture": "#back"},
                    "up": {"texture": "#back"},
                    "down": {"texture": "#back"},
                }
            }]
        })

    # Rewrite blockstates/utility_room_sign.json containing ALL 9 room kinds (Phase 1 + 2 + 3)
    variants = {}
    for kind in ("pump", "valve", "wtp", "shop", "crew", "steam", "stor", "elec", "corn"):
        for code in range(3):
            model_name = f"utility_room_sign_{kind}_{code}"
            for dir_name, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": f"{NS}{model_name}"}
                if rot:
                    entry["y"] = rot
                variants[f"code={code},facing={dir_name},kind={kind}"] = entry
    write_json(BLOCKSTATES / "utility_room_sign.json", {"variants": variants})
    print("Generated Level 2 Phase 3 utility_room_sign variants (all 9 rooms).")


if __name__ == "__main__":
    main()
