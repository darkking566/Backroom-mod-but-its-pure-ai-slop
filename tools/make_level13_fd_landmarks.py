#!/usr/bin/env python3
"""Monumental landmark hero-block asset generator for Level 13_fd ("The Illusion Greenhouse").

Generates 3 new l13f_ blocks (total 56 -> 59):
  - l13f_crystal_chandelier : 64px ornate brass & prism crystal chandelier (emissive bulbs)
  - l13f_ancient_bark       : 128px pale-ash conservatory specimen tree bark (cube_column)
  - l13f_grand_stair        : 128px carved ivory-limestone grand stair (StairBlock)

Strictly uses CC0 textures from tools/.cache/ambientcg/ plus procedural PIL/NumPy.
Zero Fandom wiki images. Strictly opaque textures (ZERO 0 < alpha < 255 pixels) to prevent
Minecraft 26.2 translucent sorting flicker. Safely re-runnable.

Usage:
    py -I tools/make_level13_fd_landmarks.py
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
    "block.noclip_backrooms.l13f_crystal_chandelier": "Grand Conservatory Chandelier",
    "block.noclip_backrooms.l13f_ancient_bark": "Conservatory Specimen Bark",
    "block.noclip_backrooms.l13f_grand_stair": "Conservatory Ivory Stair",
    "scene.noclip_backrooms.l13f_grand_rotunda": "the Grand Conservatory Rotunda",
    "scene.noclip_backrooms.l13f_fog_sky_ring": "the Suspended Fog Sky-Ring",
    "scene.noclip_backrooms.l13f_blank_galleria": "the Blank Florist Galleria",
    "graffiti.noclip_backrooms.exit.l13f.landmark_rotunda": "Seats set for a hundred guests.\nThe dome holds only mist and vines.",
    "graffiti.noclip_backrooms.exit.l13f.landmark_sky_ring": "Look straight through the ring.\nDo not step past the red lamps.",
    "graffiti.noclip_backrooms.exit.l13f.landmark_galleria": "No glass. No sky.\nThe dry fountain still echoes.",
}

LANG_ADDITIONS_ZH = {
    "block.noclip_backrooms.l13f_crystal_chandelier": "巨穹水晶吊燈",
    "block.noclip_backrooms.l13f_ancient_bark": "古樹標本樹皮",
    "block.noclip_backrooms.l13f_grand_stair": "溫室象牙石階",
    "scene.noclip_backrooms.l13f_grand_rotunda": "中央婚禮玻璃巨穹",
    "scene.noclip_backrooms.l13f_fog_sky_ring": "懸空裂霧觀景巨環",
    "scene.noclip_backrooms.l13f_blank_galleria": "雙層空白花藝中庭",
    "graffiti.noclip_backrooms.exit.l13f.landmark_rotunda": "席位留給了百位賓客。\n穹頂底下只剩霧與垂藤。",
    "graffiti.noclip_backrooms.exit.l13f.landmark_sky_ring": "從圓環正中往下看。\n別跨過紅燈外的缺口。",
    "graffiti.noclip_backrooms.exit.l13f.landmark_galleria": "這裡沒有玻璃，也沒有天空。\n乾涸的噴泉仍在迴響。",
}

NEW_BLOCK_IDS = [
    "l13f_crystal_chandelier",
    "l13f_ancient_bark",
    "l13f_grand_stair",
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


def make_specular(rgh: np.ndarray, f0_map: np.ndarray | float = 0.04,
                  porosity: float = 0.18, emissive: np.ndarray | None = None) -> np.ndarray:
    h, w = rgh.shape
    spec = np.zeros((h, w, 4), dtype=np.uint8)
    spec[..., 0] = np.clip((1.0 - rgh) * 255.0, 0, 255).astype(np.uint8)
    if isinstance(f0_map, np.ndarray):
        spec[..., 1] = np.clip(f0_map * 255.0, 0, 255).astype(np.uint8)
    else:
        spec[..., 1] = np.full((h, w), int(np.clip(f0_map * 255.0, 0, 255)), dtype=np.uint8)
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


def save_pbr_rgb(name: str, rgb: np.ndarray, nrm: np.ndarray, rgh: np.ndarray,
                 f0: np.ndarray | float = 0.04, porosity: float = 0.16,
                 emissive: np.ndarray | None = None, ao: float = 0.92) -> None:
    arr = np.clip(rgb * 255.0, 0, 255).astype(np.uint8)
    img = Image.fromarray(arr, "RGB")
    img.save(STD_TEX / f"{name}.png")
    img.save(REAL_TEX / f"{name}.png")
    Image.fromarray(make_normal_rgba(nrm, ao=ao), "RGBA").save(REAL_TEX / f"{name}_n.png")
    Image.fromarray(make_specular(rgh, f0_map=f0, porosity=porosity, emissive=emissive), "RGBA").save(REAL_TEX / f"{name}_s.png")


def cube_faces(tex_ref: str) -> dict:
    return {f: {"texture": tex_ref} for f in ("north", "south", "east", "west", "up", "down")}


def write_item_files(bid: str) -> None:
    write_json(MODELS_ITEM / f"{bid}.json", {"parent": f"{MOD}/{bid}"})
    write_json(ITEMS / f"{bid}.json", {
        "model": {"type": "minecraft:model", "model": f"{NS}:item/{bid}"},
    })


def write_loot_stub(bid: str) -> None:
    lp = LOOT_DIR / f"{bid}.json"
    if lp.exists():
        return
    write_json(lp, {
        "type": "minecraft:block",
        "pools": [{"rolls": 1.0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{bid}"}]}],
    })


def build_crystal_chandelier() -> None:
    """64px ornate antique-brass & glowing crystal-prism chandelier (strictly opaque atlas)."""
    s = 64
    base = np.zeros((s, s, 3), dtype=np.float32)
    rgh = np.full((s, s), 0.32, dtype=np.float32)
    f0 = np.full((s, s), 0.90, dtype=np.float32)
    em = np.zeros((s, s), dtype=np.float32)
    nrm = flat_normal(s, s)

    brass_base, brass_nrm, brass_rgh = load_cc0("Metal032", s, tint=(0.94, 0.78, 0.44), bright=0.95, sat=1.15)
    steel_base, steel_nrm, steel_rgh = load_cc0("Metal049A", s, tint=(0.76, 0.80, 0.82), bright=0.82, sat=0.5)

    # Quadrant atlas layout (each 32x32):
    # Top-left (0..31, 0..31): brushed warm brass ring
    base[:32, :32] = brass_base[:32, :32]
    nrm[:32, :32] = brass_nrm[:32, :32]
    rgh[:32, :32] = np.clip(brass_rgh[:32, :32] * 0.55, 0.16, 0.42)
    f0[:32, :32] = 0.94

    # Top-right (32..63, 0..31): wrought pale-steel chain & rod
    base[:32, 32:] = steel_base[:32, 32:]
    nrm[:32, 32:] = steel_nrm[:32, 32:]
    rgh[:32, 32:] = np.clip(steel_rgh[:32, 32:] * 0.65, 0.22, 0.48)
    f0[:32, 32:] = 0.85

    # Bottom-left (0..31, 32..63): faceted champagne-white crystal prism (opaque bright highlights)
    yy, xx = np.mgrid[0:32, 0:32]
    facet = 0.5 + 0.5 * np.sin((xx + yy) * 0.45) * np.cos((xx - yy) * 0.35)
    crystal = np.stack([
        0.84 + 0.15 * facet,
        0.88 + 0.11 * facet,
        0.92 + 0.08 * facet,
    ], axis=-1).clip(0.0, 1.0)
    base[32:, :32] = crystal
    rgh[32:, :32] = 0.08 + 0.10 * (1.0 - facet)
    f0[32:, :32] = 0.18
    em[32:, :32] = 0.24 + 0.18 * facet

    # Bottom-right (32..63, 32..63): warm ivory glowing lamp filament bulb
    dx = (xx - 15.5) / 16.0
    dy = (yy - 15.5) / 16.0
    glow = np.clip(1.0 - np.sqrt(dx * dx + dy * dy) * 0.55, 0.55, 1.0)
    bulb = np.stack([
        0.98 + 0.02 * glow,
        0.86 + 0.11 * glow,
        0.58 + 0.28 * glow,
    ], axis=-1).clip(0.0, 1.0)
    base[32:, 32:] = bulb
    rgh[32:, 32:] = 0.12
    f0[32:, 32:] = 0.08
    em[32:, 32:] = 0.90

    # Add subtle brass bevel edge inside top-left
    img_b = Image.fromarray(np.clip(base * 255, 0, 255).astype(np.uint8), "RGB")
    drw = ImageDraw.Draw(img_b)
    drw.rectangle([0, 0, 31, 31], outline=(118, 92, 44), width=1)
    drw.rectangle([32, 0, 63, 31], outline=(98, 106, 112), width=1)
    base = np.asarray(img_b, dtype=np.float32) / 255.0

    save_pbr_rgb("l13f_crystal_chandelier", base, nrm, rgh, f0=f0, porosity=0.04, emissive=em, ao=0.95)

    def quad_faces(uv: list[int], shade: bool = True) -> dict:
        return {
            f: {"texture": "#all", "uv": uv}
            for f in ("north", "south", "east", "west", "up", "down")
        }

    uv_brass = [0, 0, 8, 8]
    uv_steel = [8, 0, 16, 8]
    uv_prism = [0, 8, 8, 16]
    uv_bulb = [8, 8, 16, 16]

    elements = [
        # Ceiling canopy plate & suspension rod
        {"from": [6.5, 14.5, 6.5], "to": [9.5, 16.0, 9.5], "faces": quad_faces(uv_brass)},
        {"from": [7.4, 9.5, 7.4], "to": [8.6, 14.5, 8.6], "faces": quad_faces(uv_steel)},
        {"from": [6.8, 7.0, 6.8], "to": [9.2, 9.5, 9.2], "faces": quad_faces(uv_brass)},
        # Main octagonal brass crown ring (4 bars at y=6.5..8.0)
        {"from": [2.0, 6.6, 2.0], "to": [14.0, 7.9, 3.2], "faces": quad_faces(uv_brass)},
        {"from": [2.0, 6.6, 12.8], "to": [14.0, 7.9, 14.0], "faces": quad_faces(uv_brass)},
        {"from": [2.0, 6.6, 3.2], "to": [3.2, 7.9, 12.8], "faces": quad_faces(uv_brass)},
        {"from": [12.8, 6.6, 3.2], "to": [14.0, 7.9, 12.8], "faces": quad_faces(uv_brass)},
        # Upper diagonal spoke arms
        {"from": [2.8, 7.6, 7.5], "to": [13.2, 8.4, 8.5], "faces": quad_faces(uv_brass)},
        {"from": [7.5, 7.6, 2.8], "to": [8.5, 8.4, 13.2], "faces": quad_faces(uv_brass)},
        # Lower inner ring (y=3.2..4.1)
        {"from": [4.6, 3.2, 4.6], "to": [11.4, 4.1, 5.5], "faces": quad_faces(uv_brass)},
        {"from": [4.6, 3.2, 10.5], "to": [11.4, 4.1, 11.4], "faces": quad_faces(uv_brass)},
        {"from": [4.6, 3.2, 5.5], "to": [5.5, 4.1, 10.5], "faces": quad_faces(uv_brass)},
        {"from": [10.5, 3.2, 5.5], "to": [11.4, 4.1, 10.5], "faces": quad_faces(uv_brass)},
        # Vertical brass connectors from upper to lower ring
        {"from": [7.6, 4.1, 4.8], "to": [8.4, 6.6, 5.4], "faces": quad_faces(uv_steel)},
        {"from": [7.6, 4.1, 10.6], "to": [8.4, 6.6, 11.2], "faces": quad_faces(uv_steel)},
        {"from": [4.8, 4.1, 7.6], "to": [5.4, 6.6, 8.4], "faces": quad_faces(uv_steel)},
        {"from": [10.6, 4.1, 7.6], "to": [11.2, 6.6, 8.4], "faces": quad_faces(uv_steel)},
        # 8 glowing candle bulbs on main outer ring
        {"from": [2.0, 7.9, 2.0], "to": [3.2, 10.0, 3.2], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [12.8, 7.9, 2.0], "to": [14.0, 10.0, 3.2], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [2.0, 7.9, 12.8], "to": [3.2, 10.0, 14.0], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [12.8, 7.9, 12.8], "to": [14.0, 10.0, 14.0], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [7.4, 8.4, 1.9], "to": [8.6, 10.4, 3.1], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [7.4, 8.4, 12.9], "to": [8.6, 10.4, 14.1], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [1.9, 8.4, 7.4], "to": [3.1, 10.4, 8.6], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [12.9, 8.4, 7.4], "to": [14.1, 10.4, 8.6], "shade": False, "faces": quad_faces(uv_bulb)},
        # Hanging crystal prism clusters around both tiers + central finial drop
        {"from": [2.1, 4.3, 2.1], "to": [3.1, 6.6, 3.1], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [12.9, 4.3, 2.1], "to": [13.9, 6.6, 3.1], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [2.1, 4.3, 12.9], "to": [3.1, 6.6, 13.9], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [12.9, 4.3, 12.9], "to": [13.9, 6.6, 13.9], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [7.5, 4.6, 2.1], "to": [8.5, 6.6, 3.1], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [7.5, 4.6, 12.9], "to": [8.5, 6.6, 13.9], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [2.1, 4.6, 7.5], "to": [3.1, 6.6, 8.5], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [12.9, 4.6, 7.5], "to": [13.9, 6.6, 8.5], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [4.9, 1.4, 4.9], "to": [5.7, 3.2, 5.7], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [10.3, 1.4, 4.9], "to": [11.1, 3.2, 5.7], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [4.9, 1.4, 10.3], "to": [5.7, 3.2, 11.1], "shade": False, "faces": quad_faces(uv_prism)},
        {"from": [10.3, 1.4, 10.3], "to": [11.1, 3.2, 11.1], "shade": False, "faces": quad_faces(uv_prism)},
        # Center pendant prism & bulb
        {"from": [6.8, 2.4, 6.8], "to": [9.2, 6.2, 9.2], "shade": False, "faces": quad_faces(uv_bulb)},
        {"from": [7.2, 0.4, 7.2], "to": [8.8, 2.4, 8.8], "shade": False, "faces": quad_faces(uv_prism)},
    ]

    model = {
        "textures": {
            "all": f"{BLK}/l13f_crystal_chandelier",
            "particle": f"{BLK}/l13f_crystal_chandelier",
        },
        "elements": elements,
    }
    write_json(MODELS_BLOCK / "l13f_crystal_chandelier.json", model)
    write_json(BLOCKSTATES / "l13f_crystal_chandelier.json", {
        "variants": {"": {"model": f"{MOD}/l13f_crystal_chandelier"}},
    })
    write_item_files("l13f_crystal_chandelier")
    write_loot_stub("l13f_crystal_chandelier")


def build_ancient_bark() -> None:
    """128px gnarled pale-ash conservatory specimen tree bark with subtle moss streaks."""
    s = 128
    base, nrm, rgh = load_cc0("Wood066", s, tint=(0.88, 0.85, 0.78), bright=1.32, sat=0.38)

    # Vertical furrowed bark grooves + faint olive-moss streaks
    yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
    furrow = (
        0.55 * np.sin(xx * (2 * math.pi * 10 / s) + 1.1 * np.sin(yy * (2 * math.pi * 2 / s)))
        + 0.30 * np.sin(xx * (2 * math.pi * 22 / s) + 0.6 * np.cos(yy * (2 * math.pi * 4 / s)))
        + 0.15 * np.cos(yy * (2 * math.pi * 6 / s))
    )
    ridge = np.clip(0.55 + 0.38 * furrow, 0.32, 1.0)
    moss = np.clip((0.46 - ridge) * 1.9 * (0.5 + 0.5 * np.sin(yy * 0.08 + xx * 0.05)), 0.0, 0.36)
    moss_col = np.array([0.42, 0.55, 0.38], dtype=np.float32)
    side_rgb = np.clip(base * (0.72 + 0.48 * ridge[..., None]) * (1.0 - moss[..., None]) + moss_col * moss[..., None], 0.0, 1.0)
    side_rgh = np.clip(rgh * 0.65 + 0.28 - 0.10 * ridge, 0.52, 0.94)
    side_nrm = nrm.copy()
    grad_x = np.gradient(ridge, axis=1)
    side_nrm[..., 0] = np.clip(side_nrm[..., 0] - grad_x * 1.4, 0.0, 1.0)
    save_pbr_rgb("l13f_ancient_bark_side", side_rgb, side_nrm, side_rgh, f0=0.04, porosity=0.35, ao=0.84)

    # Top cut-grain concentric rings
    top_base, top_nrm, top_rgh = load_cc0("Wood049", s, tint=(0.82, 0.76, 0.66), bright=0.96, sat=0.55)
    dist = np.sqrt((xx - (s - 1) / 2.0) ** 2 + (yy - (s - 1) / 2.0) ** 2)
    rings = 0.5 + 0.5 * np.sin(dist * 0.62 + 0.4 * np.sin(np.arctan2(yy - s / 2.0, xx - s / 2.0) * 5.0))
    outer_bark = np.clip((dist - s * 0.39) / (s * 0.08), 0.0, 1.0)
    top_rgb = top_base * (0.76 + 0.26 * rings[..., None])
    bark_edge = np.array([0.36, 0.34, 0.30], dtype=np.float32)
    top_rgb = np.clip(top_rgb * (1.0 - outer_bark[..., None]) + bark_edge * outer_bark[..., None], 0.0, 1.0)
    top_rgh_out = np.clip(top_rgh * 0.6 + 0.30 + 0.12 * outer_bark, 0.55, 0.95)
    save_pbr_rgb("l13f_ancient_bark_top", top_rgb, top_nrm, top_rgh_out, f0=0.04, porosity=0.30, ao=0.90)

    model = {
        "parent": "minecraft:block/cube_column",
        "textures": {
            "end": f"{BLK}/l13f_ancient_bark_top",
            "side": f"{BLK}/l13f_ancient_bark_side",
        },
    }
    write_json(MODELS_BLOCK / "l13f_ancient_bark.json", model)
    write_json(BLOCKSTATES / "l13f_ancient_bark.json", {
        "variants": {"": {"model": f"{MOD}/l13f_ancient_bark"}},
    })
    write_item_files("l13f_ancient_bark")
    write_loot_stub("l13f_ancient_bark")


def build_grand_stair() -> None:
    """128px carved ivory-limestone grand stair with bevel seams & full MC 26.2 stair blockstate."""
    s = 128
    base, nrm, rgh = load_cc0("Tiles107", s, tint=(0.98, 0.96, 0.91), bright=1.08, sat=0.32)

    img = Image.fromarray(np.clip(base * 255, 0, 255).astype(np.uint8), "RGB")
    drw = ImageDraw.Draw(img)
    # Subtle architectural ashlar & nosing bevel lines
    drw.rectangle([0, 0, s - 1, s - 1], outline=(168, 162, 150), width=2)
    drw.line([0, s // 2, s - 1, s // 2], fill=(176, 170, 158), width=2)
    drw.line([s // 2, 0, s // 2, s // 2], fill=(182, 176, 164), width=2)
    drw.line([0, 3, s - 1, 3], fill=(244, 240, 232), width=2)
    drw.line([0, s // 2 + 3, s - 1, s // 2 + 3], fill=(244, 240, 232), width=2)
    rgb = np.asarray(img, dtype=np.float32) / 255.0

    # Slight bump along horizontal joint
    stair_nrm = nrm.copy()
    stair_nrm[s // 2 - 2:s // 2 + 2, :, 1] = 0.25
    stair_nrm[0:3, :, 1] = 0.75
    stair_rgh = np.clip(rgh * 0.55 + 0.20, 0.24, 0.62)
    save_pbr_rgb("l13f_grand_stair", rgb, stair_nrm, stair_rgh, f0=0.05, porosity=0.14, ao=0.94)

    tex_ref = f"{BLK}/l13f_grand_stair"
    for suffix, parent in (
        ("", "minecraft:block/stairs"),
        ("_inner", "minecraft:block/inner_stairs"),
        ("_outer", "minecraft:block/outer_stairs"),
    ):
        write_json(MODELS_BLOCK / f"l13f_grand_stair{suffix}.json", {
            "parent": parent,
            "textures": {"bottom": tex_ref, "top": tex_ref, "side": tex_ref},
        })

    # Copy exact MC 26.2 stair variant structure from l13_stair_steps.json
    src_bs = json.loads((BLOCKSTATES / "l13_stair_steps.json").read_text(encoding="utf-8"))
    new_variants = {}
    for k, v in src_bs["variants"].items():
        entry = dict(v)
        entry["model"] = (
            entry["model"]
            .replace("block/level13/l13_stair_steps", "block/l13f_grand_stair")
        )
        new_variants[k] = entry
    write_json(BLOCKSTATES / "l13f_grand_stair.json", {"variants": new_variants})
    write_item_files("l13f_grand_stair")
    write_loot_stub("l13f_grand_stair")


def merge_lang(path: Path, additions: dict[str, str]) -> int:
    data = json.loads(path.read_text(encoding="utf-8"))
    added = 0
    for k, v in additions.items():
        if k not in data or data[k] != v:
            data[k] = v
            added += 1
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return added


def main() -> None:
    ensure_dirs()
    build_crystal_chandelier()
    build_ancient_bark()
    build_grand_stair()
    en_added = merge_lang(LANG_EN, LANG_ADDITIONS_EN)
    zh_added = merge_lang(LANG_ZH, LANG_ADDITIONS_ZH)
    print(f"Generated {len(NEW_BLOCK_IDS)} landmark hero blocks; lang merged en={en_added}, zh={zh_added}")


if __name__ == "__main__":
    main()
