"""Generates textures (with labPBR _n/_s), block models, blockstates, item defs, and base loot tables
for Level 4 Phase 1 realistic office spaces (conference rooms, cubicle farms, and public restrooms).

Run with miniconda3 python:
    & "$env:USERPROFILE\miniconda3\python.exe" tools/make_level4_office_phase1.py

Follows docs/6-畫面規範/風格規範.md:
- 128x128 for full-block architectural surfaces (office_tile_floor, office_tile_floor_wet, office_tile_wall)
- 64x64 for all props, partitions, furniture, fixtures, and signage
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
    mid_img = Image.fromarray(np.clip(rng.normal(0.5, 0.28, (max(4, size // 4), max(4, size // 4))) * 255, 0, 255).astype("uint8"), "L")
    mid = np.asarray(mid_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(1.2)), dtype=np.float32) / 127.5 - 1.0
    coarse_img = Image.fromarray(np.clip(rng.normal(0.5, 0.30, (max(2, size // 8), max(2, size // 8))) * 255, 0, 255).astype("uint8"), "L")
    coarse = np.asarray(coarse_img.resize((size, size), Image.Resampling.BILINEAR).filter(ImageFilter.GaussianBlur(2.4)), dtype=np.float32) / 127.5 - 1.0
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


def make_spec(size: int, smooth: np.ndarray, metal: np.ndarray | int = 10, porosity: np.ndarray | int = 20, emissive: int = 0) -> Image.Image:
    arr = np.zeros((size, size, 4), dtype="uint8")
    arr[..., 0] = np.clip(np.rint(smooth), 0, 255)
    arr[..., 1] = np.clip(np.rint(metal), 0, 255)
    arr[..., 2] = np.clip(np.rint(porosity), 0, 255)
    arr[..., 3] = 255 if emissive == 0 else np.clip(255 - emissive, 0, 255)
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
        write_json(LOOT / f"{name}.json", {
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


# ---------------------------------------------------------------------------
# 1. Surface 128x128 textures: Tile Floor (dry & wet) and Tile Wall
# ---------------------------------------------------------------------------
def build_tile_surfaces():
    sz = 128
    # Commercial restroom floor tile: 4x4 grid of 32px cool light-gray porcelain tiles with dark grout
    noise = fbm_noise(4701, sz)
    arr = np.zeros((sz, sz, 4), dtype=np.float32)
    h = noise * 0.10
    ao = np.full((sz, sz), 255.0, dtype=np.float32)
    smooth = np.full((sz, sz), 112.0, dtype=np.float32)

    rng = np.random.default_rng(4702)
    tile_tone = rng.uniform(-5.5, 5.5, (4, 4))
    for y in range(sz):
        ty, py = divmod(y, 32)
        for x in range(sz):
            tx, px = divmod(x, 32)
            grout = (px == 0 or py == 0 or px == 31 or py == 31)
            if grout:
                base = np.array([124.0, 130.0, 136.0], dtype=np.float32)
                h[y, x] -= 0.55
                ao[y, x] = 175.0
                smooth[y, x] = 28.0
            else:
                t = tile_tone[ty, tx]
                base = np.array([186.0 + t, 192.0 + t, 196.0 + t], dtype=np.float32)
                if px == 1 or py == 1 or px == 30 or py == 30:
                    h[y, x] -= 0.14
                    ao[y, x] = 228.0
                smooth[y, x] += noise[y, x] * 14.0
            arr[y, x, :3] = np.clip(base + noise[y, x] * 6.0, 0, 255)
            arr[y, x, 3] = 255.0

    dry_img = Image.fromarray(arr.astype("uint8"), "RGBA")
    dry_n = height_to_normal(h, strength=2.6, ao=ao)
    dry_s = make_spec(sz, smooth, metal=8, porosity=12)
    save_tex("office_tile_floor", dry_img, dry_n, dry_s)

    # Wet floor tile: darkens grout & adds standing water puddle gloss
    wet_arr = arr.copy()
    yy, xx = np.meshgrid(np.arange(sz, dtype=np.float32), np.arange(sz, dtype=np.float32))
    puddle = (np.hypot((xx - 58.0) / 36.0, (yy - 66.0) / 28.0) + noise * 0.22) < 1.0
    puddle |= (np.hypot((xx - 102.0) / 18.0, (yy - 28.0) / 16.0) + noise * 0.18) < 1.0
    wet_arr[puddle, :3] *= 0.80
    wet_arr[puddle, 2] = np.clip(wet_arr[puddle, 2] + 8.0, 0, 255)
    wet_smooth = smooth.copy()
    wet_smooth[puddle] = 228.0
    wet_porosity = np.where(puddle, 180.0, 24.0)
    wet_h = np.where(puddle, h * 0.25, h)
    save_tex("office_tile_floor_wet", Image.fromarray(wet_arr.astype("uint8"), "RGBA"),
             height_to_normal(wet_h, strength=2.4, ao=ao),
             make_spec(sz, wet_smooth, metal=8, porosity=wet_porosity))

    # Restroom ceramic wall tile: upper off-white subway tiles, dark slate accent trim band at y=72..80, lower cool gray tiles
    w_noise = fbm_noise(4703, sz)
    w_arr = np.zeros((sz, sz, 4), dtype=np.float32)
    w_h = w_noise * 0.08
    w_ao = np.full((sz, sz), 255.0, dtype=np.float32)
    w_smooth = np.full((sz, sz), 145.0, dtype=np.float32)
    for y in range(sz):
        row = y // 16
        py = y % 16
        offset = 16 if (row % 2 == 1) else 0
        for x in range(sz):
            px = (x + offset) % 32
            grout = (py == 0 or py == 15 or px == 0 or px == 31)
            if 72 <= y < 80:
                # Slate divider trim band
                c = np.array([86.0, 96.0, 106.0], dtype=np.float32)
                if y == 72 or y == 79:
                    c -= 18.0
                    w_h[y, x] += 0.25
                w_smooth[y, x] = 135.0
            elif grout:
                c = np.array([150.0, 155.0, 160.0], dtype=np.float32)
                w_h[y, x] -= 0.45
                w_ao[y, x] = 190.0
                w_smooth[y, x] = 32.0
            elif y < 72:
                c = np.array([218.0, 222.0, 224.0], dtype=np.float32)
            else:
                c = np.array([176.0, 182.0, 188.0], dtype=np.float32)
            w_arr[y, x, :3] = np.clip(c + w_noise[y, x] * 4.5, 0, 255)
            w_arr[y, x, 3] = 255.0

    save_tex("office_tile_wall", Image.fromarray(w_arr.astype("uint8"), "RGBA"),
             height_to_normal(w_h, strength=2.4, ao=w_ao),
             make_spec(sz, w_smooth, metal=8, porosity=8))

    # Blockstates & models for floor & wall
    write_json(MODELS / "office_tile_floor.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}office_tile_floor"}})
    write_json(MODELS / "office_tile_floor_wet.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}office_tile_floor_wet"}})
    write_json(BLOCKSTATES / "office_tile_floor.json", {
        "variants": {
            "wet=false": {"model": f"{NS}office_tile_floor"},
            "wet=true": {"model": f"{NS}office_tile_floor_wet"},
        }
    })
    flat_item_and_loot("office_tile_floor")

    write_json(MODELS / "office_tile_wall.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}office_tile_wall"}})
    write_json(BLOCKSTATES / "office_tile_wall.json", {"variants": {"": {"model": f"{NS}office_tile_wall"}}})
    flat_item_and_loot("office_tile_wall")


# ---------------------------------------------------------------------------
# 2. 64x64 Whiteboard (4 styles x single/left/mid/right) + Projector Screen
# ---------------------------------------------------------------------------
def build_whiteboard_and_projector():
    sz = 64
    noise = fbm_noise(4710, sz)
    frame_img = Image.new("RGBA", (sz, sz), (174, 180, 186, 255))
    fd = ImageDraw.Draw(frame_img)
    fd.rectangle([0, 0, 63, 4], fill=(192, 198, 204, 255))
    fd.rectangle([0, 56, 63, 63], fill=(142, 148, 154, 255))
    # Marker tray highlight & markers
    fd.rectangle([10, 52, 54, 57], fill=(162, 168, 174, 255))
    fd.rectangle([14, 53, 24, 56], fill=(28, 86, 178, 255))
    fd.rectangle([28, 53, 38, 56], fill=(184, 34, 34, 255))
    fd.rectangle([42, 53, 50, 56], fill=(32, 34, 38, 255))
    frame_img = blend_wear(frame_img, noise, 5.0)
    frame_h = noise * 0.1
    save_tex("office_whiteboard_frame", frame_img,
             height_to_normal(frame_h, 2.0),
             make_spec(sz, np.full((sz, sz), 150.0), metal=185, porosity=8))

    for style in range(4):
        for part in ("single", "left", "mid", "right"):
            img = Image.new("RGBA", (sz, sz), (234, 238, 240, 255))
            d = ImageDraw.Draw(img)
            # Subtle dry-erase smudge tint
            smudge = np.clip((noise * 6.0), -8, 6)
            arr = np.asarray(img, dtype=np.float32)
            arr[..., :3] = np.clip(arr[..., :3] + smudge[..., None], 0, 255)
            img = Image.fromarray(arr.astype("uint8"), "RGBA")
            d = ImageDraw.Draw(img)

            # Borders depending on part
            border = (172, 178, 184, 255)
            inner_shadow = (206, 212, 218, 255)
            d.rectangle([0, 0, 63, 2], fill=border)
            d.rectangle([0, 60, 63, 63], fill=border)
            d.line([(0, 3), (63, 3)], fill=inner_shadow, width=1)
            if part in ("single", "left"):
                d.rectangle([0, 0, 2, 63], fill=border)
                d.line([(3, 3), (3, 59)], fill=inner_shadow, width=1)
            if part in ("single", "right"):
                d.rectangle([61, 0, 63, 63], fill=border)
                d.line([(60, 3), (60, 59)], fill=inner_shadow, width=1)

            # Bottom tray bar
            d.rectangle([4 if part in ("single", "left") else 0, 57, 59 if part in ("single", "right") else 63, 60],
                        fill=(146, 152, 160, 255))
            if part in ("single", "mid"):
                d.rectangle([20, 56, 28, 58], fill=(32, 92, 188, 255))
                d.rectangle([32, 56, 40, 58], fill=(182, 36, 36, 255))

            if style == 1:
                # KPI charts & flowchart boxes
                blue = (42, 98, 178, 255)
                teal = (36, 142, 128, 255)
                dark = (52, 58, 66, 255)
                if part in ("single", "left"):
                    d.rectangle([8, 10, 26, 22], outline=blue, width=2)
                    d.line([(11, 16), (22, 16)], fill=dark, width=1)
                    d.line([(26, 16), (36, 16)], fill=dark, width=1)
                    d.rectangle([36, 10, 56, 24], outline=teal, width=2)
                    d.line([(10, 34), (56, 34)], fill=dark, width=1)
                    d.rectangle([12, 38, 20, 50], fill=blue)
                    d.rectangle([24, 42, 32, 50], fill=teal)
                    d.rectangle([36, 36, 44, 50], fill=blue)
                elif part == "mid":
                    # Rising & plunging line graph
                    d.line([(8, 48), (56, 48)], fill=dark, width=2)
                    d.line([(8, 12), (8, 48)], fill=dark, width=2)
                    pts = [(10, 42), (20, 34), (30, 36), (40, 20), (50, 14), (58, 45)]
                    d.line(pts, fill=blue, width=2)
                    d.line([(10, 26), (24, 24), (38, 30), (56, 28)], fill=teal, width=1)
                    d.line([(12, 12), (34, 12)], fill=dark, width=2)
                else:
                    # Target circle + bullet list
                    d.ellipse([10, 12, 30, 32], outline=blue, width=2)
                    d.ellipse([16, 18, 24, 26], outline=(190, 46, 46, 255), width=2)
                    for row_y in (14, 21, 28, 38, 45):
                        d.line([(36, row_y), (55, row_y)], fill=dark, width=2)
            elif style == 2:
                # Meeting schedule & todo table
                ink = (42, 46, 54, 255)
                blue = (48, 102, 174, 255)
                d.line([(6, 12), (56, 12)], fill=blue, width=2)
                d.line([(6, 22), (56, 22)], fill=(150, 162, 176, 255), width=1)
                d.line([(6, 32), (56, 32)], fill=(150, 162, 176, 255), width=1)
                d.line([(6, 42), (56, 42)], fill=(150, 162, 176, 255), width=1)
                for rx0, rx1, ry in [(8, 22, 17), (26, 52, 17), (8, 18, 27), (26, 46, 27), (8, 20, 37), (26, 50, 37), (8, 28, 48)]:
                    d.line([(rx0, ry), (rx1, ry)], fill=ink, width=2)
                if part in ("mid", "single"):
                    d.rectangle([38, 45, 52, 52], outline=(188, 44, 44, 255), width=1)
            elif style == 3:
                # Anomalous red marker warnings & frantic crossings-out
                red = (178, 24, 28, 255)
                dark_red = (116, 14, 18, 255)
                for y_line in range(12, 50, 7):
                    x_start = 8 + ((y_line * 3) % 7)
                    x_end = 55 - ((y_line * 5) % 9)
                    d.line([(x_start, y_line), (x_end, y_line + 1)], fill=red, width=2)
                d.line([(10, 16), (52, 44)], fill=dark_red, width=2)
                d.line([(50, 14), (12, 46)], fill=dark_red, width=2)
                if part in ("mid", "single"):
                    d.ellipse([18, 18, 46, 42], outline=red, width=2)
                    d.line([(20, 52), (48, 52)], fill=dark_red, width=2)

            h = noise * 0.04
            spec_s = np.full((sz, sz), 192.0, dtype=np.float32)
            spec_m = np.full((sz, sz), 6.0, dtype=np.float32)
            # Frame edges metallic & matte
            spec_s[:3, :] = 130.0
            spec_s[60:, :] = 130.0
            spec_m[:3, :] = 170.0
            spec_m[60:, :] = 170.0
            tex_name = f"office_whiteboard_s{style}_{part}"
            save_tex(tex_name, img, height_to_normal(h, 1.8), make_spec(sz, spec_s, metal=spec_m, porosity=4))

            # Block model for style + part
            x0 = 0.2 if part in ("mid", "right") else 0
            x1 = 15.8 if part in ("mid", "left") else 16
            # Actually full 0..16 width tiles seamlessly across adjacent blocks!
            model_name = f"office_whiteboard_s{style}_{part}"
            elements = [
                make_box_element(0, 1, 14.7, 16, 15, 16, "#frame", {
                    "north": {"texture": "#face"},
                    "south": {"texture": "#frame"},
                }),
            ]
            # Marker tray lip on lower edge
            elements.append(make_box_element(0, 1, 13.7, 16, 1.9, 15, "#frame"))
            write_json(MODELS / f"{model_name}.json", {
                "parent": "minecraft:block/block",
                "textures": {
                    "particle": f"{NS}{tex_name}",
                    "face": f"{NS}{tex_name}",
                    "frame": f"{NS}office_whiteboard_frame",
                },
                "elements": elements,
            })

    wb_variants = {}
    for style in range(4):
        for part in ("single", "left", "mid", "right"):
            m = f"{NS}office_whiteboard_s{style}_{part}"
            for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": m}
                if rot is not None:
                    entry["y"] = rot
                wb_variants[f"facing={f_name},part={part},style={style}"] = entry
    write_json(BLOCKSTATES / "office_whiteboard.json", {"variants": wb_variants})
    flat_item_and_loot("office_whiteboard", model_parent=f"{NS}office_whiteboard_s1_single")

    # Projector screen (64x64)
    for part in ("single", "left", "mid", "right"):
        pimg = Image.new("RGBA", (sz, sz), (236, 238, 240, 255))
        pd = ImageDraw.Draw(pimg)
        # Top housing casing
        pd.rectangle([0, 0, 63, 7], fill=(64, 68, 74, 255))
        pd.line([(0, 7), (63, 7)], fill=(42, 46, 50, 255), width=1)
        # Bottom weighted bar
        pd.rectangle([0, 58, 63, 63], fill=(56, 60, 66, 255))
        # Black screen borders
        if part in ("single", "left"):
            pd.rectangle([0, 8, 4, 57], fill=(32, 34, 38, 255))
        if part in ("single", "right"):
            pd.rectangle([59, 8, 63, 57], fill=(32, 34, 38, 255))
        # Subtle matte projection surface ripples
        pimg = blend_wear(pimg, noise, 4.0)
        if part in ("single", "mid"):
            # Faint projected slide header & grid artifact
            pd = ImageDraw.Draw(pimg)
            pd.rectangle([12, 14, 52, 18], fill=(214, 224, 236, 255))
            pd.rectangle([12, 24, 32, 46], outline=(218, 224, 232, 255), width=1)
        p_tex = f"office_projector_screen_{part}"
        save_tex(p_tex, pimg, height_to_normal(noise * 0.05, 1.5),
                 make_spec(sz, np.full((sz, sz), 38.0), metal=12, porosity=40))

        elements = [
            make_box_element(0, 14, 13.8, 16, 16, 16, "#frame"),
            make_box_element(0, 2, 14.8, 16, 14, 15.8, "#screen"),
            make_box_element(0, 1, 14.3, 16, 2, 16, "#frame"),
        ]
        write_json(MODELS / f"office_projector_screen_{part}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{p_tex}", "screen": f"{NS}{p_tex}", "frame": f"{NS}office_whiteboard_frame"},
            "elements": elements,
        })

    proj_variants = {}
    for part in ("single", "left", "mid", "right"):
        m = f"{NS}office_projector_screen_{part}"
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": m}
            if rot is not None:
                entry["y"] = rot
            proj_variants[f"facing={f_name},part={part}"] = entry
    write_json(BLOCKSTATES / "office_projector_screen.json", {"variants": proj_variants})
    flat_item_and_loot("office_projector_screen", model_parent=f"{NS}office_projector_screen_single")


# ---------------------------------------------------------------------------
# 3. Conference Table & Workstation Desk (single / left / mid / right)
# ---------------------------------------------------------------------------
def build_tables_and_desks():
    sz = 64
    noise = fbm_noise(4720, sz)

    # Conference table: warm walnut/mahogany-gray laminated wood top + dark charcoal metal base
    conf_top = Image.new("RGBA", (sz, sz), (112, 86, 68, 255))
    cd = ImageDraw.Draw(conf_top)
    for y in range(0, sz, 2):
        shade = int(4 * math.sin(y * 0.35))
        cd.line([(0, y), (63, y)], fill=(112 + shade, 86 + shade, 68 + shade, 255))
    conf_top = blend_wear(conf_top, noise, 6.0)
    save_tex("office_conference_top", conf_top, height_to_normal(noise * 0.08, 1.8),
             make_spec(sz, np.full((sz, sz), 88.0), metal=8, porosity=16))

    conf_leg = Image.new("RGBA", (sz, sz), (56, 60, 66, 255))
    conf_leg = blend_wear(conf_leg, noise, 5.0)
    save_tex("office_metal_leg", conf_leg, height_to_normal(noise * 0.1, 2.0),
             make_spec(sz, np.full((sz, sz), 130.0), metal=180, porosity=8))

    # Workstation desk: light gray / pale oak laminate top + drawer pedestal texture
    desk_top = Image.new("RGBA", (sz, sz), (194, 190, 182, 255))
    dd = ImageDraw.Draw(desk_top)
    dd.rectangle([0, 0, 63, 2], fill=(168, 164, 158, 255))
    dd.rectangle([0, 61, 63, 63], fill=(168, 164, 158, 255))
    desk_top = blend_wear(desk_top, noise, 5.0)
    save_tex("office_workstation_top", desk_top, height_to_normal(noise * 0.06, 1.6),
             make_spec(sz, np.full((sz, sz), 72.0), metal=6, porosity=22))

    desk_drawer = Image.new("RGBA", (sz, sz), (154, 158, 164, 255))
    wd = ImageDraw.Draw(desk_drawer)
    wd.rectangle([4, 6, 59, 28], outline=(112, 116, 124, 255), width=2)
    wd.rectangle([22, 14, 41, 17], fill=(78, 82, 90, 255))
    wd.rectangle([4, 34, 59, 58], outline=(112, 116, 124, 255), width=2)
    wd.rectangle([22, 43, 41, 46], fill=(78, 82, 90, 255))
    desk_drawer = blend_wear(desk_drawer, noise, 5.0)
    save_tex("office_workstation_drawer", desk_drawer, height_to_normal(noise * 0.1, 2.2),
             make_spec(sz, np.full((sz, sz), 96.0), metal=120, porosity=12))

    for kind, top_tex, is_desk in (
        ("office_conference_table", "office_conference_top", False),
        ("office_workstation_desk", "office_workstation_top", True),
    ):
        variants = {}
        for shape in ("single", "left", "mid", "right"):
            elements = [
                # Tabletop y=14.5..16 (flush for desktop PC & desk phone at y+1!)
                make_box_element(0, 14.5, 0.5, 16, 16, 15.5, "#top"),
                # Under-top apron beam
                make_box_element(0, 12.8, 2.0, 16, 14.5, 14.0, "#leg"),
            ]
            if shape in ("single", "left"):
                if is_desk:
                    elements.append(make_box_element(1, 0, 2.0, 6.5, 12.8, 14.0, "#leg", {"north": {"texture": "#drawer"}, "south": {"texture": "#drawer"}}))
                else:
                    elements.append(make_box_element(1.5, 0, 2.0, 3.0, 12.8, 3.5, "#leg"))
                    elements.append(make_box_element(1.5, 0, 12.5, 3.0, 12.8, 14.0, "#leg"))
            if shape in ("single", "right"):
                elements.append(make_box_element(13.0, 0, 2.0, 14.5, 12.8, 3.5, "#leg"))
                elements.append(make_box_element(13.0, 0, 12.5, 14.5, 12.8, 14.0, "#leg"))
            if shape == "mid":
                # Subtle central support spine for conference table / modesty panel for desk
                elements.append(make_box_element(0, 3.5, 13.0, 16, 12.8, 14.0, "#leg"))

            textures = {
                "particle": f"{NS}{top_tex}",
                "top": f"{NS}{top_tex}",
                "leg": f"{NS}office_metal_leg",
            }
            if is_desk:
                textures["drawer"] = f"{NS}office_workstation_drawer"
            model_name = f"{kind}_{shape}"
            write_json(MODELS / f"{model_name}.json", {
                "parent": "minecraft:block/block",
                "textures": textures,
                "elements": elements,
            })
            for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
                entry = {"model": f"{NS}{model_name}"}
                if rot is not None:
                    entry["y"] = rot
                variants[f"facing={f_name},shape={shape}"] = entry
        write_json(BLOCKSTATES / f"{kind}.json", {"variants": variants})
        flat_item_and_loot(kind, model_parent=f"{NS}{kind}_single")


# ---------------------------------------------------------------------------
# 4. Cubicle Panel (thin 4-way connecting fabric + upper frosted glass)
# ---------------------------------------------------------------------------
def build_cubicle_panels():
    sz = 64
    noise = fbm_noise(4730, sz)

    # Lower fabric panel with dark baseboard
    low_img = Image.new("RGBA", (sz, sz), (108, 122, 136, 255))
    ld = ImageDraw.Draw(low_img)
    # Woven fabric crosshatch
    for y in range(0, 52, 2):
        for x in range(0, sz, 2):
            delta = 6 if ((x + y) % 4 == 0) else -4
            ld.point((x, y), fill=(108 + delta, 122 + delta, 136 + delta, 255))
    # Aluminum top & side trim
    ld.rectangle([0, 0, 63, 2], fill=(162, 168, 174, 255))
    # Dark charcoal baseboard
    ld.rectangle([0, 52, 63, 63], fill=(48, 52, 58, 255))
    ld.line([(0, 52), (63, 52)], fill=(74, 78, 86, 255), width=1)
    low_img = blend_wear(low_img, noise, 6.0)
    save_tex("office_cubicle_lower", low_img, height_to_normal(noise * 0.14, 2.4),
             make_spec(sz, np.full((sz, sz), 28.0), metal=10, porosity=90))

    # Upper panel: fabric bottom half (y=24..63), aluminum rail (y=20..24), translucent frosted glass (y=3..20), top aluminum cap (y=0..3)
    up_img = Image.new("RGBA", (sz, sz), (192, 214, 224, 115))
    ud = ImageDraw.Draw(up_img)
    # Top aluminum cap
    ud.rectangle([0, 0, 63, 3], fill=(166, 172, 178, 255))
    # Mid aluminum transom rail
    ud.rectangle([0, 22, 63, 25], fill=(156, 162, 168, 255))
    # Lower fabric continuation
    ud.rectangle([0, 26, 63, 63], fill=(108, 122, 136, 255))
    for y in range(26, 64, 2):
        for x in range(0, sz, 2):
            delta = 5 if ((x + y) % 4 == 0) else -4
            ud.point((x, y), fill=(108 + delta, 122 + delta, 136 + delta, 255))
    # Subtle vertical frosted reflection streaks in glass strip
    for gx in (12, 13, 36, 50):
        ud.line([(gx, 4), (gx, 21)], fill=(226, 240, 246, 155), width=1)
    up_arr = np.asarray(up_img, dtype=np.float32)
    up_arr[26:, :, :3] = np.clip(up_arr[26:, :, :3] + (noise[26:, :] * 6.0)[..., None], 0, 255)
    up_img = Image.fromarray(up_arr.astype("uint8"), "RGBA")
    up_smooth = np.full((sz, sz), 28.0, dtype=np.float32)
    up_smooth[4:22, :] = 185.0
    up_smooth[:4, :] = 140.0
    up_smooth[22:26, :] = 140.0
    save_tex("office_cubicle_upper", up_img, height_to_normal(noise * 0.1, 2.0),
             make_spec(sz, up_smooth, metal=10, porosity=30))

    # Aluminum post texture
    post_img = Image.new("RGBA", (sz, sz), (144, 150, 158, 255))
    pd = ImageDraw.Draw(post_img)
    pd.rectangle([0, 52, 63, 63], fill=(48, 52, 58, 255))
    post_img = blend_wear(post_img, noise, 5.0)
    save_tex("office_cubicle_post", post_img, height_to_normal(noise * 0.08, 1.8),
             make_spec(sz, np.full((sz, sz), 145.0), metal=190, porosity=6))

    # Models for lower & upper post and north arm
    for suffix, tex, post_tex in (
        ("lower", "office_cubicle_lower", "office_cubicle_post"),
        ("upper", "office_cubicle_upper", "office_cubicle_post"),
    ):
        write_json(MODELS / f"office_cubicle_post_{suffix}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex}", "post": f"{NS}{post_tex}"},
            "elements": [make_box_element(6, 0, 6, 10, 16, 10, "#post")],
        })
        write_json(MODELS / f"office_cubicle_side_{suffix}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex}", "panel": f"{NS}{tex}", "post": f"{NS}{post_tex}"},
            "elements": [make_box_element(6.6, 0, 0, 9.4, 16, 6, "#panel", {
                "up": {"texture": "#post"},
                "down": {"texture": "#post"},
                "north": {"texture": "#post"},
                "south": {"texture": "#post"},
            })],
        })

    # Multipart blockstate combining UPPER=false/true with N/E/S/W arms
    mp = []
    for upper_val, suffix in (("false", "lower"), ("true", "upper")):
        mp.append({"when": {"upper": upper_val}, "apply": {"model": f"{NS}office_cubicle_post_{suffix}"}})
        for prop, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            apply_obj = {"model": f"{NS}office_cubicle_side_{suffix}"}
            if rot is not None:
                apply_obj["y"] = rot
            mp.append({"when": {"upper": upper_val, prop: "true"}, "apply": apply_obj})
    write_json(BLOCKSTATES / "office_cubicle_panel.json", {"multipart": mp})

    # Item preview model (1 straight panel)
    write_json(MODELS / "office_cubicle_panel_item.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_cubicle_upper", "panel": f"{NS}office_cubicle_upper", "post": f"{NS}office_cubicle_post"},
        "elements": [make_box_element(0, 0, 6.5, 16, 16, 9.5, "#panel", {"up": {"texture": "#post"}, "down": {"texture": "#post"}})],
    })
    flat_item_and_loot("office_cubicle_panel", model_parent=f"{NS}office_cubicle_panel_item")


# ---------------------------------------------------------------------------
# 5. Blinds, Room Signs, and Wall Clock
# ---------------------------------------------------------------------------
def build_blinds_signs_clock():
    sz = 64
    noise = fbm_noise(4740, sz)

    # Aluminum Venetian blinds (closed & open half-raised)
    for open_flag, slats_end in ((False, 62), (True, 26)):
        bimg = Image.new("RGBA", (sz, sz), (210, 214, 218, 0))
        bd = ImageDraw.Draw(bimg)
        # Top headrail
        bd.rectangle([0, 0, 63, 4], fill=(178, 184, 190, 255))
        for y in range(6, slats_end, 4):
            bd.rectangle([0, y, 63, y + 2], fill=(214, 218, 222, 245))
            bd.line([(0, y + 2), (63, y + 2)], fill=(148, 154, 162, 220), width=1)
        # Vertical ladder cords
        for cx in (14, 49):
            bd.line([(cx, 4), (cx, slats_end)], fill=(124, 128, 134, 235), width=1)
        # Bottom weighted rail
        bd.rectangle([0, slats_end, 63, slats_end + 2], fill=(168, 174, 180, 255))
        bimg = blend_wear(bimg, noise, 4.0)
        tex_name = "office_blinds_open" if open_flag else "office_blinds_closed"
        save_tex(tex_name, bimg, height_to_normal(noise * 0.12, 2.2),
                 make_spec(sz, np.full((sz, sz), 115.0), metal=140, porosity=8))

        y0 = 9.5 if open_flag else 0
        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "tex": f"{NS}{tex_name}"},
            "elements": [{
                "from": [0, y0, 14.7],
                "to": [16, 16, 15.6],
                "faces": {
                    "north": {"uv": [0, 0, 16, 16 if not open_flag else 7], "texture": "#tex"},
                    "south": {"uv": [16, 0, 0, 16 if not open_flag else 7], "texture": "#tex"},
                    "up": {"texture": "#tex"},
                    "down": {"texture": "#tex"},
                },
            }],
        })

    b_vars = {}
    for open_flag, m_name in ((False, f"{NS}office_blinds_closed"), (True, f"{NS}office_blinds_open")):
        ov = "true" if open_flag else "false"
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": m_name}
            if rot is not None:
                entry["y"] = rot
            b_vars[f"facing={f_name},open={ov}"] = entry
    write_json(BLOCKSTATES / "office_blinds.json", {"variants": b_vars})
    flat_item_and_loot("office_blinds", model_parent=f"{NS}office_blinds_closed")

    # Office Room Signs (6 kinds: meeting, restroom, breakroom, archive, office, server)
    sign_kinds = ("meeting", "restroom", "breakroom", "archive", "office", "server")
    sign_vars = {}
    for kind in sign_kinds:
        simg = Image.new("RGBA", (sz, sz), (28, 52, 86, 0))
        sd = ImageDraw.Draw(simg)
        # Brushed aluminum outer plate + navy acrylic center
        sd.rectangle([2, 16, 61, 47], fill=(176, 182, 188, 255))
        sd.rectangle([4, 18, 59, 45], fill=(28, 54, 88, 255))
        white = (232, 238, 244, 255)
        accent = (120, 196, 232, 255)
        # Left icon + right clean bar text lines (readable at 64px)
        if kind == "meeting":
            sd.rectangle([8, 24, 22, 36], outline=white, width=2)
            sd.line([(11, 30), (19, 30)], fill=accent, width=2)
        elif kind == "restroom":
            # M / W silhouettes
            sd.ellipse([10, 22, 14, 26], fill=white)
            sd.rectangle([10, 27, 14, 39], fill=white)
            sd.ellipse([18, 22, 22, 26], fill=accent)
            sd.polygon([(20, 27), (17, 39), (23, 39)], fill=accent)
        elif kind == "breakroom":
            # Coffee mug
            sd.rectangle([10, 27, 20, 39], fill=white)
            sd.arc([18, 29, 23, 36], 270, 90, fill=white, width=2)
            sd.line([(13, 22), (13, 25)], fill=accent, width=1)
            sd.line([(17, 22), (17, 25)], fill=accent, width=1)
        elif kind == "archive":
            # Drawer box
            sd.rectangle([9, 23, 22, 40], outline=white, width=2)
            sd.line([(9, 31), (22, 31)], fill=white, width=2)
            sd.line([(13, 27), (18, 27)], fill=accent, width=2)
            sd.line([(13, 35), (18, 35)], fill=accent, width=2)
        elif kind == "office":
            # Briefcase / desk badge
            sd.rectangle([9, 26, 22, 38], outline=white, width=2)
            sd.rectangle([13, 23, 18, 26], outline=white, width=1)
        else:  # server
            sd.rectangle([10, 22, 21, 41], outline=white, width=2)
            sd.point((13, 26), fill=(90, 230, 120, 255))
            sd.point((13, 31), fill=(240, 80, 80, 255))
            sd.point((13, 36), fill=(90, 230, 120, 255))

        # Crisp simulated label bars on right half of plaque
        sd.rectangle([28, 25, 54, 29], fill=white)
        sd.rectangle([28, 33, 48, 36], fill=accent)
        sd.rectangle([28, 39, 40, 41], fill=(168, 182, 198, 255))

        tex_name = f"office_room_sign_{kind}"
        save_tex(tex_name, simg, height_to_normal(noise * 0.06, 1.8),
                 make_spec(sz, np.full((sz, sz), 140.0), metal=120, porosity=6))
        write_json(MODELS / f"{tex_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {"particle": f"{NS}{tex_name}", "tex": f"{NS}{tex_name}"},
            "elements": [{
                "from": [2, 5, 15.1],
                "to": [14, 11, 16],
                "faces": {
                    "north": {"uv": [0, 4, 16, 12], "texture": "#tex"},
                    "south": {"uv": [16, 4, 0, 12], "texture": "#tex"},
                    "east": {"uv": [15, 4, 16, 12], "texture": "#tex"},
                    "west": {"uv": [0, 4, 1, 12], "texture": "#tex"},
                    "up": {"uv": [0, 4, 16, 5], "texture": "#tex"},
                    "down": {"uv": [0, 11, 16, 12], "texture": "#tex"},
                },
            }],
        })
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"{NS}{tex_name}"}
            if rot is not None:
                entry["y"] = rot
            sign_vars[f"facing={f_name},kind={kind}"] = entry
    write_json(BLOCKSTATES / "office_room_sign.json", {"variants": sign_vars})
    flat_item_and_loot("office_room_sign", model_parent=f"{NS}office_room_sign_meeting")

    # Wall clock stuck at 17:00
    cimg = Image.new("RGBA", (sz, sz), (235, 238, 240, 0))
    cd = ImageDraw.Draw(cimg)
    cd.ellipse([6, 6, 57, 57], fill=(56, 60, 66, 255))
    cd.ellipse([10, 10, 53, 53], fill=(242, 244, 246, 255))
    # Hour ticks
    for deg in range(0, 360, 30):
        rad = math.radians(deg)
        x0 = 31.5 + math.cos(rad) * 18
        y0 = 31.5 + math.sin(rad) * 18
        x1 = 31.5 + math.cos(rad) * 20.5
        y1 = 31.5 + math.sin(rad) * 20.5
        cd.line([(x0, y0), (x1, y1)], fill=(64, 68, 74, 255), width=2 if deg % 90 == 0 else 1)
    # Hands fixed at 5:00 (minute hand straight up, hour hand pointing to 5)
    cd.line([(31.5, 31.5), (31.5, 14)], fill=(26, 28, 32, 255), width=2)
    cd.line([(31.5, 31.5), (38.5, 42.5)], fill=(26, 28, 32, 255), width=3)
    # Red second hand stuck at 12
    cd.line([(31.5, 34), (31.5, 13)], fill=(188, 34, 34, 255), width=1)
    cd.ellipse([29, 29, 34, 34], fill=(40, 42, 46, 255))
    save_tex("office_wall_clock", cimg, height_to_normal(noise * 0.05, 1.5),
             make_spec(sz, np.full((sz, sz), 190.0), metal=20, porosity=4))
    write_json(MODELS / "office_wall_clock.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_wall_clock", "tex": f"{NS}office_wall_clock"},
        "elements": [{
            "from": [3, 3, 14.7],
            "to": [13, 13, 16],
            "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                "south": {"uv": [16, 0, 0, 16], "texture": "#tex"},
                "east": {"uv": [0, 0, 2, 16], "texture": "#tex"},
                "west": {"uv": [0, 0, 2, 16], "texture": "#tex"},
                "up": {"uv": [0, 0, 16, 2], "texture": "#tex"},
                "down": {"uv": [0, 0, 16, 2], "texture": "#tex"},
            },
        }],
    })
    write_json(BLOCKSTATES / "office_wall_clock.json", {"variants": facing_variants(f"{NS}office_wall_clock")})
    flat_item_and_loot("office_wall_clock")


# ---------------------------------------------------------------------------
# 6. Restroom Fixtures (Sink, Mirror, Toilet, Urinal, Stall Divider, Stall Door, Wet Sign)
# ---------------------------------------------------------------------------
def build_restroom_fixtures():
    sz = 64
    noise = fbm_noise(4750, sz)

    # Porcelain texture
    porcelain = Image.new("RGBA", (sz, sz), (236, 239, 241, 255))
    porcelain = blend_wear(porcelain, noise, 4.0)
    save_tex("office_porcelain", porcelain, height_to_normal(noise * 0.04, 1.4),
             make_spec(sz, np.full((sz, sz), 196.0), metal=8, porosity=4))

    # Chrome / brushed stainless texture
    chrome = Image.new("RGBA", (sz, sz), (198, 206, 214, 255))
    chrome = blend_wear(chrome, noise, 5.0)
    save_tex("office_chrome", chrome, height_to_normal(noise * 0.05, 1.6),
             make_spec(sz, np.full((sz, sz), 225.0), metal=235, porosity=2))

    # Vanity cabinet front (dark slate laminate)
    cabinet = Image.new("RGBA", (sz, sz), (74, 80, 88, 255))
    cbd = ImageDraw.Draw(cabinet)
    cbd.rectangle([3, 4, 30, 60], outline=(52, 56, 64, 255), width=2)
    cbd.rectangle([33, 4, 60, 60], outline=(52, 56, 64, 255), width=2)
    cbd.rectangle([25, 14, 27, 26], fill=(186, 194, 202, 255))
    cbd.rectangle([36, 14, 38, 26], fill=(186, 194, 202, 255))
    cabinet = blend_wear(cabinet, noise, 5.0)
    save_tex("office_vanity_cabinet", cabinet, height_to_normal(noise * 0.08, 2.0),
             make_spec(sz, np.full((sz, sz), 85.0), metal=16, porosity=14))

    # Quartz counter top with basin drain shadow
    quartz = Image.new("RGBA", (sz, sz), (204, 208, 212, 255))
    quartz = blend_wear(quartz, noise, 7.0)
    save_tex("office_quartz_counter", quartz, height_to_normal(noise * 0.06, 1.6),
             make_spec(sz, np.full((sz, sz), 165.0), metal=10, porosity=8))

    # Water stream texture for running sink
    wstream = Image.new("RGBA", (sz, sz), (132, 186, 216, 170))
    wd = ImageDraw.Draw(wstream)
    for x in range(16, 48, 4):
        wd.line([(x, 0), (x, 63)], fill=(186, 224, 242, 210), width=1)
    save_tex("office_tap_water", wstream, height_to_normal(noise * 0.15, 2.0),
             make_spec(sz, np.full((sz, sz), 235.0), metal=6, porosity=0))

    # Sink Vanity (dry & running)
    for running, m_name in ((False, "office_sink_vanity"), (True, "office_sink_vanity_running")):
        elements = [
            # Vanity cabinet
            make_box_element(0, 0, 3, 16, 12, 16, "#cabinet"),
            # Quartz counter rim around basin
            make_box_element(0, 12, 2, 16, 14.5, 4.2, "#quartz"),
            make_box_element(0, 12, 12.2, 16, 14.5, 16, "#quartz"),
            make_box_element(0, 12, 4.2, 3.0, 14.5, 12.2, "#quartz"),
            make_box_element(13.0, 12, 4.2, 16, 14.5, 12.2, "#quartz"),
            # Recessed porcelain basin bottom & inner walls
            make_box_element(3.0, 11.2, 4.2, 13.0, 12.5, 12.2, "#porcelain"),
            # Backsplash
            make_box_element(0, 14.5, 14.8, 16, 16, 16, "#quartz"),
            # Chrome faucet base & spout (within 0..16 bounds so translucent water auto-UVs never exceed texture)
            make_box_element(7.2, 14.5, 12.6, 8.8, 16.0, 14.0, "#chrome"),
            make_box_element(7.3, 15.2, 9.6, 8.7, 16.0, 13.2, "#chrome"),
            make_box_element(5.4, 14.5, 12.8, 6.6, 15.6, 13.8, "#chrome"),
            make_box_element(9.4, 14.5, 12.8, 10.6, 15.6, 13.8, "#chrome"),
        ]
        if running:
            elements.append(make_box_element(7.5, 12.5, 9.6, 8.5, 15.4, 10.6, "#water"))
            elements.append(make_box_element(3.5, 12.5, 4.6, 12.5, 13.0, 11.8, "#water"))
        write_json(MODELS / f"{m_name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "particle": f"{NS}office_quartz_counter",
                "cabinet": f"{NS}office_vanity_cabinet",
                "quartz": f"{NS}office_quartz_counter",
                "porcelain": f"{NS}office_porcelain",
                "chrome": f"{NS}office_chrome",
                "water": f"{NS}office_tap_water",
            },
            "elements": elements,
        })

    sink_vars = {}
    for run_val, m in (("false", f"{NS}office_sink_vanity"), ("true", f"{NS}office_sink_vanity_running")):
        for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": m}
            if rot is not None:
                entry["y"] = rot
            sink_vars[f"facing={f_name},running={run_val}"] = entry
    write_json(BLOCKSTATES / "office_sink_vanity.json", {"variants": sink_vars})
    flat_item_and_loot("office_sink_vanity")

    # Bathroom Mirror (high-gloss silvered glass + thin brushed aluminum frame)
    mimg = Image.new("RGBA", (sz, sz), (174, 190, 200, 255))
    md = ImageDraw.Draw(mimg)
    md.rectangle([0, 0, 63, 2], fill=(166, 174, 182, 255))
    md.rectangle([0, 61, 63, 63], fill=(166, 174, 182, 255))
    # Subtle diagonal specular reflection & water-spot patina
    for i in range(8, 56):
        if 12 <= i <= 20:
            md.line([(i, 6), (max(4, i - 18), min(58, i + 12))], fill=(214, 228, 236, 255), width=1)
    mimg = blend_wear(mimg, noise, 4.0)
    msmooth = np.full((sz, sz), 238.0, dtype=np.float32)
    msmooth[:3, :] = 150.0
    msmooth[61:, :] = 150.0
    save_tex("office_bathroom_mirror", mimg, height_to_normal(noise * 0.03, 1.0),
             make_spec(sz, msmooth, metal=210, porosity=0))
    write_json(MODELS / "office_bathroom_mirror.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_bathroom_mirror", "tex": f"{NS}office_bathroom_mirror", "frame": f"{NS}office_chrome"},
        "elements": [make_box_element(0, 1, 15.1, 16, 15, 16, "#frame", {"north": {"texture": "#tex"}})],
    })
    write_json(BLOCKSTATES / "office_bathroom_mirror.json", {"variants": facing_variants(f"{NS}office_bathroom_mirror")})
    flat_item_and_loot("office_bathroom_mirror")

    # Toilet (porcelain pedestal, bowl, seat, tank + chrome flush handle)
    write_json(MODELS / "office_toilet.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_porcelain", "porcelain": f"{NS}office_porcelain", "chrome": f"{NS}office_chrome", "water": f"{NS}office_tap_water"},
        "elements": [
            # Base pedestal
            make_box_element(5.0, 0, 5.5, 11.0, 5.5, 13.5, "#porcelain"),
            # Bowl body
            make_box_element(3.8, 5.5, 3.0, 12.2, 8.5, 12.5, "#porcelain"),
            # Bowl rim & water inside
            make_box_element(3.6, 8.5, 2.6, 12.4, 9.6, 4.2, "#porcelain"),
            make_box_element(3.6, 8.5, 10.6, 12.4, 9.6, 12.5, "#porcelain"),
            make_box_element(3.6, 8.5, 4.2, 5.2, 9.6, 10.6, "#porcelain"),
            make_box_element(10.8, 8.5, 4.2, 12.4, 9.6, 10.6, "#porcelain"),
            make_box_element(5.2, 7.6, 4.2, 10.8, 8.3, 10.6, "#water"),
            # Water tank + lid
            make_box_element(3.4, 8.5, 12.2, 12.6, 15.2, 16.0, "#porcelain"),
            make_box_element(3.1, 15.2, 11.9, 12.9, 16.0, 16.0, "#porcelain"),
            # Chrome flush lever
            make_box_element(2.6, 13.5, 13.0, 3.5, 14.3, 14.5, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_toilet.json", {"variants": facing_variants(f"{NS}office_toilet")})
    flat_item_and_loot("office_toilet")

    # Urinal (wall-mounted porcelain basin + chrome flush valve pipe)
    write_json(MODELS / "office_urinal.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_porcelain", "porcelain": f"{NS}office_porcelain", "chrome": f"{NS}office_chrome"},
        "elements": [
            make_box_element(4.0, 5.5, 13.0, 12.0, 14.5, 16.0, "#porcelain"),
            make_box_element(4.0, 4.5, 10.0, 12.0, 6.5, 15.5, "#porcelain"),
            make_box_element(3.8, 6.5, 10.0, 5.2, 13.5, 13.0, "#porcelain"),
            make_box_element(10.8, 6.5, 10.0, 12.2, 13.5, 13.0, "#porcelain"),
            # Top chrome flush valve
            make_box_element(7.3, 14.5, 13.8, 8.7, 16.0, 15.2, "#chrome"),
            make_box_element(7.0, 15.0, 12.8, 9.0, 16.0, 14.2, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_urinal.json", {"variants": facing_variants(f"{NS}office_urinal")})
    flat_item_and_loot("office_urinal")

    # Toilet stall partition material (powder-coated cool gray steel)
    stall_img = Image.new("RGBA", (sz, sz), (144, 150, 158, 255))
    sd = ImageDraw.Draw(stall_img)
    sd.rectangle([0, 0, 63, 2], fill=(124, 130, 138, 255))
    sd.rectangle([0, 61, 63, 63], fill=(124, 130, 138, 255))
    stall_img = blend_wear(stall_img, noise, 6.0)
    save_tex("office_stall_panel", stall_img, height_to_normal(noise * 0.1, 2.0),
             make_spec(sz, np.full((sz, sz), 115.0), metal=165, porosity=6))

    # Stall Divider (axis=x/z, upper=false/true) - floating 3px off floor on lower, stopping at y=11 with chrome headrail on upper
    write_json(MODELS / "office_stall_divider_lower.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_stall_panel", "panel": f"{NS}office_stall_panel"},
        "elements": [make_box_element(7, 3, 0, 9, 16, 16, "#panel")],
    })
    write_json(MODELS / "office_stall_divider_upper.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_stall_panel", "panel": f"{NS}office_stall_panel", "chrome": f"{NS}office_chrome"},
        "elements": [
            make_box_element(7, 0, 0, 9, 10.5, 16, "#panel"),
            make_box_element(6.6, 10.5, 0, 9.4, 12.0, 16, "#chrome"),
        ],
    })
    write_json(BLOCKSTATES / "office_stall_divider.json", {
        "variants": {
            "axis=z,upper=false": {"model": f"{NS}office_stall_divider_lower"},
            "axis=x,upper=false": {"model": f"{NS}office_stall_divider_lower", "y": 90},
            "axis=z,upper=true": {"model": f"{NS}office_stall_divider_upper"},
            "axis=x,upper=true": {"model": f"{NS}office_stall_divider_upper", "y": 90},
        }
    })
    flat_item_and_loot("office_stall_divider", model_parent=f"{NS}office_stall_divider_lower")

    # Stall Door (closed/open x lower/upper x locked/unlocked)
    for open_flag in (False, True):
        for upper_flag in (False, True):
            for locked_flag in (False, True):
                y0 = 0 if upper_flag else 3
                y1 = 10.5 if upper_flag else 16
                sfx = f"{'open' if open_flag else 'closed'}_{'upper' if upper_flag else 'lower'}{'_locked' if locked_flag else ''}"
                elements = []
                # Door stile pillars on edges + top headrail on upper
                elements.append(make_box_element(0, 0, 6.8, 1.5, 10.5 if upper_flag else 16, 9.2, "#panel"))
                elements.append(make_box_element(14.5, 0, 6.8, 16, 10.5 if upper_flag else 16, 9.2, "#panel"))
                if upper_flag:
                    elements.append(make_box_element(0, 10.5, 6.6, 16, 12.0, 9.4, "#chrome"))
                if not open_flag:
                    elements.append(make_box_element(1.7, y0, 7.2, 14.3, y1, 8.8, "#panel"))
                    if not upper_flag:
                        # Latch on inside/outside
                        latch_tex = "#locked" if locked_flag else "#chrome"
                        elements.append(make_box_element(12.2, 11.5, 6.7, 14.0, 13.5, 9.3, latch_tex))
                else:
                    elements.append(make_box_element(1.5, y0, 8.0, 3.1, y1, 16.0, "#panel"))
                write_json(MODELS / f"office_stall_door_{sfx}.json", {
                    "parent": "minecraft:block/block",
                    "textures": {
                        "particle": f"{NS}office_stall_panel",
                        "panel": f"{NS}office_stall_panel",
                        "chrome": f"{NS}office_chrome",
                        "locked": f"{NS}office_wet_sign_red",
                    },
                    "elements": elements,
                })

    # Small red latch accent texture
    red_latch = Image.new("RGBA", (16, 16), (178, 34, 34, 255))
    save_tex("office_wet_sign_red", red_latch,
             height_to_normal(np.zeros((16, 16), dtype=np.float32), 1.0),
             make_spec(16, np.full((16, 16), 140.0), metal=120, porosity=8))

    door_vars = {}
    for open_flag in (False, True):
        for upper_flag in (False, True):
            for locked_flag in (False, True):
                sfx = f"{'open' if open_flag else 'closed'}_{'upper' if upper_flag else 'lower'}{'_locked' if locked_flag else ''}"
                m = f"{NS}office_stall_door_{sfx}"
                ov = "true" if open_flag else "false"
                uv = "true" if upper_flag else "false"
                lv = "true" if locked_flag else "false"
                for f_name, rot in (("north", None), ("east", 90), ("south", 180), ("west", 270)):
                    entry = {"model": m}
                    if rot is not None:
                        entry["y"] = rot
                    door_vars[f"facing={f_name},locked={lv},open={ov},upper={uv}"] = entry
    write_json(BLOCKSTATES / "office_stall_door.json", {"variants": door_vars})
    flat_item_and_loot("office_stall_door", model_parent=f"{NS}office_stall_door_closed_lower")

    # Yellow A-frame Wet Floor Sign
    wfs = Image.new("RGBA", (sz, sz), (234, 190, 28, 255))
    wd = ImageDraw.Draw(wfs)
    wd.rectangle([0, 0, 63, 4], fill=(208, 166, 20, 255))
    wd.rectangle([28, 3, 36, 8], fill=(42, 42, 44, 255))
    # Red warning triangle + slipping figure silhouette
    wd.polygon([(32, 12), (16, 36), (48, 36)], outline=(186, 30, 26, 255), width=3)
    wd.ellipse([30, 19, 34, 23], fill=(28, 28, 30, 255))
    wd.line([(32, 24), (27, 31), (22, 33)], fill=(28, 28, 30, 255), width=2)
    wd.line([(31, 28), (37, 33)], fill=(28, 28, 30, 255), width=2)
    # Dark bar lines ("CAUTION / WET FLOOR")
    wd.rectangle([14, 42, 50, 46], fill=(28, 28, 30, 255))
    wd.rectangle([18, 49, 46, 52], fill=(28, 28, 30, 255))
    wfs = blend_wear(wfs, noise, 6.0)
    save_tex("office_wet_floor_sign", wfs, height_to_normal(noise * 0.08, 1.8),
             make_spec(sz, np.full((sz, sz), 110.0), metal=8, porosity=10))
    write_json(MODELS / "office_wet_floor_sign.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": f"{NS}office_wet_floor_sign", "tex": f"{NS}office_wet_floor_sign"},
        "elements": [
            {
                "from": [4.0, 0.0, 6.2],
                "to": [12.0, 12.0, 7.2],
                "rotation": {"origin": [8, 12, 8], "axis": "x", "angle": 18},
                "faces": {d: {"texture": "#tex"} for d in ("north", "south", "east", "west", "up", "down")},
            },
            {
                "from": [4.0, 0.0, 8.8],
                "to": [12.0, 12.0, 9.8],
                "rotation": {"origin": [8, 12, 8], "axis": "x", "angle": -18},
                "faces": {d: {"texture": "#tex"} for d in ("north", "south", "east", "west", "up", "down")},
            },
        ],
    })
    write_json(BLOCKSTATES / "office_wet_floor_sign.json", {"variants": facing_variants(f"{NS}office_wet_floor_sign")})
    flat_item_and_loot("office_wet_floor_sign")


def main():
    build_tile_surfaces()
    build_whiteboard_and_projector()
    build_tables_and_desks()
    build_cubicle_panels()
    build_blinds_signs_clock()
    build_restroom_fixtures()
    print("Generated Level 4 Phase 1 assets successfully.")


if __name__ == "__main__":
    main()
