#!/usr/bin/env python3
"""Phase 1 upgrade asset generator for Level 13_fd ("The Illusion Greenhouse").

Generates 10 new l13f_ botanical, florist & industrial grate blocks with dual
base + realistic labPBR (_n / _s) textures, blockstates, [0..16] block/item models,
initial loot-table stubs, and bilingual en_us/zh_tw lang entries.

Strictly uses CC0 textures from tools/.cache/ambientcg/ plus procedural PIL/NumPy.
Zero Fandom wiki images. Safely re-runnable; does not touch make_level13_fd_assets.py,
make_level13_fd_audio.py, or make_level13_fd_lang.py.

Usage:
    py -I tools/make_level13_fd_upgrade_p1.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools/.cache/ambientcg"
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
LOOT_DIR = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
REAL_TEX = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level13_fd"
STD_TEX = ASSETS / "textures/block/level13_fd"
BLOCKSTATES = ASSETS / "blockstates"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
ITEMS = ASSETS / "items"
LANG_EN = ASSETS / "lang/en_us.json"
LANG_ZH = ASSETS / "lang/zh_tw.json"

NS = "noclip_backrooms"
BLK = f"{NS}:block/level13_fd"
MOD = f"{NS}:block"

LANG_ADDITIONS_EN = {
    "block.noclip_backrooms.l13f_hanging_vine": "Hanging Greenhouse Vines",
    "block.noclip_backrooms.l13f_hanging_basket": "Hanging Flower Basket",
    "block.noclip_backrooms.l13f_flower_arch": "Floral Arch Garland",
    "block.noclip_backrooms.l13f_tall_fern": "Tall Greenhouse Fern",
    "block.noclip_backrooms.l13f_rose_cluster": "Pastel Rose Cluster",
    "block.noclip_backrooms.l13f_hydrangea_bush": "Hydrangea Bush",
    "block.noclip_backrooms.l13f_steel_grate": "Industrial Steel Grate",
    "block.noclip_backrooms.l13f_shop_counter": "Florist Wrapping Counter",
    "block.noclip_backrooms.l13f_empty_vase": "Empty Glass Vase",
    "block.noclip_backrooms.l13f_watering_can": "Copper Watering Can",
}

LANG_ADDITIONS_ZH = {
    "block.noclip_backrooms.l13f_hanging_vine": "垂掛溫室藤蔓",
    "block.noclip_backrooms.l13f_hanging_basket": "懸吊花籃",
    "block.noclip_backrooms.l13f_flower_arch": "溫室花藝拱條",
    "block.noclip_backrooms.l13f_tall_fern": "高大溫室蕨樹",
    "block.noclip_backrooms.l13f_rose_cluster": "柔粉玫瑰花叢",
    "block.noclip_backrooms.l13f_hydrangea_bush": "繡球花叢",
    "block.noclip_backrooms.l13f_steel_grate": "工業暗鋼格柵",
    "block.noclip_backrooms.l13f_shop_counter": "花店木質櫃檯",
    "block.noclip_backrooms.l13f_empty_vase": "空玻璃花瓶",
    "block.noclip_backrooms.l13f_watering_can": "長嘴銅製澆水壺",
}

NEW_BLOCK_IDS = [
    "l13f_hanging_vine",
    "l13f_hanging_basket",
    "l13f_flower_arch",
    "l13f_tall_fern",
    "l13f_rose_cluster",
    "l13f_hydrangea_bush",
    "l13f_steel_grate",
    "l13f_shop_counter",
    "l13f_empty_vase",
    "l13f_watering_can",
]


def ensure_dirs() -> None:
    for d in (REAL_TEX, STD_TEX, BLOCKSTATES, MODELS_BLOCK, MODELS_ITEM, ITEMS, LOOT_DIR):
        d.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def find_map(name: str, suffix: str) -> Path | None:
    folder = CACHE / name
    if not folder.is_dir():
        return None
    for p in folder.rglob(f"*_{suffix}.*"):
        if p.suffix.lower() in (".jpg", ".jpeg", ".png"):
            return p
    return None


def flat_normal(h: int, w: int) -> np.ndarray:
    nrm = np.zeros((h, w, 3), dtype=np.float32)
    nrm[..., 0] = 0.5
    nrm[..., 1] = 0.5
    nrm[..., 2] = 1.0
    return nrm


def load_cc0(name: str, size: int, tint: tuple[float, float, float] = (1.0, 1.0, 1.0),
             crop_shift: tuple[int, int] = (0, 0), bright: float = 1.0,
             sat: float = 1.0) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    col_p = find_map(name, "Color")
    nrm_p = find_map(name, "NormalGL") or find_map(name, "NormalDX")
    rgh_p = find_map(name, "Roughness")
    if col_p is None:
        rng = np.random.default_rng(abs(hash(name)) & 0xFFFFFFFF)
        base = rng.normal(0.55, 0.05, (size, size, 3)).clip(0.0, 1.0).astype(np.float32)
        nrm = flat_normal(size, size)
        rgh = np.full((size, size), 0.72, dtype=np.float32)
    else:
        col_img = Image.open(col_p).convert("RGB")
        cw, ch = col_img.size
        sx, sy = crop_shift
        if sx or sy:
            arr_full = np.asarray(col_img, dtype=np.uint8)
            arr_full = np.roll(np.roll(arr_full, sx % cw, axis=1), sy % ch, axis=0)
            col_img = Image.fromarray(arr_full, "RGB")
        base = np.asarray(col_img.resize((size, size), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
        if nrm_p:
            n_img = Image.open(nrm_p).convert("RGB")
            if sx or sy:
                na = np.asarray(n_img, dtype=np.uint8)
                na = np.roll(np.roll(na, sx % cw, axis=1), sy % ch, axis=0)
                n_img = Image.fromarray(na, "RGB")
            nrm = np.asarray(n_img.resize((size, size), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
        else:
            nrm = flat_normal(size, size)
        if rgh_p:
            r_img = Image.open(rgh_p).convert("L")
            if sx or sy:
                ra = np.asarray(r_img, dtype=np.uint8)
                ra = np.roll(np.roll(ra, sx % cw, axis=1), sy % ch, axis=0)
                r_img = Image.fromarray(ra, "L")
            rgh = np.asarray(r_img.resize((size, size), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
        else:
            rgh = np.full((size, size), 0.72, dtype=np.float32)

    if sat != 1.0:
        lum = base[..., 0] * 0.299 + base[..., 1] * 0.587 + base[..., 2] * 0.114
        base = lum[..., None] + (base - lum[..., None]) * sat
    base = np.clip(base * np.array(tint, dtype=np.float32) * bright, 0.0, 1.0)
    return base, nrm, rgh


def make_specular(rgh: np.ndarray, f0: float = 0.04, porosity: float = 0.18,
                  emissive: np.ndarray | None = None) -> np.ndarray:
    h, w = rgh.shape
    spec = np.zeros((h, w, 4), dtype=np.uint8)
    spec[..., 0] = np.clip((1.0 - rgh) * 255.0, 0, 255).astype(np.uint8)
    spec[..., 1] = np.full((h, w), int(np.clip(f0 * 255.0, 0, 255)), dtype=np.uint8)
    spec[..., 2] = np.full((h, w), int(np.clip(porosity * 255.0, 0, 255)), dtype=np.uint8)
    if emissive is not None:
        spec[..., 3] = np.clip(emissive * 255.0, 0, 254).astype(np.uint8)
    else:
        spec[..., 3] = 255
    return spec


def make_normal_rgba(nrm: np.ndarray, ao: float = 0.92) -> np.ndarray:
    h, w, _ = nrm.shape
    out = np.zeros((h, w, 4), dtype=np.uint8)
    out[..., 0] = np.clip(nrm[..., 0] * 255.0, 0, 255).astype(np.uint8)
    out[..., 1] = np.clip(nrm[..., 1] * 255.0, 0, 255).astype(np.uint8)
    out[..., 2] = np.full((h, w), int(np.clip(ao * 255.0, 0, 255)), dtype=np.uint8)
    out[..., 3] = 220
    return out


def save_pbr(name: str, rgba: np.ndarray, nrm: np.ndarray, rgh: np.ndarray,
             f0: float = 0.04, porosity: float = 0.18,
             emissive: np.ndarray | None = None, ao: float = 0.92,
             alpha_mode: bool = False, cutout_binary: bool = False) -> None:
    if rgba.dtype != np.uint8:
        arr = np.clip(rgba * 255.0, 0, 255).astype(np.uint8)
    else:
        arr = rgba
    if cutout_binary and arr.ndim == 3 and arr.shape[2] == 4:
        arr = arr.copy()
        arr[..., 3] = np.where(arr[..., 3] >= 128, 255, 0).astype(np.uint8)
    mode = "RGBA" if (alpha_mode or arr.shape[2] == 4) else "RGB"
    img = Image.fromarray(arr, mode)
    img.save(STD_TEX / f"{name}.png")
    img.save(REAL_TEX / f"{name}.png")
    Image.fromarray(make_normal_rgba(nrm, ao=ao), "RGBA").save(REAL_TEX / f"{name}_n.png")
    Image.fromarray(make_specular(rgh, f0=f0, porosity=porosity, emissive=emissive), "RGBA").save(REAL_TEX / f"{name}_s.png")


def write_item_files(bid: str, generated_tex: str | None = None) -> None:
    if generated_tex is not None:
        write_json(MODELS_ITEM / f"{bid}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{BLK}/{generated_tex}"},
        })
    else:
        write_json(MODELS_ITEM / f"{bid}.json", {"parent": f"{MOD}/{bid}"})
    write_json(ITEMS / f"{bid}.json", {
        "model": {"type": "minecraft:model", "model": f"{NS}:item/{bid}"},
    })


def write_simple_block(bid: str, model: dict, item_tex: str | None = None) -> None:
    write_json(MODELS_BLOCK / f"{bid}.json", model)
    write_json(BLOCKSTATES / f"{bid}.json", {"variants": {"": {"model": f"{MOD}/{bid}"}}})
    write_item_files(bid, generated_tex=item_tex)


def write_faced_block(bid: str, model: dict, item_tex: str | None = None) -> None:
    write_json(MODELS_BLOCK / f"{bid}.json", model)
    write_json(BLOCKSTATES / f"{bid}.json", {
        "variants": {
            "facing=north": {"model": f"{MOD}/{bid}"},
            "facing=east": {"model": f"{MOD}/{bid}", "y": 90},
            "facing=south": {"model": f"{MOD}/{bid}", "y": 180},
            "facing=west": {"model": f"{MOD}/{bid}", "y": 270},
        },
    })
    write_item_files(bid, generated_tex=item_tex)


def all_faces(tex: str) -> dict:
    return {f: {"texture": tex} for f in ("north", "south", "east", "west", "up", "down")}


def build_steel_grate() -> None:
    # Full-face 128x128 industrial dark steel grate with riveted perimeter and transparent cutout slots
    S = 128
    base, nrm, rgh = load_cc0("Metal032", S, tint=(0.64, 0.68, 0.66), bright=0.72, sat=0.28)
    rgb = np.clip(base * 255.0, 0, 255).astype(np.uint8)
    rgba = np.zeros((S, S, 4), dtype=np.uint8)
    # Build cutout mask: thick border frame, horizontal & vertical industrial slats
    mask = np.zeros((S, S), dtype=bool)
    mask[:10, :] = True
    mask[-10:, :] = True
    mask[:, :10] = True
    mask[:, -10:] = True
    for x0 in (30, 60, 90):
        mask[:, x0:x0 + 8] = True
    for y0 in (28, 60, 92):
        mask[y0:y0 + 7, :] = True
    rgba[mask, :3] = rgb[mask]
    rgba[mask, 3] = 255
    img = Image.fromarray(rgba, "RGBA")
    d = ImageDraw.Draw(img, "RGBA")
    # Crisp bevel highlights & subtle rivets
    d.rectangle([0, 0, S - 1, S - 1], outline=(40, 44, 42, 255), width=2)
    d.rectangle([9, 9, S - 10, S - 10], outline=(108, 118, 114, 255), width=1)
    for rx in (5, S - 6):
        for ry in (5, 32, 64, 96, S - 6):
            d.ellipse([rx - 2, ry - 2, rx + 2, ry + 2], fill=(138, 146, 142, 255), outline=(34, 38, 36, 255))
    save_pbr("l13f_steel_grate", np.asarray(img, np.uint8), nrm, np.clip(rgh * 0.85, 0.15, 0.85),
             f0=0.42, porosity=0.05, alpha_mode=True, cutout_binary=True)
    write_simple_block("l13f_steel_grate", {
        "parent": "minecraft:block/cube_all",
        "render_type": "cutout",
        "textures": {"all": f"{BLK}/l13f_steel_grate"},
    }, item_tex="l13f_steel_grate")


def build_shop_counter() -> None:
    # Full-face 128x128 warm honey-oak florist wrapping counter with ivory stone countertop
    S = 128
    wood, wn, wr = load_cc0("Wood051", S, tint=(0.98, 0.86, 0.68), bright=1.42, sat=0.68)
    wood = np.clip(wood * 0.56 + np.array([0.60, 0.45, 0.30], dtype=np.float32) * 0.44, 0.0, 1.0)
    w_img = Image.fromarray((wood * 255).astype(np.uint8), "RGB")
    wd = ImageDraw.Draw(w_img)
    # Recessed decorative wainscoting frame & brushed brass pulls
    wd.rectangle([6, 18, S - 7, S - 10], outline=(82, 56, 36), width=4)
    wd.rectangle([16, 28, S // 2 - 6, 62], outline=(104, 72, 46), width=3)
    wd.rectangle([S // 2 + 6, 28, S - 17, 62], outline=(104, 72, 46), width=3)
    wd.rectangle([16, 70, S // 2 - 6, S - 18], outline=(104, 72, 46), width=3)
    wd.rectangle([S // 2 + 6, 70, S - 17, S - 18], outline=(104, 72, 46), width=3)
    # Warm brass drawer pulls
    wd.rectangle([S // 2 - 18, 42, S // 2 - 10, 47], fill=(208, 178, 108))
    wd.rectangle([S // 2 + 10, 42, S // 2 + 18, 47], fill=(208, 178, 108))
    save_pbr("l13f_shop_counter_front", np.asarray(w_img, np.float32) / 255.0, wn, wr, f0=0.04, porosity=0.28)

    top, tn, tr = load_cc0("Tiles107", S, tint=(0.95, 0.93, 0.87), bright=0.92, sat=0.25)
    top = np.clip(top * 0.58 + np.array([0.82, 0.80, 0.74], dtype=np.float32) * 0.42, 0.0, 1.0)
    save_pbr("l13f_shop_counter_top", top, tn, np.clip(tr * 0.7, 0.15, 0.7), f0=0.07, porosity=0.08)

    write_faced_block("l13f_shop_counter", {
        "textures": {
            "front": f"{BLK}/l13f_shop_counter_front",
            "side": f"{BLK}/l13f_shop_wood_wall",
            "top": f"{BLK}/l13f_shop_counter_top",
            "particle": f"{BLK}/l13f_shop_counter_front",
        },
        "elements": [
            {"from": [0, 0, 1], "to": [16, 2, 15], "faces": all_faces("#side")},
            {"from": [0, 2, 0.5], "to": [16, 14, 15.5], "faces": {
                "north": {"texture": "#front"}, "south": {"texture": "#side"},
                "east": {"texture": "#side"}, "west": {"texture": "#side"},
                "up": {"texture": "#top"}, "down": {"texture": "#side"},
            }},
            {"from": [0, 14, 0], "to": [16, 16, 16], "faces": {
                "north": {"texture": "#top"}, "south": {"texture": "#top"},
                "east": {"texture": "#top"}, "west": {"texture": "#top"},
                "up": {"texture": "#top"}, "down": {"texture": "#side"},
            }},
        ],
    })


def _draw_vine_strand(d: ImageDraw.ImageDraw, rng: np.random.Generator, sx: int, y_start: int,
                      y_end: int, step: int, sway_amp: float, sway_freq: float,
                      leaf_rx: int, leaf_ry: int, base_rgb: tuple[int, int, int],
                      bloom_palette: list[tuple[int, int, int]] | None = None,
                      bloom_prob: float = 0.0, pearls: bool = False) -> None:
    prev = (sx, y_start)
    for idx, y in enumerate(range(y_start + max(2, step // 2), y_end + 1, step)):
        nx = int(np.clip(sx + round(math.sin(y * sway_freq + sx * 0.37) * sway_amp), 3, 60))
        d.line([prev, (nx, y)], fill=(max(16, base_rgb[0] - 18), max(40, base_rgb[1] - 28), max(18, base_rgb[2] - 14), 255), width=2)
        side = -1 if idx % 2 == 0 else 1
        r = int(np.clip(base_rgb[0] + rng.integers(-12, 16), 24, 150))
        g = int(np.clip(base_rgb[1] + rng.integers(-18, 26), 60, 210))
        b = int(np.clip(base_rgb[2] + rng.integers(-10, 14), 22, 120))
        outline = (max(12, r - 30), max(28, g - 44), max(12, b - 24), 255)
        if pearls:
            # Rounded cascading string-of-pearls beads & clusters
            d.ellipse([nx + side * 2 - leaf_rx, y - leaf_ry, nx + side * 2 + leaf_rx, y + leaf_ry],
                      fill=(min(255, r + 14), min(255, g + 22), min(255, b + 10), 255), outline=outline)
            d.ellipse([nx - side * 2 - 2, y - 2, nx - side * 2 + 2, y + 2],
                      fill=(min(255, r + 32), min(255, g + 36), min(255, b + 20), 255))
        else:
            ox = nx + side * (leaf_rx - 1)
            d.ellipse([ox - leaf_rx, y - leaf_ry, ox + leaf_rx, y + leaf_ry], fill=(r, g, b, 255), outline=outline)
            # Subtle inner leaf highlight
            d.point((ox - 1, y - 1), fill=(min(255, r + 32), min(255, g + 34), min(255, b + 24), 255))
            if idx % 2 == 0 and y < y_end - 4:
                ox2 = nx - side * max(2, leaf_rx - 2)
                d.ellipse([ox2 - max(2, leaf_rx - 1), y - max(2, leaf_ry - 1),
                           ox2 + max(2, leaf_rx - 1), y + max(2, leaf_ry - 1)],
                          fill=(min(255, r + 14), min(255, g + 20), min(255, b + 8), 255), outline=outline)
        if bloom_palette and rng.random() < bloom_prob and y > y_start + 5:
            col = bloom_palette[int(rng.integers(0, len(bloom_palette)))]
            bx = nx + side * 3
            d.ellipse([bx - 3, y - 3, bx + 3, y + 3], fill=col + (255,), outline=(86, 98, 72, 255))
            d.ellipse([bx - 1, y - 1, bx + 1, y + 1], fill=(248, 224, 132, 255))
        prev = (nx, y)


def _vine_cross_elements(mode: str = "plus") -> list[dict]:
    if mode == "x":
        return [
            {
                "from": [0.5, 0, 8], "to": [15.5, 16, 8], "shade": False,
                "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45},
                "faces": {
                    "north": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                    "south": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                },
            },
            {
                "from": [8, 0, 0.5], "to": [8, 16, 15.5], "shade": False,
                "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45},
                "faces": {
                    "east": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                    "west": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                },
            },
        ]
    if mode == "offset":
        return [
            {"from": [1, 0, 6.5], "to": [15, 16, 6.5], "shade": False, "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#tex"},
            }},
            {"from": [9.5, 0, 1], "to": [9.5, 16, 15], "shade": False, "faces": {
                "east": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                "west": {"uv": [0, 0, 16, 16], "texture": "#tex"},
            }},
        ]
    return [
        {"from": [1, 0, 8], "to": [15, 16, 8], "shade": False, "faces": {
            "north": {"uv": [0, 0, 16, 16], "texture": "#tex"},
            "south": {"uv": [0, 0, 16, 16], "texture": "#tex"},
        }},
        {"from": [8, 0, 1], "to": [8, 16, 15], "shade": False, "faces": {
            "east": {"uv": [0, 0, 16, 16], "texture": "#tex"},
            "west": {"uv": [0, 0, 16, 16], "texture": "#tex"},
        }},
    ]


def _save_vine_variant(name: str, img: Image.Image, cross_mode: str = "plus") -> None:
    P = img.size[0]
    save_pbr(name, np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.58, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    write_json(MODELS_BLOCK / f"{name}.json", {
        "render_type": "cutout",
        "textures": {"tex": f"{BLK}/{name}", "particle": f"{BLK}/{name}"},
        "elements": _vine_cross_elements(cross_mode),
    })


def build_hanging_vine() -> None:
    P = 64
    pastel = [(244, 174, 198), (252, 244, 222), (202, 186, 242)]
    # 5 single-block (part=0) variants with distinct silhouette & length
    # _0: short tender sprouts (~45% block height)
    img0 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng0 = np.random.default_rng(130100)
    d0 = ImageDraw.Draw(img0, "RGBA")
    for sx, ln in ((16, 24), (32, 30), (48, 22)):
        _draw_vine_strand(d0, rng0, sx, 0, ln, 5, 2.0, 0.22, 4, 3, (74, 146, 62))
    _save_vine_variant("l13f_hanging_vine_0", img0, "plus")

    # _1: medium asymmetric ivy (varied deep & sage green)
    img1 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng1 = np.random.default_rng(130101)
    d1 = ImageDraw.Draw(img1, "RGBA")
    for sx, ln in ((12, 38), (28, 52), (46, 44)):
        _draw_vine_strand(d1, rng1, sx, 0, ln, 5, 2.8, 0.16, 4, 4, (54, 114, 48))
    _save_vine_variant("l13f_hanging_vine_1", img1, "plus")

    # _2: flowering wedding vine (tiny pastel blossoms)
    img2 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng2 = np.random.default_rng(130102)
    d2 = ImageDraw.Draw(img2, "RGBA")
    for sx, ln in ((10, 48), (24, 58), (40, 46), (54, 54)):
        _draw_vine_variant_rgb = (56, 120, 54)
        _draw_vine_strand(d2, rng2, sx, 0, ln, 5, 2.4, 0.18, 4, 3, _draw_vine_variant_rgb, pastel, 0.34)
    _save_vine_variant("l13f_hanging_vine_2", img2, "plus")

    # _3: weeping willow slender strands (45-deg X-cross geometry)
    img3 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng3 = np.random.default_rng(130103)
    d3 = ImageDraw.Draw(img3, "RGBA")
    for sx, ln in ((8, 46), (20, 60), (32, 54), (44, 62), (56, 44)):
        _draw_vine_strand(d3, rng3, sx, 0, ln, 4, 2.2, 0.14, 2, 4, (78, 138, 66))
    _save_vine_variant("l13f_hanging_vine_3", img3, "x")

    # _4: lush string-of-pearls / dense cluster (offset cross planes)
    img4 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng4 = np.random.default_rng(130104)
    d4 = ImageDraw.Draw(img4, "RGBA")
    for sx, ln in ((10, 50), (22, 60), (36, 48), (48, 56), (57, 40)):
        _draw_vine_strand(d4, rng4, sx, 0, ln, 6, 2.6, 0.20, 4, 4, (64, 134, 62), pearls=True)
    _save_vine_variant("l13f_hanging_vine_4", img4, "offset")

    # Base fallback texture/model/item icon (reuse flowering vine _2)
    save_pbr("l13f_hanging_vine", np.asarray(img2, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.58, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    write_json(MODELS_BLOCK / "l13f_hanging_vine.json", {
        "render_type": "cutout",
        "textures": {"tex": f"{BLK}/l13f_hanging_vine", "particle": f"{BLK}/l13f_hanging_vine"},
        "elements": _vine_cross_elements("plus"),
    })
    write_item_files("l13f_hanging_vine", generated_tex="l13f_hanging_vine")

    # 3 full-height upper-body (part=1) variants running seamlessly y=0..63
    img_u0 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng_u0 = np.random.default_rng(130200)
    du0 = ImageDraw.Draw(img_u0, "RGBA")
    for sx in (12, 26, 40, 52):
        _draw_vine_strand(du0, rng_u0, sx, 0, 63, 5, 2.4, 0.16, 4, 4, (50, 108, 46))
    _save_vine_variant("l13f_hanging_vine_upper_0", img_u0, "plus")

    img_u1 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng_u1 = np.random.default_rng(130201)
    du1 = ImageDraw.Draw(img_u1, "RGBA")
    for sx in (10, 24, 38, 52):
        _draw_vine_strand(du1, rng_u1, sx, 0, 63, 5, 2.2, 0.17, 4, 3, (56, 118, 54), pastel, 0.30)
    _save_vine_variant("l13f_hanging_vine_upper_1", img_u1, "plus")

    img_u2 = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    rng_u2 = np.random.default_rng(130202)
    du2 = ImageDraw.Draw(img_u2, "RGBA")
    for sx in (8, 20, 32, 44, 56):
        _draw_vine_strand(du2, rng_u2, sx, 0, 63, 4, 2.0, 0.14, 2, 4, (74, 136, 62))
    _save_vine_variant("l13f_hanging_vine_upper_2", img_u2, "x")

    # 4 tapered lower-tip (part=2) variants anchored at y=0 with varied drop lengths
    tip_specs = [
        ("l13f_hanging_vine_tip_0", 130300, [(14, 20), (30, 22), (48, 16)], 5, 4, 3, (54, 114, 48), None, 0.0, "plus"),
        ("l13f_hanging_vine_tip_1", 130301, [(12, 30), (26, 36), (42, 26), (52, 22)], 5, 4, 3, (58, 122, 54), pastel, 0.38, "plus"),
        ("l13f_hanging_vine_tip_2", 130302, [(10, 34), (24, 48), (38, 40), (52, 28)], 4, 2, 4, (76, 140, 66), None, 0.0, "x"),
        ("l13f_hanging_vine_tip_3", 130303, [(16, 46), (30, 58), (46, 42)], 5, 3, 4, (62, 130, 58), pastel, 0.18, "offset"),
    ]
    for name, seed, strands, step, lrx, lry, rgb, bpal, bprob, cmode in tip_specs:
        timg = Image.new("RGBA", (P, P), (0, 0, 0, 0))
        trng = np.random.default_rng(seed)
        td = ImageDraw.Draw(timg, "RGBA")
        for sx, ln in strands:
            _draw_vine_strand(td, trng, sx, 0, ln, step, 2.2, 0.16, lrx, lry, rgb, bpal, bprob)
        _save_vine_variant(name, timg, cmode)

    rots = (0, 90, 180, 270)
    write_json(BLOCKSTATES / "l13f_hanging_vine.json", {
        "variants": {
            "part=0": [
                {"model": f"{MOD}/l13f_hanging_vine_{i}", "y": rot, "weight": (3 if i in (1, 2) else 2)}
                for i in range(5) for rot in rots
            ],
            "part=1": [
                {"model": f"{MOD}/l13f_hanging_vine_upper_{i}", "y": rot}
                for i in range(3) for rot in rots
            ],
            "part=2": [
                {"model": f"{MOD}/l13f_hanging_vine_tip_{i}", "y": rot}
                for i in range(4) for rot in rots
            ],
        },
    })


def _make_basket_blooms_tex(name: str, blooms: list[tuple[int, int, int, tuple[int, int, int]]],
                            ivy_drops: list[tuple[int, int]]) -> np.ndarray:
    P = 64
    fl = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fl, "RGBA")
    for x in range(8, 57, 6):
        fd.ellipse([x - 6, 26, x + 6, 46], fill=(54, 118, 52, 255), outline=(32, 72, 32, 255))
    for tx, ty in ivy_drops:
        fd.line([(tx, 34), (tx, ty)], fill=(44, 96, 42, 255), width=2)
        fd.ellipse([tx - 3, ty - 3, tx + 3, ty + 3], fill=(72, 140, 62, 255), outline=(32, 70, 32, 255))
    for bx, by, r, col in blooms:
        fd.ellipse([bx - r, by - r, bx + r, by + r], fill=col + (255,), outline=(86, 108, 76, 255))
        fd.ellipse([bx - 2, by - 2, bx + 2, by + 2], fill=(248, 224, 128, 255))
    fd.line([(16, 0), (24, 22)], fill=(76, 82, 80, 255), width=2)
    fd.line([(48, 0), (40, 22)], fill=(76, 82, 80, 255), width=2)
    arr = np.asarray(fl, np.uint8)
    save_pbr(name, arr, flat_normal(P, P),
             np.full((P, P), 0.55, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    return arr


def build_hanging_basket() -> None:
    P = 64
    wk, wkn, wkr = load_cc0("Wood066", P, tint=(0.94, 0.78, 0.56), bright=1.22, sat=0.72)
    w_img = Image.fromarray((wk * 255).astype(np.uint8), "RGB")
    wd = ImageDraw.Draw(w_img)
    for y in range(4, P, 8):
        wd.line([(0, y), (P, y)], fill=(96, 68, 42), width=2)
    for x in range(4, P, 10):
        wd.line([(x, 0), (x, P)], fill=(116, 84, 52), width=1)
    save_pbr("l13f_basket_wicker", np.asarray(w_img, np.float32) / 255.0, wkn, wkr, f0=0.03, porosity=0.45)

    # 3 distinct hanging heights & floral palettes
    specs = [
        (0, 5.0, [
            (18, 22, 8, (244, 174, 198)), (32, 16, 9, (252, 244, 222)),
            (46, 22, 8, (198, 182, 240)), (25, 29, 7, (255, 206, 218)), (39, 29, 7, (176, 214, 244)),
        ], [(8, 52), (14, 58), (50, 56), (56, 48)]),
        (1, 7.5, [
            (16, 22, 8, (166, 208, 244)), (32, 15, 9, (248, 250, 242)),
            (48, 22, 8, (188, 226, 248)), (24, 29, 7, (212, 224, 250)), (40, 29, 7, (112, 172, 108)),
        ], [(10, 48), (18, 54), (46, 52), (54, 46)]),
        (2, 2.5, [
            (17, 21, 8, (246, 192, 164)), (32, 16, 9, (240, 158, 178)),
            (47, 21, 8, (252, 232, 198)), (25, 29, 7, (250, 198, 182)), (39, 29, 7, (244, 212, 204)),
        ], [(7, 60), (14, 62), (24, 54), (40, 56), (50, 62), (57, 56)]),
    ]
    base_arr = None
    for idx, bowl_y0, blooms, ivies in specs:
        tex_name = f"l13f_hanging_basket_blooms_{idx}"
        arr = _make_basket_blooms_tex(tex_name, blooms, ivies)
        if idx == 0:
            base_arr = arr
        bloom_y0 = max(0.0, bowl_y0 - 3.0)
        bloom_y1 = min(16.0, bowl_y0 + 10.0)
        write_json(MODELS_BLOCK / f"l13f_hanging_basket_{idx}.json", {
            "render_type": "cutout",
            "textures": {
                "wicker": f"{BLK}/l13f_basket_wicker",
                "blooms": f"{BLK}/{tex_name}",
                "chain": f"{BLK}/l13f_steel_frame",
                "particle": f"{BLK}/l13f_basket_wicker",
            },
            "elements": [
                {"from": [7.5, bowl_y0 + 6.0, 7.5], "to": [8.5, 16, 8.5], "faces": all_faces("#chain")},
                {"from": [4.5, bowl_y0, 4.5], "to": [11.5, bowl_y0 + 3.5, 11.5], "faces": all_faces("#wicker")},
                {"from": [3.5, bowl_y0 + 3.0, 3.5], "to": [12.5, bowl_y0 + 5.0, 12.5], "faces": all_faces("#wicker")},
                {"from": [1, bloom_y0, 8], "to": [15, bloom_y1, 8], "shade": False, "faces": {
                    "north": {"uv": [0, 0, 16, 16], "texture": "#blooms"},
                    "south": {"uv": [0, 0, 16, 16], "texture": "#blooms"},
                }},
                {"from": [8, bloom_y0, 1], "to": [8, bloom_y1, 15], "shade": False, "faces": {
                    "east": {"uv": [0, 0, 16, 16], "texture": "#blooms"},
                    "west": {"uv": [0, 0, 16, 16], "texture": "#blooms"},
                }},
            ],
        })

    save_pbr("l13f_hanging_basket_blooms", base_arr, flat_normal(P, P),
             np.full((P, P), 0.55, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    write_json(MODELS_BLOCK / "l13f_hanging_basket.json", {
        "parent": f"{MOD}/l13f_hanging_basket_0",
    })
    write_json(BLOCKSTATES / "l13f_hanging_basket.json", {
        "variants": {
            "": [
                {"model": f"{MOD}/l13f_hanging_basket_{i}", "y": rot}
                for i in range(3) for rot in (0, 90, 180, 270)
            ],
        },
    })
    write_item_files("l13f_hanging_basket", generated_tex="l13f_hanging_basket_blooms")


def _make_flower_arch_variant(name: str, cols: list[tuple[int, int, int]], tendrils: bool) -> np.ndarray:
    P = 64
    img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    for x in range(0, P, 4):
        arch_y = int(10 + 10 * math.sin(x / P * math.pi))
        d.ellipse([x - 5, 0, x + 7, arch_y + 18], fill=(48, 104, 46, 255), outline=(28, 66, 28, 255))
        if tendrils and x % 12 == 4:
            drop = 28 + (x % 20)
            d.line([(x, arch_y + 14), (x + 1, min(P - 4, arch_y + drop))], fill=(40, 92, 42, 255), width=2)
            d.ellipse([x - 2, min(P - 7, arch_y + drop - 2), x + 4, min(P - 1, arch_y + drop + 4)],
                      fill=(68, 134, 62, 255), outline=(28, 66, 28, 255))
        if x % 8 == 0:
            col = cols[(x // 8) % len(cols)]
            d.ellipse([x - 4, arch_y - 2, x + 6, arch_y + 8], fill=col + (255,), outline=(76, 102, 68, 255))
            d.ellipse([x, arch_y + 2, x + 2, arch_y + 4], fill=(246, 218, 126, 255))
    arr = np.asarray(img, np.uint8)
    save_pbr(name, arr, flat_normal(P, P),
             np.full((P, P), 0.56, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    return arr


def build_flower_arch() -> None:
    P = 64
    arr0 = _make_flower_arch_variant(
        "l13f_flower_arch_0",
        [(248, 188, 206), (252, 246, 228), (242, 166, 188)],
        tendrils=False,
    )
    _make_flower_arch_variant(
        "l13f_flower_arch_1",
        [(188, 198, 244), (206, 182, 242), (246, 248, 252)],
        tendrils=True,
    )
    save_pbr("l13f_flower_arch", arr0, flat_normal(P, P),
             np.full((P, P), 0.56, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    for idx in (0, 1):
        write_json(MODELS_BLOCK / f"l13f_flower_arch_{idx}.json", {
            "render_type": "cutout",
            "textures": {"tex": f"{BLK}/l13f_flower_arch_{idx}", "particle": f"{BLK}/l13f_flower_arch_{idx}"},
            "elements": [
                {"from": [0, 8 if idx == 1 else 9, 5], "to": [16, 16, 5], "shade": False, "faces": {
                    "north": {"uv": [0, 0, 16, 14 if idx == 1 else 12], "texture": "#tex"},
                    "south": {"uv": [0, 0, 16, 14 if idx == 1 else 12], "texture": "#tex"},
                }},
                {"from": [0, 8 if idx == 1 else 9, 11], "to": [16, 16, 11], "shade": False, "faces": {
                    "north": {"uv": [0, 0, 16, 14 if idx == 1 else 12], "texture": "#tex"},
                    "south": {"uv": [0, 0, 16, 14 if idx == 1 else 12], "texture": "#tex"},
                }},
                {"from": [0, 14, 5], "to": [16, 16, 11], "shade": False, "faces": {
                    "up": {"uv": [0, 0, 16, 8], "texture": "#tex"},
                    "down": {"uv": [0, 0, 16, 8], "texture": "#tex"},
                }},
            ],
        })
    write_json(MODELS_BLOCK / "l13f_flower_arch.json", {"parent": f"{MOD}/l13f_flower_arch_0"})
    write_json(BLOCKSTATES / "l13f_flower_arch.json", {
        "variants": {
            "facing=north": [
                {"model": f"{MOD}/l13f_flower_arch_0"},
                {"model": f"{MOD}/l13f_flower_arch_1"},
            ],
            "facing=east": [
                {"model": f"{MOD}/l13f_flower_arch_0", "y": 90},
                {"model": f"{MOD}/l13f_flower_arch_1", "y": 90},
            ],
            "facing=south": [
                {"model": f"{MOD}/l13f_flower_arch_0", "y": 180},
                {"model": f"{MOD}/l13f_flower_arch_1", "y": 180},
            ],
            "facing=west": [
                {"model": f"{MOD}/l13f_flower_arch_0", "y": 270},
                {"model": f"{MOD}/l13f_flower_arch_1", "y": 270},
            ],
        },
    })
    write_item_files("l13f_flower_arch", generated_tex="l13f_flower_arch")


def build_tall_fern() -> None:
    P = 64
    pot, pn, pr = load_cc0("Concrete019", P, tint=(0.76, 0.56, 0.44), bright=0.92, sat=0.72)
    save_pbr("l13f_fern_pot", pot, pn, pr, f0=0.04, porosity=0.35)

    img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    # Tall arching palm/fern fronds
    fronds = [
        (32, 62, 6, 10),
        (32, 62, 16, 2),
        (32, 62, 32, 0),
        (32, 62, 48, 4),
        (32, 62, 58, 14),
        (32, 62, 12, 30),
        (32, 62, 52, 32),
    ]
    for bx, by, tx, ty in fronds:
        d.line([(bx, by), (tx, ty)], fill=(38, 86, 36, 255), width=2)
        for t in np.linspace(0.22, 0.95, 7):
            mx = bx + (tx - bx) * t
            my = by + (ty - by) * t
            span = (1.0 - abs(t - 0.55) * 1.4) * 8.0 + 2.5
            dx = tx - bx
            dy = ty - by
            ln = max(1.0, math.hypot(dx, dy))
            nx, ny = -dy / ln, dx / ln
            shade = int(112 + 38 * t)
            d.line([(mx - nx * span, my - ny * span), (mx + nx * span, my + ny * span)],
                   fill=(46, min(255, shade), 48, 255), width=3)
    save_pbr("l13f_tall_fern", np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.58, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)

    write_faced_block("l13f_tall_fern", {
        "render_type": "cutout",
        "textures": {
            "pot": f"{BLK}/l13f_fern_pot",
            "soil": f"{BLK}/l13f_planter_soil",
            "fronds": f"{BLK}/l13f_tall_fern",
            "particle": f"{BLK}/l13f_fern_pot",
        },
        "elements": [
            {"from": [4.5, 0, 4.5], "to": [11.5, 5.5, 11.5], "faces": {
                "north": {"texture": "#pot"}, "south": {"texture": "#pot"},
                "east": {"texture": "#pot"}, "west": {"texture": "#pot"},
                "up": {"texture": "#soil"}, "down": {"texture": "#pot"},
            }},
            {"from": [3.5, 5, 3.5], "to": [12.5, 6.2, 12.5], "faces": {
                "north": {"texture": "#pot"}, "south": {"texture": "#pot"},
                "east": {"texture": "#pot"}, "west": {"texture": "#pot"},
                "up": {"texture": "#soil"}, "down": {"texture": "#pot"},
            }},
            {"from": [0.5, 5, 8], "to": [15.5, 16, 8], "shade": False, "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#fronds"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#fronds"},
            }},
            {"from": [8, 5, 0.5], "to": [8, 16, 15.5], "shade": False, "faces": {
                "east": {"uv": [0, 0, 16, 16], "texture": "#fronds"},
                "west": {"uv": [0, 0, 16, 16], "texture": "#fronds"},
            }},
        ],
    }, item_tex="l13f_tall_fern")


def build_rose_cluster() -> None:
    P = 64
    img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    # Branching dark green rose bush stems & leaves
    for sx, sy, tx, ty in ((32, 63, 14, 24), (32, 63, 28, 14), (32, 63, 44, 18), (32, 63, 52, 30), (32, 63, 22, 40)):
        d.line([(sx, sy), (tx, ty)], fill=(38, 78, 36, 255), width=2)
        mx, my = (sx + tx) // 2, (sy + ty) // 2
        d.ellipse([mx - 6, my - 4, mx + 6, my + 4], fill=(48, 108, 48, 255), outline=(28, 62, 28, 255))
    # Soft blush-pink & ivory layered roses
    roses = [
        (15, 24, 7, (242, 164, 184), (255, 212, 222)),
        (29, 14, 8, (248, 242, 228), (255, 252, 242)),
        (45, 19, 8, (238, 148, 174), (252, 200, 216)),
        (51, 32, 6, (246, 234, 218), (255, 248, 238)),
        (23, 38, 7, (244, 176, 196), (255, 222, 232)),
    ]
    for cx, cy, r, outer, inner in roses:
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=outer + (255,), outline=(120, 68, 76, 255))
        d.ellipse([cx - r + 2, cy - r + 2, cx + r - 2, cy + r - 2], fill=inner + (255,))
        d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(224, 118, 140, 255))
    save_pbr("l13f_rose_cluster", np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.56, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    write_simple_block("l13f_rose_cluster", {
        "parent": "minecraft:block/cross",
        "render_type": "cutout",
        "textures": {"cross": f"{BLK}/l13f_rose_cluster"},
    }, item_tex="l13f_rose_cluster")


def build_hydrangea_bush() -> None:
    P = 64
    img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    # Broad lush hydrangea foliage bed
    for lx, ly in ((16, 48), (32, 52), (48, 48), (24, 40), (40, 40)):
        d.ellipse([lx - 10, ly - 8, lx + 10, ly + 8], fill=(44, 96, 46, 255), outline=(28, 62, 30, 255))
    # Fluffy lavender & powder-blue hydrangea flower heads
    heads = [
        (19, 28, (176, 188, 242), (212, 222, 252)),
        (36, 20, (194, 174, 238), (226, 212, 250)),
        (46, 33, (158, 204, 238), (198, 228, 250)),
    ]
    for cx, cy, base_c, hi_c in heads:
        for ang_deg in range(0, 360, 45):
            ang = math.radians(ang_deg)
            px = cx + math.cos(ang) * 7
            py = cy + math.sin(ang) * 6
            d.ellipse([px - 4, py - 4, px + 4, py + 4], fill=base_c + (255,), outline=(96, 108, 152, 255))
        d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=hi_c + (255,))
        d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=(242, 246, 255, 255))
    save_pbr("l13f_hydrangea_bush", np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.56, dtype=np.float32), f0=0.03, porosity=0.35,
             alpha_mode=True, cutout_binary=True)
    write_simple_block("l13f_hydrangea_bush", {
        "parent": "minecraft:block/cross",
        "render_type": "cutout",
        "textures": {"cross": f"{BLK}/l13f_hydrangea_bush"},
    }, item_tex="l13f_hydrangea_bush")


def build_empty_vase() -> None:
    P = 64
    rgba = np.zeros((P, P, 4), dtype=np.uint8)
    rgba[..., 0] = 208
    rgba[..., 1] = 232
    rgba[..., 2] = 230
    rgba[..., 3] = 148
    img = Image.fromarray(rgba, "RGBA")
    d = ImageDraw.Draw(img, "RGBA")
    # Delicate glossy vertical glass highlight & subtle rim
    d.rectangle([0, 0, P - 1, P - 1], outline=(232, 246, 244, 210), width=3)
    d.rectangle([10, 6, 18, P - 8], fill=(248, 255, 255, 195))
    save_pbr("l13f_empty_vase", np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.10, dtype=np.float32), f0=0.08, porosity=0.0, alpha_mode=True)
    write_faced_block("l13f_empty_vase", {
        "render_type": "translucent",
        "textures": {"glass": f"{BLK}/l13f_empty_vase", "particle": f"{BLK}/l13f_empty_vase"},
        "elements": [
            {"from": [5.5, 0, 5.5], "to": [10.5, 1.5, 10.5], "faces": all_faces("#glass")},
            {"from": [5, 1.5, 5], "to": [11, 7.5, 11], "faces": all_faces("#glass")},
            {"from": [6, 7.5, 6], "to": [10, 10.5, 10], "faces": all_faces("#glass")},
            {"from": [5.5, 10.5, 5.5], "to": [10.5, 12, 10.5], "faces": all_faces("#glass")},
        ],
    })


def build_watering_can() -> None:
    P = 64
    cu, cun, cur = load_cc0("Metal049A", P, tint=(0.94, 0.70, 0.48), bright=0.98, sat=0.92)
    save_pbr("l13f_watering_can", cu, cun, np.clip(cur * 0.75, 0.12, 0.75), f0=0.45, porosity=0.04)
    # Brushed brass rose head
    br = np.clip(cu * np.array([1.10, 1.06, 0.80], dtype=np.float32), 0.0, 1.0)
    save_pbr("l13f_watering_can_spout", br, cun, np.clip(cur * 0.72, 0.12, 0.75), f0=0.48, porosity=0.04)

    write_faced_block("l13f_watering_can", {
        "textures": {
            "body": f"{BLK}/l13f_watering_can",
            "brass": f"{BLK}/l13f_watering_can_spout",
            "particle": f"{BLK}/l13f_watering_can",
        },
        "elements": [
            # Cylindrical-ish copper tank
            {"from": [5.5, 0, 5], "to": [10.5, 7, 11], "faces": all_faces("#body")},
            # Top handle arch
            {"from": [7.2, 7, 6.5], "to": [8.8, 9.8, 7.5], "faces": all_faces("#brass")},
            {"from": [7.2, 7, 10], "to": [8.8, 9.8, 11], "faces": all_faces("#brass")},
            {"from": [7.2, 8.8, 6.5], "to": [8.8, 10, 11], "faces": all_faces("#brass")},
            # Rear loop grip
            {"from": [7.2, 2, 11], "to": [8.8, 6.5, 12.2], "faces": all_faces("#body")},
            # Long forward pouring spout & rose head (strictly inside [0..16])
            {"from": [7.2, 2.5, 2], "to": [8.8, 4.2, 5.2], "faces": all_faces("#body")},
            {"from": [6.5, 3.8, 0.8], "to": [9.5, 5.8, 2.6], "faces": all_faces("#brass")},
        ],
    })


def ensure_loot_stubs() -> None:
    for bid in NEW_BLOCK_IDS:
        p = LOOT_DIR / f"{bid}.json"
        if not p.exists():
            write_json(p, {
                "type": "minecraft:block",
                "pools": [{
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": f"{NS}:{bid}"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}],
                }],
            })


def merge_lang(path: Path, additions: dict[str, str]) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    for k, v in additions.items():
        data[k] = v
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> None:
    ensure_dirs()
    build_steel_grate()
    build_shop_counter()
    build_hanging_vine()
    build_hanging_basket()
    build_flower_arch()
    build_tall_fern()
    build_rose_cluster()
    build_hydrangea_bush()
    build_empty_vase()
    build_watering_can()
    ensure_loot_stubs()
    merge_lang(LANG_EN, LANG_ADDITIONS_EN)
    merge_lang(LANG_ZH, LANG_ADDITIONS_ZH)
    print(f"Level 13_fd Phase 1 upgrade generated {len(NEW_BLOCK_IDS)} new blocks, loot stubs, and bilingual lang keys.")


if __name__ == "__main__":
    main()
