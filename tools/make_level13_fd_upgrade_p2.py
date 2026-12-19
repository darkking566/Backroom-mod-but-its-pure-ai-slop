#!/usr/bin/env python3
"""Phase 2 upgrade asset generator for Level 13_fd ("The Illusion Greenhouse").

Generates 11 new l13f_ banquet, machine-chamber, florist-workshop & ghost-outpost blocks
with dual base + realistic labPBR (_n / _s) textures, blockstates, strict [0..16] block/item
models, initial loot-table stubs, and bilingual en_us/zh_tw lang entries.

Strictly uses CC0 textures from tools/.cache/ambientcg/ plus procedural PIL/NumPy.
Zero Fandom wiki images. Safely re-runnable; does not overwrite earlier generator scripts.

Usage:
    py -I tools/make_level13_fd_upgrade_p2.py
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
    "block.noclip_backrooms.l13f_table_centerpiece": "Floral Candelabrum Centerpiece",
    "block.noclip_backrooms.l13f_drape_canopy": "Wedding Silk Drape",
    "block.noclip_backrooms.l13f_champagne_stand": "Champagne Pyramid Stand",
    "block.noclip_backrooms.l13f_boiler_core": "Greenhouse Boiler Core",
    "block.noclip_backrooms.l13f_gauge_panel": "Industrial Gauge Panel",
    "block.noclip_backrooms.l13f_floor_puddle": "Condensation Puddle",
    "block.noclip_backrooms.l13f_dried_bouquet": "Hanging Dried Bouquet",
    "block.noclip_backrooms.l13f_empty_shelf": "Empty Metal Storage Rack",
    "block.noclip_backrooms.l13f_dead_radio": "Dead Field Radio",
    "block.noclip_backrooms.l13f_folded_chair": "Folded Event Chair",
    "block.noclip_backrooms.l13f_blank_sheet_stack": "Stack of Blank Survey Sheets",
}

LANG_ADDITIONS_ZH = {
    "block.noclip_backrooms.l13f_table_centerpiece": "花藝燭台桌飾",
    "block.noclip_backrooms.l13f_drape_canopy": "懸掛婚禮白布幔",
    "block.noclip_backrooms.l13f_champagne_stand": "香檳杯塔檯",
    "block.noclip_backrooms.l13f_boiler_core": "溫室恆溫鍋爐機體",
    "block.noclip_backrooms.l13f_gauge_panel": "工業壓力儀表板",
    "block.noclip_backrooms.l13f_floor_puddle": "冷凝水窪貼片",
    "block.noclip_backrooms.l13f_dried_bouquet": "倒吊乾燥花束",
    "block.noclip_backrooms.l13f_empty_shelf": "積灰空金屬貨架",
    "block.noclip_backrooms.l13f_dead_radio": "沒接電的假無線電",
    "block.noclip_backrooms.l13f_folded_chair": "翻倒摺疊活動椅",
    "block.noclip_backrooms.l13f_blank_sheet_stack": "空白測繪圖紙堆",
}

NEW_BLOCK_IDS = [
    "l13f_table_centerpiece",
    "l13f_drape_canopy",
    "l13f_champagne_stand",
    "l13f_boiler_core",
    "l13f_gauge_panel",
    "l13f_floor_puddle",
    "l13f_dried_bouquet",
    "l13f_empty_shelf",
    "l13f_dead_radio",
    "l13f_folded_chair",
    "l13f_blank_sheet_stack",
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


def all_faces(tex: str) -> dict:
    return {f: {"texture": tex} for f in ("north", "south", "east", "west", "up", "down")}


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


def build_boiler_and_gauge() -> None:
    S = 128
    # Boiler core (128x128 dark riveted steel + glowing amber inspection slit)
    mc, mcn, mcr = load_cc0("Metal032", S, tint=(0.56, 0.58, 0.56), bright=0.66, sat=0.25)
    b_img = Image.fromarray((mc * 255).astype(np.uint8), "RGB")
    bd = ImageDraw.Draw(b_img)
    bd.rectangle([6, 6, S - 7, S - 7], outline=(38, 42, 40), width=4)
    bd.rectangle([24, 42, S - 24, 86], fill=(28, 22, 18), outline=(96, 100, 96), width=4)
    # Amber firebox grates inside sight-glass
    for x in range(32, S - 30, 12):
        bd.rectangle([x, 48, x + 7, 80], fill=(228, 122, 42))
    for rx in (12, S - 13):
        for ry in range(16, S - 12, 24):
            bd.ellipse([rx - 2, ry - 2, rx + 2, ry + 2], fill=(122, 130, 124))
    em_b = np.zeros((S, S), dtype=np.float32)
    em_b[48:80, 32:S - 30] = 0.65
    save_pbr("l13f_boiler_core", np.asarray(b_img, np.float32) / 255.0, mcn, mcr,
             f0=0.38, porosity=0.05, emissive=em_b)
    write_simple_block("l13f_boiler_core", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"{BLK}/l13f_boiler_core"},
    })

    # Industrial gauge panel (128x128 dials + amber/green indicator LEDs)
    gp, gpn, gpr = load_cc0("Metal032", S, tint=(0.66, 0.70, 0.68), bright=0.78, sat=0.25)
    g_img = Image.fromarray((gp * 255).astype(np.uint8), "RGB")
    gd = ImageDraw.Draw(g_img)
    gd.rectangle([4, 4, S - 5, S - 5], outline=(42, 46, 44), width=4)
    em_g = np.zeros((S, S), dtype=np.float32)
    for cx, cy, ang in ((38, 42, -0.7), (90, 42, 0.4), (38, 90, 1.1)):
        gd.ellipse([cx - 20, cy - 20, cx + 20, cy + 20], fill=(230, 226, 212), outline=(44, 48, 46), width=3)
        gd.line([(cx, cy), (cx + math.cos(ang) * 14, cy + math.sin(ang) * 14)], fill=(182, 42, 34), width=2)
        em_g[cy - 14:cy + 14, cx - 14:cx + 14] = 0.25
    # Indicator lamps bottom right
    for i, col in enumerate(((96, 224, 118), (244, 178, 64), (224, 68, 62))):
        lx, ly = 72 + i * 16, 86
        gd.ellipse([lx, ly, lx + 10, ly + 10], fill=col, outline=(36, 40, 38))
        em_g[ly:ly + 10, lx:lx + 10] = 0.78
    save_pbr("l13f_gauge_panel", np.asarray(g_img, np.float32) / 255.0, gpn, gpr,
             f0=0.35, porosity=0.05, emissive=em_g)
    write_faced_block("l13f_gauge_panel", {
        "textures": {
            "front": f"{BLK}/l13f_gauge_panel",
            "side": f"{BLK}/l13f_machine_casing",
            "particle": f"{BLK}/l13f_gauge_panel",
        },
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
            "north": {"texture": "#front"}, "south": {"texture": "#side"},
            "east": {"texture": "#side"}, "west": {"texture": "#side"},
            "up": {"texture": "#side"}, "down": {"texture": "#side"},
        }}],
    })


def build_banquet_props() -> None:
    P = 64
    # Brass surface helper
    br, brn, brr = load_cc0("Metal049A", P, tint=(1.04, 0.90, 0.56), bright=1.06, sat=0.80)
    save_pbr("l13f_brass_trim", br, brn, np.clip(brr * 0.65, 0.12, 0.65), f0=0.52, porosity=0.03)

    # Table centerpiece: brass candelabrum + warm candle tips + pastel floral ring
    img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    for cx, cy, col in ((18, 42, (242, 168, 188)), (32, 38, (252, 244, 224)), (46, 42, (192, 184, 238)),
                        (24, 50, (78, 128, 72)), (40, 50, (78, 128, 72))):
        d.ellipse([cx - 8, cy - 8, cx + 8, cy + 8], fill=col + (255,), outline=(52, 82, 48, 255))
    # 3 slim cream tapers + warm flames
    em = np.zeros((P, P), dtype=np.float32)
    for tx, ty in ((20, 14), (32, 8), (44, 14)):
        d.rectangle([tx - 2, ty + 6, tx + 2, 36], fill=(246, 240, 222, 255))
        d.ellipse([tx - 3, ty, tx + 3, ty + 8], fill=(255, 212, 108, 255))
        em[ty:ty + 8, tx - 3:tx + 3] = 0.88
    save_pbr("l13f_table_centerpiece", np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.45, dtype=np.float32), emissive=em, alpha_mode=True, cutout_binary=True)
    write_faced_block("l13f_table_centerpiece", {
        "render_type": "cutout",
        "textures": {
            "brass": f"{BLK}/l13f_brass_trim",
            "art": f"{BLK}/l13f_table_centerpiece",
            "particle": f"{BLK}/l13f_brass_trim",
        },
        "elements": [
            {"from": [5.5, 0, 5.5], "to": [10.5, 1.5, 10.5], "faces": all_faces("#brass")},
            {"from": [7.2, 1.5, 7.2], "to": [8.8, 6.0, 8.8], "faces": all_faces("#brass")},
            {"from": [3.5, 1, 8], "to": [12.5, 13, 8], "shade": False, "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#art"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#art"},
            }},
            {"from": [8, 1, 3.5], "to": [8, 13, 12.5], "shade": False, "faces": {
                "east": {"uv": [0, 0, 16, 16], "texture": "#art"},
                "west": {"uv": [0, 0, 16, 16], "texture": "#art"},
            }},
        ],
    }, item_tex="l13f_table_centerpiece")

    # Wedding silk drape canopy (translucent scalloped ivory valance)
    fb, fbn, fbr = load_cc0("Fabric028", P, tint=(1.0, 0.98, 0.94), bright=1.18, sat=0.18)
    fb_u8 = np.clip(fb * 255.0, 0, 255).astype(np.uint8)
    dr_rgba = np.zeros((P, P, 4), dtype=np.uint8)
    dr_rgba[..., :3] = fb_u8
    for x in range(P):
        scallop = int(38 + 18 * abs(math.sin(x / P * math.pi * 2.0)))
        dr_rgba[:scallop, x, 3] = 178
    save_pbr("l13f_drape_canopy", dr_rgba, fbn, fbr, f0=0.03, porosity=0.30, alpha_mode=True)
    write_faced_block("l13f_drape_canopy", {
        "render_type": "translucent",
        "textures": {"silk": f"{BLK}/l13f_drape_canopy", "particle": f"{BLK}/l13f_drape_canopy"},
        "elements": [
            {"from": [0, 14, 0], "to": [16, 15.8, 16], "faces": {
                "up": {"uv": [0, 0, 16, 16], "texture": "#silk"},
                "down": {"uv": [0, 0, 16, 16], "texture": "#silk"},
            }},
            {"from": [0, 9, 8], "to": [16, 15.8, 8], "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#silk"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#silk"},
            }},
        ],
    }, item_tex="l13f_drape_canopy")

    # Champagne pyramid stand
    gl = np.zeros((P, P, 4), dtype=np.uint8)
    gl[..., :3] = (242, 232, 186)
    gl[..., 3] = 165
    gd = ImageDraw.Draw(Image.fromarray(gl, "RGBA"), "RGBA")
    g_img = Image.fromarray(gl, "RGBA")
    gd = ImageDraw.Draw(g_img, "RGBA")
    gd.rectangle([0, 0, P - 1, P - 1], outline=(255, 250, 224, 220), width=3)
    save_pbr("l13f_champagne_glass", np.asarray(g_img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.10, dtype=np.float32), f0=0.08, porosity=0.0, alpha_mode=True)
    write_faced_block("l13f_champagne_stand", {
        "render_type": "translucent",
        "textures": {
            "brass": f"{BLK}/l13f_brass_trim",
            "glass": f"{BLK}/l13f_champagne_glass",
            "top": f"{BLK}/l13f_shop_counter_top",
            "particle": f"{BLK}/l13f_brass_trim",
        },
        "elements": [
            {"from": [3, 0, 3], "to": [13, 1.5, 13], "faces": all_faces("#brass")},
            {"from": [6.5, 1.5, 6.5], "to": [9.5, 8.5, 9.5], "faces": all_faces("#brass")},
            {"from": [2, 8.5, 2], "to": [14, 9.8, 14], "faces": all_faces("#top")},
            {"from": [3.5, 9.8, 3.5], "to": [12.5, 12.2, 12.5], "faces": all_faces("#glass")},
            {"from": [5, 12.2, 5], "to": [11, 14.4, 11], "faces": all_faces("#glass")},
            {"from": [6.8, 14.4, 6.8], "to": [9.2, 16, 9.2], "faces": all_faces("#glass")},
        ],
    })


def build_puddle_and_dried_bouquet() -> None:
    P = 64
    # Condensation floor puddle (glossy translucent pale blue-grey film)
    p_rgba = np.zeros((P, P, 4), dtype=np.uint8)
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    dx = (xx - P * 0.5) / (P * 0.44)
    dy = (yy - P * 0.5) / (P * 0.44)
    wob = 0.16 * np.sin(xx * 0.18 + yy * 0.10) + 0.10 * np.cos(yy * 0.24 - xx * 0.09)
    dist = np.hypot(dx, dy) + wob
    mask = np.clip((1.0 - dist) * 4.5, 0.0, 1.0)
    p_rgba[..., 0] = 132
    p_rgba[..., 1] = 166
    p_rgba[..., 2] = 178
    p_rgba[..., 3] = (mask * 138).astype(np.uint8)
    save_pbr("l13f_floor_puddle", p_rgba, flat_normal(P, P),
             np.full((P, P), 0.06, dtype=np.float32), f0=0.06, porosity=0.0, alpha_mode=True)
    write_simple_block("l13f_floor_puddle", {
        "render_type": "translucent",
        "textures": {"puddle": f"{BLK}/l13f_floor_puddle", "particle": f"{BLK}/l13f_floor_puddle"},
        "elements": [{"from": [0.5, 0.15, 0.5], "to": [15.5, 0.35, 15.5], "faces": {
            "up": {"uv": [0, 0, 16, 16], "texture": "#puddle"},
        }}],
    }, item_tex="l13f_floor_puddle")

    # Hanging dried bouquet (upside-down wheat/lavender bundle tied with twine)
    img = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    d.line([(32, 0), (32, 18)], fill=(142, 114, 76, 255), width=2)
    d.rectangle([26, 16, 38, 22], fill=(154, 122, 82, 255))
    for i, tx in enumerate((14, 22, 28, 36, 42, 50)):
        col_stem = (118, 98, 62, 255)
        col_tip = [(164, 140, 186), (194, 168, 116), (186, 144, 124)][i % 3] + (255,)
        d.line([(32, 20), (tx, 52)], fill=col_stem, width=3)
        d.ellipse([tx - 5, 42, tx + 5, 58], fill=col_tip, outline=(96, 76, 54, 255))
    save_pbr("l13f_dried_bouquet", np.asarray(img, np.uint8), flat_normal(P, P),
             np.full((P, P), 0.72, dtype=np.float32), f0=0.02, porosity=0.50,
             alpha_mode=True, cutout_binary=True)
    write_simple_block("l13f_dried_bouquet", {
        "render_type": "cutout",
        "textures": {"tex": f"{BLK}/l13f_dried_bouquet", "particle": f"{BLK}/l13f_dried_bouquet"},
        "elements": [
            {"from": [2, 2, 8], "to": [14, 16, 8], "shade": False, "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                "south": {"uv": [0, 0, 16, 16], "texture": "#tex"},
            }},
            {"from": [8, 2, 2], "to": [8, 16, 14], "shade": False, "faces": {
                "east": {"uv": [0, 0, 16, 16], "texture": "#tex"},
                "west": {"uv": [0, 0, 16, 16], "texture": "#tex"},
            }},
        ],
    }, item_tex="l13f_dried_bouquet")


def build_outpost_props() -> None:
    P = 64
    mt, mtn, mtr = load_cc0("Metal032", P, tint=(0.68, 0.70, 0.68), bright=0.76, sat=0.22)
    save_pbr("l13f_rack_metal", mt, mtn, mtr, f0=0.32, porosity=0.10)

    # Empty 3-tier industrial metal storage rack
    write_faced_block("l13f_empty_shelf", {
        "textures": {"m": f"{BLK}/l13f_rack_metal", "particle": f"{BLK}/l13f_rack_metal"},
        "elements": [
            {"from": [1, 0, 2], "to": [2.2, 16, 3.2], "faces": all_faces("#m")},
            {"from": [13.8, 0, 2], "to": [15, 16, 3.2], "faces": all_faces("#m")},
            {"from": [1, 0, 12.8], "to": [2.2, 16, 14], "faces": all_faces("#m")},
            {"from": [13.8, 0, 12.8], "to": [15, 16, 14], "faces": all_faces("#m")},
            {"from": [1, 2, 2], "to": [15, 3, 14], "faces": all_faces("#m")},
            {"from": [1, 8, 2], "to": [15, 9, 14], "faces": all_faces("#m")},
            {"from": [1, 14.5, 2], "to": [15, 15.5, 14], "faces": all_faces("#m")},
        ],
    })

    # Dead olive-drab field radio with thin upright antenna
    rd, rdn, rdr = load_cc0("Metal032", P, tint=(0.48, 0.56, 0.44), bright=0.66, sat=0.45)
    r_img = Image.fromarray((rd * 255).astype(np.uint8), "RGB")
    rdd = ImageDraw.Draw(r_img)
    rdd.rectangle([8, 12, 34, 34], fill=(32, 38, 32), outline=(88, 96, 84), width=2)
    for row in range(16, 32, 4):
        rdd.line([(12, row), (30, row)], fill=(54, 60, 52), width=1)
    rdd.rectangle([40, 12, 56, 24], fill=(42, 46, 40), outline=(92, 98, 90), width=1)
    rdd.ellipse([42, 32, 52, 42], fill=(28, 32, 28), outline=(108, 114, 104), width=1)
    save_pbr("l13f_dead_radio", np.asarray(r_img, np.float32) / 255.0, rdn, rdr, f0=0.26, porosity=0.12)
    write_faced_block("l13f_dead_radio", {
        "textures": {"face": f"{BLK}/l13f_dead_radio", "body": f"{BLK}/l13f_rack_metal", "particle": f"{BLK}/l13f_dead_radio"},
        "elements": [
            {"from": [3, 0, 5], "to": [13, 6.5, 11.5], "faces": {
                "north": {"texture": "#face"}, "south": {"texture": "#body"},
                "east": {"texture": "#body"}, "west": {"texture": "#body"},
                "up": {"texture": "#body"}, "down": {"texture": "#body"},
            }},
            {"from": [11.2, 6.5, 7.6], "to": [12.0, 14.5, 8.4], "faces": all_faces("#body")},
        ],
    })

    # Folded/tipped white event chair lying on the floor
    ch, chn, chr_ = load_cc0("Wood051", P, tint=(0.94, 0.94, 0.92), bright=1.35, sat=0.10)
    ch = np.clip(ch * 0.45 + np.array([0.82, 0.84, 0.82], dtype=np.float32) * 0.55, 0.0, 1.0)
    save_pbr("l13f_folded_chair", ch, chn, chr_, f0=0.05, porosity=0.15)
    write_faced_block("l13f_folded_chair", {
        "textures": {"w": f"{BLK}/l13f_folded_chair", "particle": f"{BLK}/l13f_folded_chair"},
        "elements": [
            {"from": [2.5, 0, 3], "to": [13.5, 1.4, 13], "faces": all_faces("#w")},
            {"from": [2.5, 1.4, 3], "to": [13.5, 3.2, 6.2], "faces": all_faces("#w")},
            {"from": [3.0, 1.4, 11.2], "to": [13.0, 2.5, 12.6], "faces": all_faces("#w")},
        ],
    })

    # Blank cream survey sheet stack
    pp, ppn, ppr = load_cc0("Paper001", P, tint=(0.98, 0.95, 0.88), bright=1.08, sat=0.20)
    save_pbr("l13f_blank_sheet_stack", pp, ppn, ppr, f0=0.02, porosity=0.55)
    write_faced_block("l13f_blank_sheet_stack", {
        "textures": {"p": f"{BLK}/l13f_blank_sheet_stack", "particle": f"{BLK}/l13f_blank_sheet_stack"},
        "elements": [
            {"from": [3, 0, 3], "to": [13, 2.2, 13], "faces": all_faces("#p")},
            {"from": [3.5, 2.2, 3.4], "to": [12.5, 4.0, 12.6], "faces": all_faces("#p")},
            {"from": [4, 4.0, 3.8], "to": [12, 5.2, 12.2], "faces": all_faces("#p")},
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
    build_boiler_and_gauge()
    build_banquet_props()
    build_puddle_and_dried_bouquet()
    build_outpost_props()
    ensure_loot_stubs()
    merge_lang(LANG_EN, LANG_ADDITIONS_EN)
    merge_lang(LANG_ZH, LANG_ADDITIONS_ZH)
    print(f"Level 13_fd Phase 2 upgrade generated {len(NEW_BLOCK_IDS)} new blocks, loot stubs, and bilingual lang keys.")


if __name__ == "__main__":
    main()
