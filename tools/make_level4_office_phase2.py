"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 4 Phase 2 realistic office spaces (breakroom, reception lobby, and archive/copy room).

Run with miniconda3 python:
    & "$env:USERPROFILE/miniconda3/python.exe" tools/make_level4_office_phase2.py

Follows docs/6-畫面規範/風格規範.md:
- 128x128 for full-block architectural surfaces (office_lobby_tile, office_linoleum_floor, office_wood_slat_wall)
- 64x64 for all furniture, appliances, signage, and archive fixtures
- All model box coordinates kept strictly within [0.0 .. 16.0] to prevent baking UV errors.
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
REALISTIC_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level4"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
TEXTURES = ASSETS / "textures/block/level4"
MODELS = ASSETS / "models/block/level4"
ITEM_MODELS = ASSETS / "models/item"
ITEMS_DEF = ASSETS / "items"
BLOCKSTATES = ASSETS / "blockstates"
LOOT = DATA / "loot_table/blocks"
NS = "noclip_backrooms:block/level4/"


def write_json(path: Path, obj: dict):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def fbm_noise(seed: int, size: int) -> np.ndarray:
    rng = np.random.default_rng(seed)
    fine = rng.normal(0.0, 1.0, (size, size)).astype(np.float32)
    mid_img = Image.fromarray(
        np.clip(rng.normal(0.5, 0.28, (max(4, size // 4), max(4, size // 4))) * 255, 0, 255).astype("uint8"), "L"
    )
    mid = np.asarray(
        mid_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(1.2)),
        dtype=np.float32,
    ) / 127.5 - 1.0
    coarse_img = Image.fromarray(
        np.clip(rng.normal(0.5, 0.30, (max(2, size // 8), max(2, size // 8))) * 255, 0, 255).astype("uint8"), "L"
    )
    coarse = np.asarray(
        coarse_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(2.4)),
        dtype=np.float32,
    ) / 127.5 - 1.0
    combined = fine * 0.28 + mid * 0.44 + coarse * 0.28
    peak = max(1e-4, float(np.max(np.abs(combined))))
    return combined / peak


def height_to_normal(height: np.ndarray, strength: float = 2.8, ao: np.ndarray | None = None) -> Image.Image:
    h = height.astype(np.float32)
    dx = np.roll(h, -1, axis=1) - np.roll(h, 1, axis=1)
    dy = np.roll(h, -1, axis=0) - np.roll(h, 1, axis=0)
    r = np.clip(np.rint(128.0 - dx * (strength * 28.0)), 0, 255)
    g = np.clip(np.rint(128.0 - dy * (strength * 28.0)), 0, 255)
    b = np.full_like(h, 255.0) if ao is None else np.clip(np.rint(ao), 135, 255)
    a = np.clip(np.rint(128.0 + h * 52.0), 20, 255)
    return Image.fromarray(np.stack([r, g, b, a], axis=-1).astype("uint8"), "RGBA")


def make_spec(
    size: int,
    smooth: np.ndarray,
    metal: np.ndarray | int = 10,
    porosity: np.ndarray | int = 20,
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


def blend_wear(rgba: Image.Image, noise: np.ndarray, amt: float = 8.0) -> Image.Image:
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
        write_json( LOOT / f"{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}]
            }]
        })


def facing_variants(model_for_north: str) -> dict:
    return {
        "facing=north": {"model": model_for_north},
        "facing=east": {"model": model_for_north, "y": 90},
        "facing=south": {"model": model_for_north, "y": 180},
        "facing=west": {"model": model_for_north, "y": 270},
    }


def make_box_element(fx, fy, fz, tx, ty, tz, tex_all: str, faces: dict | None = None) -> dict:
    default_faces = {d: {"texture": tex_all} for d in ("north", "south", "east", "west", "up", "down")}
    if faces:
        for k, v in faces.items():
            if v is None:
                default_faces.pop(k, None)
            else:
                default_faces[k] = v
    return {"from": [fx, fy, fz], "to": [tx, ty, tz], "faces": default_faces}


def write_cube_block(name: str):
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"{NS}{name}"}
    })
    write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": f"{NS}{name}"}}})
    flat_item_and_loot(name)


# ---------------------------------------------------------------------------
# 1. Surface 128x128 textures: Lobby Tile, Linoleum Floor, Wood Slat Wall
# ---------------------------------------------------------------------------
def build_phase2_surfaces():
    sz = 128

    # Office Lobby Tile (polished large warm limestone terrazzo 2x2 tiles)
    noise = fbm_noise(4801, sz)
    rng = np.random.default_rng(4802)
    base = np.full((sz, sz, 4), [206, 204, 198, 255], dtype=np.float32)
    height = noise * 0.08
    smooth = np.full((sz, sz), 182.0, dtype=np.float32) + noise * 12.0
    ao = np.full((sz, sz), 255.0, dtype=np.float32)
    # Subtle terrazzo mineral flecks
    for _ in range(280):
        x, y = int(rng.integers(0, sz)), int(rng.integers(0, sz))
        r = int(rng.integers(1, 3))
        col = [165, 162, 156] if rng.random() < 0.6 else [224, 222, 216]
        y0, y1 = max(0, y - r), min(sz, y + r)
        x0, x1 = max(0, x - r), min(sz, x + r)
        base[y0:y1, x0:x1, :3] = col
    # Crisp 2x2 grout seams at 0 and 64
    for pos in (0, 64):
        base[pos:pos + 2, :, :3] = [148, 146, 140]
        base[:, pos:pos + 2, :3] = [148, 146, 140]
        height[pos:pos + 2, :] -= 0.75
        height[:, pos:pos + 2] -= 0.75
        smooth[pos:pos + 2, :] = 65.0
        smooth[:, pos:pos + 2] = 65.0
        ao[pos:pos + 2, :] = 185.0
        ao[:, pos:pos + 2] = 185.0
    lobby_img = blend_wear(Image.fromarray(np.clip(base, 0, 255).astype("uint8"), "RGBA"), noise, 6.0)
    save_tex("office_lobby_tile", lobby_img, height_to_normal(height, 1.9, ao), make_spec(sz, smooth, metal=8, porosity=10))
    write_cube_block("office_lobby_tile")

    # Office Linoleum Floor (4x4 speckled beige-cream VCT commercial tile)
    l_noise = fbm_noise(4803, sz)
    l_rng = np.random.default_rng(4804)
    l_base = np.full((sz, sz, 4), [212, 206, 188, 255], dtype=np.float32)
    l_height = l_noise * 0.09
    l_smooth = np.full((sz, sz), 132.0, dtype=np.float32) + l_noise * 14.0
    l_ao = np.full((sz, sz), 255.0, dtype=np.float32)
    for ty in range(4):
        for tx in range(4):
            shift = l_rng.uniform(-6.0, 6.0)
            y0, y1 = ty * 32, (ty + 1) * 32
            x0, x1 = tx * 32, (tx + 1) * 32
            l_base[y0:y1, x0:x1, :3] += shift
    for _ in range(420):
        x, y = int(l_rng.integers(0, sz)), int(l_rng.integers(0, sz))
        l_base[y:y + 1, x:x + 2, :3] = [180, 173, 156] if l_rng.random() < 0.65 else [228, 224, 210]
    for g in range(0, sz, 32):
        l_base[g:g + 1, :, :3] = [166, 160, 146]
        l_base[:, g:g + 1, :3] = [166, 160, 146]
        l_height[g:g + 1, :] -= 0.55
        l_height[:, g:g + 1] -= 0.55
        l_smooth[g:g + 1, :] = 62.0
        l_smooth[:, g:g + 1] = 62.0
        l_ao[g:g + 1, :] = 195.0
        l_ao[:, g:g + 1] = 195.0
    lino_img = blend_wear(Image.fromarray(np.clip(l_base, 0, 255).astype("uint8"), "RGBA"), l_noise, 5.5)
    save_tex("office_linoleum_floor", lino_img, height_to_normal(l_height, 1.7, l_ao), make_spec(sz, l_smooth, metal=4, porosity=18))
    write_cube_block("office_linoleum_floor")

    # Wood Slat Wall (vertical walnut architectural slats over dark acoustic backing felt)
    w_noise = fbm_noise(4805, sz)
    grain_x = np.sin(np.linspace(0, 14 * np.pi, sz))[None, :] * 0.5 + 0.5
    grain_y = fbm_noise(4806, sz)
    w_base = np.zeros((sz, sz, 4), dtype=np.float32)
    w_base[..., 3] = 255.0
    w_height = np.zeros((sz, sz), dtype=np.float32)
    w_smooth = np.zeros((sz, sz), dtype=np.float32)
    w_ao = np.full((sz, sz), 255.0, dtype=np.float32)
    for x in range(sz):
        mod = x % 8
        if mod < 6:
            # Walnut slat
            edge_shade = -10.0 if (mod == 0 or mod == 5) else 0.0
            w_base[:, x, 0] = 108.0 + edge_shade + w_noise[:, x] * 9.0 + grain_y[:, x] * 7.0
            w_base[:, x, 1] = 74.0 + edge_shade * 0.7 + w_noise[:, x] * 6.0 + grain_y[:, x] * 5.0
            w_base[:, x, 2] = 48.0 + edge_shade * 0.5 + w_noise[:, x] * 4.0
            w_height[:, x] = 0.65 + (0.08 if 1 <= mod <= 4 else -0.05) + grain_y[:, x] * 0.08
            w_smooth[:, x] = 106.0
        else:
            # Acoustic dark charcoal felt recess
            w_base[:, x, :3] = [34, 36, 40]
            w_height[:, x] = -0.8
            w_smooth[:, x] = 32.0
            w_ao[:, x] = 155.0
    # Horizontal baseboard strip at very bottom of wall (y=120..127)
    w_base[120:, :, :3] = [54, 56, 60]
    w_height[120:, :] = 0.4
    w_smooth[120:, :] = 78.0
    slat_img = Image.fromarray(np.clip(w_base, 0, 255).astype("uint8"), "RGBA")
    save_tex("office_wood_slat_wall", slat_img, height_to_normal(w_height, 3.2, w_ao), make_spec(sz, w_smooth, metal=6, porosity=32))
    write_cube_block("office_wood_slat_wall")


# ---------------------------------------------------------------------------
# 2. Breakroom furniture & appliances (64x64)
# ---------------------------------------------------------------------------
def build_breakroom_props():
    sz = 64
    n1 = fbm_noise(4810, sz)

    # Granite / quartz dark counter surface
    granite = Image.new("RGBA", (sz, sz), (62, 66, 72, 255))
    gr = np.asarray(granite, dtype=np.float32)
    rng = np.random.default_rng(4811)
    for _ in range(180):
        x, y = int(rng.integers(0, sz)), int(rng.integers(0, sz))
        gr[y, x, :3] = [94, 98, 106] if rng.random() < 0.6 else [38, 40, 44]
    granite = blend_wear(Image.fromarray(np.clip(gr, 0, 255).astype("uint8"), "RGBA"), n1, 5.0)
    save_tex("office_granite_counter", granite, height_to_normal(n1 * 0.12, 1.4),
             make_spec(sz, np.full((sz, sz), 192.0), metal=10, porosity=8))

    # Oak/walnut kitchen cabinet fronts
    cab = Image.new("RGBA", (sz, sz), (126, 90, 58, 255))
    cd = ImageDraw.Draw(cab)
    cd.rectangle([0, 0, 63, 4], fill=(96, 68, 44, 255))
    cd.rectangle([2, 8, 29, 58], outline=(84, 58, 36, 255), width=2)
    cd.rectangle([34, 8, 61, 58], outline=(84, 58, 36, 255), width=2)
    cd.rectangle([24, 22, 26, 36], fill=(198, 204, 210, 255))
    cd.rectangle([37, 22, 39, 36], fill=(198, 204, 210, 255))
    cab = blend_wear(cab, n1, 7.0)
    h_cab = n1 * 0.15
    h_cab[6:60, [2, 3, 28, 29, 34, 35, 60, 61]] -= 0.35
    save_tex("office_kitchen_cabinet", cab, height_to_normal(h_cab, 2.2),
             make_spec(sz, np.full((sz, sz), 92.0), metal=12, porosity=26))

    # Breakroom light birch laminate tabletop
    lam = Image.new("RGBA", (sz, sz), (218, 210, 194, 255))
    lam = blend_wear(lam, n1, 5.0)
    save_tex("office_breakroom_top", lam, height_to_normal(n1 * 0.08, 1.4),
             make_spec(sz, np.full((sz, sz), 146.0), metal=6, porosity=16))

    # Fridge brushed steel exterior & open interior
    fr_ext = Image.new("RGBA", (sz, sz), (192, 198, 204, 255))
    fd = ImageDraw.Draw(fr_ext)
    fd.rectangle([0, 0, 63, 63], outline=(146, 152, 160, 255), width=2)
    fd.line([(2, 24), (61, 24)], fill=(120, 126, 134, 255), width=2)
    fd.rectangle([50, 6, 54, 20], fill=(154, 162, 170, 255))
    fd.rectangle([50, 30, 54, 54], fill=(154, 162, 170, 255))
    fr_ext = blend_wear(fr_ext, n1, 6.0)
    save_tex("office_fridge_steel", fr_ext, height_to_normal(n1 * 0.12, 2.0),
             make_spec(sz, np.full((sz, sz), 165.0), metal=155, porosity=8))

    fr_open = Image.new("RGBA", (sz, sz), (226, 236, 242, 255))
    fod = ImageDraw.Draw(fr_open)
    fod.rectangle([0, 0, 63, 63], outline=(160, 168, 176, 255), width=4)
    for sy in (20, 36, 50):
        fod.rectangle([5, sy, 58, sy + 2], fill=(184, 208, 224, 255))
    # Almond bottles / old milk carton / foil lunch box on shelves
    fod.rectangle([10, 10, 16, 19], fill=(224, 212, 176, 255))
    fod.rectangle([20, 12, 26, 19], fill=(214, 196, 152, 255))
    fod.rectangle([12, 26, 24, 35], fill=(238, 242, 246, 255))
    fod.rectangle([38, 28, 48, 35], fill=(188, 196, 204, 255))
    fod.rectangle([16, 40, 28, 49], fill=(224, 194, 146, 255))
    save_tex("office_fridge_open", fr_open, height_to_normal(n1 * 0.08, 1.5),
             make_spec(sz, np.full((sz, sz), 175.0), metal=25, porosity=12, emissive=20))

    # Coffee maker front texture with red LED dot
    cm_tex = Image.new("RGBA", (sz, sz), (42, 46, 52, 255))
    cmd = ImageDraw.Draw(cm_tex)
    cmd.rectangle([8, 4, 55, 22], fill=(168, 174, 182, 255))
    cmd.rectangle([16, 28, 47, 56], fill=(56, 42, 34, 255))
    cmd.rectangle([22, 10, 25, 13], fill=(236, 62, 52, 255))
    cm_em = np.zeros((sz, sz), dtype=np.int32)
    cm_em[10:14, 22:26] = 220
    save_tex("office_coffee_body", cm_tex, height_to_normal(n1 * 0.14, 2.0),
             make_spec(sz, np.full((sz, sz), 135.0), metal=70, porosity=12, emissive=cm_em))

    # Kitchen counter models (single / left / mid / right)
    for part, overhang_l, overhang_r in (
        ("single", 0, 16), ("left", 0, 16), ("mid", 0, 16), ("right", 0, 16)
    ):
        els = [
            make_box_element(0, 0, 2.5, 16, 14, 16, "#cabinet"),
            make_box_element(overhang_l, 14, 1, overhang_r, 16, 16, "#granite"),
        ]
        write_json(MODELS / f"office_kitchen_counter_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_granite_counter",
                "cabinet": f"{NS}office_kitchen_cabinet",
                "granite": f"{NS}office_granite_counter",
            },
            "elements": els,
        })
    kc_vars = {}
    for shape in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_kitchen_counter_{shape}"}
            if rot is not None:
                e["y"] = rot
            kc_vars[f"facing={f_name},shape={shape}"] = e
    write_json(BLOCKSTATES / "office_kitchen_counter.json", {"variants": kc_vars})
    flat_item_and_loot("office_kitchen_counter", f"{NS}office_kitchen_counter_single")

    # Kitchen sink (dry + running, all vertices strictly inside [0..16])
    for running, m_name in ((False, "office_kitchen_sink"), (True, "office_kitchen_sink_running")):
        els = [
            make_box_element(0, 0, 2.5, 16, 14, 16, "#cabinet"),
            make_box_element(0, 14, 1, 16, 16, 3.2, "#granite"),
            make_box_element(0, 14, 12.8, 16, 16, 16, "#granite"),
            make_box_element(0, 14, 3.2, 2.4, 16, 12.8, "#granite"),
            make_box_element(13.6, 14, 3.2, 16, 16, 12.8, "#granite"),
            make_box_element(2.4, 11.4, 3.2, 13.6, 12.8, 12.8, "#chrome"),
            # Faucet neck + arched spout strictly <= 16.0
            make_box_element(7.3, 14.5, 13.2, 8.7, 16.0, 14.4, "#chrome"),
            make_box_element(7.4, 15.2, 10.0, 8.6, 16.0, 13.6, "#chrome"),
            make_box_element(5.4, 14.5, 13.4, 6.4, 15.4, 14.4, "#chrome"),
        ]
        if running:
            els.append(make_box_element(7.6, 12.8, 10.0, 8.4, 15.2, 10.8, "#water"))
            els.append(make_box_element(2.8, 12.8, 3.6, 13.2, 13.4, 12.4, "#water"))
        write_json(MODELS / f"{m_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_granite_counter",
                "cabinet": f"{NS}office_kitchen_cabinet",
                "granite": f"{NS}office_granite_counter",
                "chrome": f"{NS}office_chrome",
                "water": f"{NS}office_tap_water",
            },
            "elements": els,
        })
    ks_vars = {}
    for run_val, m in (("false", f"{NS}office_kitchen_sink"), ("true", f"{NS}office_kitchen_sink_running")):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": m}
            if rot is not None:
                e["y"] = rot
            ks_vars[f"facing={f_name},running={run_val}"] = e
    write_json(BLOCKSTATES / "office_kitchen_sink.json", {"variants": ks_vars})
    flat_item_and_loot("office_kitchen_sink")

    # Upper wall cabinets
    write_json(MODELS / "office_upper_cabinet.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_kitchen_cabinet", "cab": f"{NS}office_kitchen_cabinet"},
        "elements": [make_box_element(0, 2, 8, 16, 16, 16, "#cab")],
    })
    uc_vars = {}
    for shape in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_upper_cabinet"}
            if rot is not None:
                e["y"] = rot
            uc_vars[f"facing={f_name},shape={shape}"] = e
    write_json(BLOCKSTATES / "office_upper_cabinet.json", {"variants": uc_vars})
    flat_item_and_loot("office_upper_cabinet")

    # Coffee maker
    carafe_faces = {d: {"texture": "#body", "uv": [4.5, 7.5, 11.5, 13.5]} for d in ("north", "south", "east", "west", "up", "down")}
    write_json(MODELS / "office_coffee_maker.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_coffee_body",
            "body": f"{NS}office_coffee_body",
            "chrome": f"{NS}office_chrome",
        },
        "elements": [
            make_box_element(3.5, 0, 4.0, 12.5, 1.4, 13.0, "#body"),
            make_box_element(4.0, 1.4, 9.2, 12.0, 10.6, 13.0, "#body"),
            make_box_element(4.0, 8.2, 4.4, 12.0, 10.6, 9.2, "#body"),
            make_box_element(5.2, 1.4, 4.8, 10.8, 7.2, 9.0, "#body", faces=carafe_faces),
            make_box_element(5.2, 7.0, 4.8, 10.8, 7.8, 9.0, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_coffee_maker.json", {"variants": facing_variants(f"{NS}office_coffee_maker")})
    flat_item_and_loot("office_coffee_maker")

    # Breakroom table (single / left / mid / right)
    for part, has_l, has_r in (("single", True, True), ("left", True, False), ("mid", False, False), ("right", False, True)):
        els = [make_box_element(0, 14.5, 0.5, 16, 16, 15.5, "#top")]
        if has_l:
            els.append(make_box_element(1, 0, 1.5, 2.5, 14.5, 3, "#leg"))
            els.append(make_box_element(1, 0, 13, 2.5, 14.5, 14.5, "#leg"))
        if has_r:
            els.append(make_box_element(13.5, 0, 1.5, 15, 14.5, 3, "#leg"))
            els.append(make_box_element(13.5, 0, 13, 15, 14.5, 14.5, "#leg"))
        write_json(MODELS / f"office_breakroom_table_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_breakroom_top",
                "top": f"{NS}office_breakroom_top",
                "leg": f"{NS}office_metal_leg",
            },
            "elements": els,
        })
    bt_vars = {}
    for shape in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_breakroom_table_{shape}"}
            if rot is not None:
                e["y"] = rot
            bt_vars[f"facing={f_name},shape={shape}"] = e
    write_json(BLOCKSTATES / "office_breakroom_table.json", {"variants": bt_vars})
    flat_item_and_loot("office_breakroom_table", f"{NS}office_breakroom_table_single")

    # Fridge (2-block tall stainless unit, open=false/true, upper=false/true)
    for upper, open_door, m_name in (
        (False, False, "office_fridge_lower_closed"),
        (False, True, "office_fridge_lower_open"),
        (True, False, "office_fridge_upper_closed"),
        (True, True, "office_fridge_upper_open"),
    ):
        els = []
        y0 = 0 if not upper else 0
        if not open_door:
            els.append(make_box_element(1, y0, 1.5, 15, 16, 15, "#steel"))
            els.append(make_box_element(12.2, 4, 0.8, 13.4, 14, 1.5, "#chrome"))
        else:
            # Open side walls + interior shelf wall + swung-open door blade strictly inside [0..16]
            els.append(make_box_element(1, 0, 13.2, 15, 16, 15, "#open_int"))
            els.append(make_box_element(1, 0, 3, 2.5, 16, 13.2, "#steel"))
            els.append(make_box_element(13.5, 0, 3, 15, 16, 13.2, "#steel"))
            els.append(make_box_element(2.5, 0, 3, 13.5, 1.5, 13.2, "#steel"))
            if upper:
                els.append(make_box_element(2.5, 14.5, 3, 13.5, 16, 13.2, "#steel"))
            else:
                els.append(make_box_element(2.5, 13.0, 3.5, 13.5, 14.2, 13.2, "#open_int"))
            # Open door panel angled toward -Z on left hinge
            els.append(make_box_element(0.4, 0, 0.4, 2.2, 16, 12.0, "#steel"))
        write_json(MODELS / f"{m_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_fridge_steel",
                "steel": f"{NS}office_fridge_steel",
                "open_int": f"{NS}office_fridge_open",
                "chrome": f"{NS}office_chrome",
            },
            "elements": els,
        })
    fr_vars = {}
    for up_str, up_key in (("false", "lower"), ("true", "upper")):
        for op_str, op_key in (("false", "closed"), ("true", "open")):
            m = f"{NS}office_fridge_{up_key}_{op_key}"
            for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
                e = {"model": m}
                if rot is not None:
                    e["y"] = rot
                fr_vars[f"facing={f_name},open={op_str},upper={up_str}"] = e
    write_json(BLOCKSTATES / "office_fridge.json", {"variants": fr_vars})
    flat_item_and_loot("office_fridge", f"{NS}office_fridge_lower_closed")


# ---------------------------------------------------------------------------
# 3. Reception lobby props & signage (64x64)
# ---------------------------------------------------------------------------
def build_reception_props():
    sz = 64
    n1 = fbm_noise(4820, sz)

    # Reception desk walnut slat front
    rslat = Image.new("RGBA", (sz, sz), (108, 72, 46, 255))
    rd = ImageDraw.Draw(rslat)
    for x in range(0, sz, 4):
        rd.line([(x + 3, 0), (x + 3, 63)], fill=(42, 34, 28, 255), width=1)
    rslat = blend_wear(rslat, n1, 5.0)
    save_tex("office_reception_slat", rslat, height_to_normal(n1 * 0.25, 2.6),
             make_spec(sz, np.full((sz, sz), 98.0), metal=6, porosity=24))

    # Directory board (charcoal aluminum frame + floor guide lines)
    dir_img = Image.new("RGBA", (sz, sz), (34, 38, 44, 255))
    dd = ImageDraw.Draw(dir_img)
    dd.rectangle([0, 0, 63, 63], outline=(168, 174, 182, 255), width=3)
    dd.rectangle([8, 8, 55, 14], fill=(198, 206, 214, 255))
    dd.rectangle([8, 18, 55, 19], fill=(116, 152, 186, 255))
    for row_y in range(23, 55, 6):
        dd.rectangle([10, row_y, 18, row_y + 2], fill=(184, 192, 202, 255))
        dd.rectangle([22, row_y, 50, row_y + 2], fill=(142, 150, 160, 255))
    save_tex("office_directory_board", dir_img, height_to_normal(n1 * 0.10, 1.6),
             make_spec(sz, np.full((sz, sz), 142.0), metal=85, porosity=10))
    write_json(MODELS / "office_directory_board.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_directory_board", "front": f"{NS}office_directory_board", "frame": f"{NS}office_chrome"},
        "elements": [
            make_box_element(1, 2, 14.5, 15, 15, 16, "#frame", faces={"north": {"texture": "#front"}}),
        ],
    })
    write_json(BLOCKSTATES / "office_directory_board.json", {"variants": facing_variants(f"{NS}office_directory_board")})
    flat_item_and_loot("office_directory_board")

    # Corporate Lobby Sofa (slate navy commercial upholstery)
    sofa = Image.new("RGBA", (sz, sz), (54, 68, 88, 255))
    sd = ImageDraw.Draw(sofa)
    sd.line([(0, 24), (63, 24)], fill=(40, 52, 68, 255), width=1)
    sd.line([(32, 0), (32, 63)], fill=(40, 52, 68, 255), width=1)
    sofa = blend_wear(sofa, n1, 7.5)
    save_tex("office_sofa_fabric", sofa, height_to_normal(n1 * 0.28, 2.4),
             make_spec(sz, np.full((sz, sz), 46.0), metal=0, porosity=55))

    # Tempered glass for coffee table
    cglass = Image.new("RGBA", (sz, sz), (168, 198, 204, 155))
    cgd = ImageDraw.Draw(cglass)
    cgd.rectangle([0, 0, 63, 63], outline=(206, 224, 228, 220), width=2)
    save_tex("office_coffee_glass", cglass, height_to_normal(n1 * 0.04, 1.0),
             make_spec(sz, np.full((sz, sz), 232.0), metal=12, porosity=0))

    # Company Logo Wall Plaque (single / left / mid / right)
    for part in ("single", "left", "mid", "right"):
        limg = Image.new("RGBA", (sz, sz), (46, 52, 60, 255))
        ld = ImageDraw.Draw(limg)
        ld.rectangle([0, 0, 63, 63], outline=(168, 174, 184, 255), width=2)
        if part == "single":
            ld.ellipse([8, 16, 28, 46], outline=(218, 224, 232, 255), width=3)
            ld.rectangle([34, 22, 56, 26], fill=(218, 224, 232, 255))
            ld.rectangle([34, 32, 50, 35], fill=(166, 174, 184, 255))
        elif part == "left":
            ld.ellipse([16, 12, 52, 48], outline=(218, 224, 232, 255), width=4)
            ld.polygon([(28, 20), (42, 30), (28, 40)], fill=(120, 172, 206, 255))
        elif part == "mid":
            ld.rectangle([4, 20, 60, 27], fill=(224, 230, 238, 255))
            ld.rectangle([4, 34, 54, 38], fill=(168, 178, 190, 255))
        else:
            ld.rectangle([4, 20, 48, 27], fill=(224, 230, 238, 255))
            ld.rectangle([4, 34, 34, 38], fill=(168, 178, 190, 255))
        save_tex(f"office_company_logo_{part}", limg, height_to_normal(n1 * 0.08, 1.5),
                 make_spec(sz, np.full((sz, sz), 178.0), metal=165, porosity=6))
        write_json(MODELS / f"office_company_logo_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_company_logo_{part}",
                "front": f"{NS}office_company_logo_{part}",
                "trim": f"{NS}office_chrome",
            },
            "elements": [
                make_box_element(0, 3, 14.6, 16, 13, 16, "#trim", faces={"north": {"texture": "#front"}}),
            ],
        })
    cl_vars = {}
    for part in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_company_logo_{part}"}
            if rot is not None:
                e["y"] = rot
            cl_vars[f"facing={f_name},part={part}"] = e
    write_json(BLOCKSTATES / "office_company_logo.json", {"variants": cl_vars})
    flat_item_and_loot("office_company_logo", f"{NS}office_company_logo_single")

    # Reception desk (single / left / mid / right)
    for part in ("single", "left", "mid", "right"):
        els = [
            make_box_element(0, 0, 2, 16, 12.0, 15, "#slat"),
            make_box_element(0, 11.5, 4, 16, 12.8, 15.5, "#top"),
            make_box_element(0, 12.0, 1, 16, 16.0, 4.5, "#top"),
        ]
        write_json(MODELS / f"office_reception_desk_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_reception_slat",
                "slat": f"{NS}office_reception_slat",
                "top": f"{NS}office_quartz_counter",
            },
            "elements": els,
        })
    rd_vars = {}
    for shape in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_reception_desk_{shape}"}
            if rot is not None:
                e["y"] = rot
            rd_vars[f"facing={f_name},shape={shape}"] = e
    write_json(BLOCKSTATES / "office_reception_desk.json", {"variants": rd_vars})
    flat_item_and_loot("office_reception_desk", f"{NS}office_reception_desk_single")

    # Lobby sofa (single / left / mid / right)
    for part, arm_l, arm_r in (("single", True, True), ("left", True, False), ("mid", False, False), ("right", False, True)):
        els = [
            # Legs & plinth
            make_box_element(0.5, 0, 2, 15.5, 2.0, 15.5, "#metal"),
            # Cushion base + backrest
            make_box_element(0, 2, 1.5, 16, 7.5, 15.5, "#fabric"),
            make_box_element(0, 7.5, 11.2, 16, 15.0, 15.8, "#fabric"),
        ]
        if arm_l:
            els.append(make_box_element(0, 7.5, 1.5, 2.4, 11.5, 15.5, "#fabric"))
        if arm_r:
            els.append(make_box_element(13.6, 7.5, 1.5, 16, 11.5, 15.5, "#fabric"))
        write_json(MODELS / f"office_lobby_sofa_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_sofa_fabric",
                "fabric": f"{NS}office_sofa_fabric",
                "metal": f"{NS}office_metal_leg",
            },
            "elements": els,
        })
    sf_vars = {}
    for shape in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_lobby_sofa_{shape}"}
            if rot is not None:
                e["y"] = rot
            sf_vars[f"facing={f_name},shape={shape}"] = e
    write_json(BLOCKSTATES / "office_lobby_sofa.json", {"variants": sf_vars})
    flat_item_and_loot("office_lobby_sofa", f"{NS}office_lobby_sofa_single")

    # Coffee table (low glass + chrome frame, single / left / mid / right)
    for part, leg_l, leg_r in (("single", True, True), ("left", True, False), ("mid", False, False), ("right", False, True)):
        els = [
            make_box_element(0, 6.6, 2, 16, 8.0, 14, "#glass"),
            make_box_element(0, 5.8, 2.4, 16, 6.6, 3.2, "#chrome"),
            make_box_element(0, 5.8, 12.8, 16, 6.6, 13.6, "#chrome"),
        ]
        if leg_l:
            els.append(make_box_element(0.6, 0, 2.4, 1.6, 6.6, 3.4, "#chrome"))
            els.append(make_box_element(0.6, 0, 12.6, 1.6, 6.6, 13.6, "#chrome"))
        if leg_r:
            els.append(make_box_element(14.4, 0, 2.4, 15.4, 6.6, 3.4, "#chrome"))
            els.append(make_box_element(14.4, 0, 12.6, 15.4, 6.6, 13.6, "#chrome"))
        write_json(MODELS / f"office_coffee_table_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_chrome",
                "glass": f"{NS}office_coffee_glass",
                "chrome": f"{NS}office_chrome",
            },
            "elements": els,
        })
    ct_vars = {}
    for shape in ("single", "left", "mid", "right"):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            e = {"model": f"{NS}office_coffee_table_{shape}"}
            if rot is not None:
                e["y"] = rot
            ct_vars[f"facing={f_name},shape={shape}"] = e
    write_json(BLOCKSTATES / "office_coffee_table.json", {"variants": ct_vars})
    flat_item_and_loot("office_coffee_table", f"{NS}office_coffee_table_single")


# ---------------------------------------------------------------------------
# 4. Archive / copy room props (64x64)
# ---------------------------------------------------------------------------
def build_archive_props():
    sz = 64
    n1 = fbm_noise(4830, sz)

    # Steel filing cabinet front (closed 2-drawer + open manila folder interior)
    cab_metal = Image.new("RGBA", (sz, sz), (176, 178, 172, 255))
    cab_metal = blend_wear(cab_metal, n1, 5.5)
    save_tex("office_cabinet_metal", cab_metal, height_to_normal(n1 * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 142.0), metal=125, porosity=12))

    cab_front = cab_metal.copy()
    cfd = ImageDraw.Draw(cab_front)
    for dy in (4, 34):
        cfd.rectangle([4, dy, 59, dy + 25], outline=(126, 128, 122, 255), width=2)
        cfd.rectangle([24, dy + 6, 39, dy + 11], fill=(230, 232, 226, 255), outline=(110, 112, 108, 255))
        cfd.rectangle([22, dy + 15, 41, dy + 18], fill=(198, 204, 210, 255))
    save_tex("office_cabinet_front", cab_front, height_to_normal(n1 * 0.16, 2.0),
             make_spec(sz, np.full((sz, sz), 142.0), metal=125, porosity=12))

    files_tex = Image.new("RGBA", (sz, sz), (74, 78, 82, 255))
    ftd = ImageDraw.Draw(files_tex)
    for fy in range(6, 56, 6):
        tone = (218, 198, 146, 255) if (fy // 6) % 2 == 0 else (204, 182, 126, 255)
        ftd.rectangle([4, fy, 59, fy + 4], fill=tone)
        ftd.rectangle([8 + (fy % 20), fy - 1, 18 + (fy % 20), fy], fill=(238, 224, 174, 255))
    save_tex("office_manila_files", files_tex, height_to_normal(n1 * 0.25, 2.0),
             make_spec(sz, np.full((sz, sz), 52.0), metal=0, porosity=45))

    for open_flag, m_name in ((False, "office_filing_cabinet"), (True, "office_filing_cabinet_open")):
        els = [make_box_element(1, 0, 2, 15, 16, 15, "#metal", faces={"north": {"texture": "#front"}})]
        if open_flag:
            # Open top drawer jutting out cleanly within [0..16]
            els.append(make_box_element(2, 8.5, 0.2, 14, 15, 3.0, "#metal", faces={"north": {"texture": "#front"}, "up": {"texture": "#files"}}))
        write_json(MODELS / f"{m_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_cabinet_metal",
                "metal": f"{NS}office_cabinet_metal",
                "front": f"{NS}office_cabinet_front",
                "files": f"{NS}office_manila_files",
            },
            "elements": els,
        })
    fc_vars = {}
    for up_str in ("false", "true"):
        for op_str, m in (("false", f"{NS}office_filing_cabinet"), ("true", f"{NS}office_filing_cabinet_open")):
            for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
                e = {"model": m}
                if rot is not None:
                    e["y"] = rot
                fc_vars[f"facing={f_name},open={op_str},upper={up_str}"] = e
    write_json(BLOCKSTATES / "office_filing_cabinet.json", {"variants": fc_vars})
    flat_item_and_loot("office_filing_cabinet")

    # Archive shelves (3 styles: colored binders, cardboard bankers boxes, messy overstuffed files)
    steel_shelf = Image.new("RGBA", (sz, sz), (124, 130, 136, 255))
    steel_shelf = blend_wear(steel_shelf, n1, 5.0)
    save_tex("office_archive_steel", steel_shelf, height_to_normal(n1 * 0.14, 2.0),
             make_spec(sz, np.full((sz, sz), 152.0), metal=165, porosity=8))

    for st in (0, 1, 2):
        bimg = Image.new("RGBA", (sz, sz), (46, 50, 56, 255))
        bd = ImageDraw.Draw(bimg)
        if st == 0:
            cols = [(44, 78, 126, 255), (138, 48, 46, 255), (52, 92, 68, 255), (58, 64, 72, 255)]
            for bx in range(4, 58, 7):
                c = cols[(bx // 7) % len(cols)]
                bd.rectangle([bx, 8, bx + 5, 58], fill=c)
                bd.rectangle([bx + 1, 16, bx + 4, 24], fill=(228, 224, 212, 255))
        elif st == 1:
            for y0, y1 in ((6, 30), (34, 58)):
                for x0, x1 in ((4, 30), (34, 60)):
                    bd.rectangle([x0, y0, x1, y1], fill=(208, 198, 174, 255), outline=(146, 136, 114, 255), width=2)
                    bd.rectangle([x0 + 8, y0 + 8, x1 - 8, y0 + 13], fill=(48, 52, 58, 255))
        else:
            for bx in range(4, 56, 8):
                if bx in (20, 44):
                    continue
                top = 12 if bx % 16 == 4 else 20
                bd.rectangle([bx, top, bx + 6, 58], fill=(196, 178, 134, 255) if bx % 16 == 4 else (72, 82, 96, 255))
        save_tex(f"office_archive_fill_s{st}", bimg, height_to_normal(n1 * 0.2, 2.2),
                 make_spec(sz, np.full((sz, sz), 62.0), metal=8, porosity=38))
        write_json(MODELS / f"office_archive_shelf_s{st}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_archive_steel",
                "steel": f"{NS}office_archive_steel",
                "fill": f"{NS}office_archive_fill_s{st}",
            },
            "elements": [
                # Left/right uprights + back + top/bottom shelves + binder mass inside
                make_box_element(0, 0, 2, 1.2, 16, 16, "#steel"),
                make_box_element(14.8, 0, 2, 16, 16, 16, "#steel"),
                make_box_element(1.2, 0, 14.8, 14.8, 16, 16, "#steel"),
                make_box_element(1.2, 0, 2, 14.8, 1.2, 14.8, "#steel"),
                make_box_element(1.2, 7.4, 2, 14.8, 8.6, 14.8, "#steel"),
                make_box_element(1.2, 14.8, 2, 14.8, 16.0, 14.8, "#steel"),
                make_box_element(1.4, 1.2, 3.2, 14.6, 7.4, 14.6, "#fill"),
                make_box_element(1.4, 8.6, 3.2, 14.6, 14.8, 14.6, "#fill"),
            ],
        })
    as_vars = {}
    for st in range(4):
        model_ref = f"{NS}office_archive_shelf_s{min(st, 2)}"
        for up_str in ("false", "true"):
            for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
                e = {"model": model_ref}
                if rot is not None:
                    e["y"] = rot
                as_vars[f"facing={f_name},style={st},upper={up_str}"] = e
    write_json(BLOCKSTATES / "office_archive_shelf.json", {"variants": as_vars})
    flat_item_and_loot("office_archive_shelf", f"{NS}office_archive_shelf_s0")

    # Paper shredder
    shred = Image.new("RGBA", (sz, sz), (56, 60, 66, 255))
    shd = ImageDraw.Draw(shred)
    shd.rectangle([6, 4, 57, 14], fill=(38, 42, 46, 255))
    shd.rectangle([14, 22, 49, 46], fill=(182, 198, 206, 255), outline=(92, 98, 106, 255), width=2)
    for py in range(26, 44, 4):
        shd.line([(16, py), (47, py + 1)], fill=(226, 228, 230, 255), width=2)
    save_tex("office_shredder_body", shred, height_to_normal(n1 * 0.14, 1.8),
             make_spec(sz, np.full((sz, sz), 108.0), metal=25, porosity=18))
    write_json(MODELS / "office_paper_shredder.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_shredder_body",
            "body": f"{NS}office_shredder_body",
            "head": f"{NS}office_metal_leg",
        },
        "elements": [
            make_box_element(3, 0, 3, 13, 10.5, 13, "#body"),
            make_box_element(3, 10.5, 3, 13, 13.0, 13, "#head"),
        ],
    })
    write_json(BLOCKSTATES / "office_paper_shredder.json", {"variants": facing_variants(f"{NS}office_paper_shredder")})
    flat_item_and_loot("office_paper_shredder")

    # Mail utility cart
    mcart = Image.new("RGBA", (sz, sz), (176, 182, 188, 255))
    mcd = ImageDraw.Draw(mcart)
    for x in range(8, 56, 8):
        mcd.line([(x, 8), (x, 56)], fill=(116, 122, 128, 255), width=2)
    for y in range(8, 56, 8):
        mcd.line([(8, y), (56, y)], fill=(116, 122, 128, 255), width=2)
    save_tex("office_mail_cart_mesh", mcart, height_to_normal(n1 * 0.16, 2.0),
             make_spec(sz, np.full((sz, sz), 180.0), metal=185, porosity=6))
    write_json(MODELS / "office_mail_cart.json", {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": f"{NS}office_chrome",
            "chrome": f"{NS}office_chrome",
            "mesh": f"{NS}office_mail_cart_mesh",
            "files": f"{NS}office_manila_files",
        },
        "elements": [
            # Wheels
            make_box_element(2.5, 0, 2, 4.0, 2, 4, "#chrome"),
            make_box_element(12.0, 0, 2, 13.5, 2, 4, "#chrome"),
            make_box_element(2.5, 0, 12, 4.0, 2, 14, "#chrome"),
            make_box_element(12.0, 0, 12, 13.5, 2, 14, "#chrome"),
            # Lower & upper trays + upright handle posts + folder stacks
            make_box_element(2.5, 2.0, 2, 13.5, 3.2, 14, "#chrome"),
            make_box_element(2.5, 7.0, 2, 13.5, 11.5, 13.5, "#mesh"),
            make_box_element(3.2, 7.6, 2.8, 12.8, 12.2, 12.8, "#files"),
            make_box_element(2.2, 2.0, 13.2, 3.2, 14.0, 14.5, "#chrome"),
            make_box_element(12.8, 2.0, 13.2, 13.8, 14.0, 14.5, "#chrome"),
            make_box_element(2.2, 13.0, 13.2, 13.8, 14.0, 14.5, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_mail_cart.json", {"variants": facing_variants(f"{NS}office_mail_cart")})
    flat_item_and_loot("office_mail_cart")


def main():
    build_phase2_surfaces()
    build_breakroom_props()
    build_reception_props()
    build_archive_props()
    print("Generated Level 4 Phase 2 textures, models, blockstates, items, and loot tables.")


if __name__ == "__main__":
    main()
