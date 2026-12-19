"""Level 13 Upgrade Phase 2 textures (64px + labPBR), 3D models, blockstates & item definitions.

Independent, rerunnable script for Phase 2 life-stage narrative props:
  l13_meal_clutter, l13_tipped_cup, l13_old_books_stack, l13_wall_calendar.

Run from repo root:
  ~/miniconda3/python -I tools/make_level13_upgrade_p2.py
then:
  ~/miniconda3/python -I tools/resize_realistic.py
  ~/miniconda3/python -I tools/make_level_block_drops.py
"""

from __future__ import annotations

import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
import make_level9_assets as l9  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402

ROOT = l7.ROOT
ASSETS = l7.ASSETS
MODELS = ASSETS / "models/block/level13"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"

l9.MODELS = MODELS
l9.STATES = STATES
l9.ITEMS = ITEMS
l9.LOOT = LOOT
l7.TEX_BASE = ASSETS / "textures/block/level13"
l7.TEX_REAL = l7.REAL / "textures/block/level13"

S = l7.S
X, Y = l7.X, l7.Y
FACING_Y = l9.FACING_Y
dump, box, small, model = l9.dump, l9.box, l9.small, l9.model


def tex(name: str) -> str:
    return f"noclip_backrooms:block/level13/{name}"


l9.tex = tex


def custom_box(lo, hi, texture, uv=None, emission=0, faces=("north", "south", "east", "west", "up", "down")):
    if uv is None:
        return box(lo, hi, texture, emission, faces)
    f = {}
    for side in faces:
        f[side] = {"uv": uv[side] if isinstance(uv, dict) else list(uv), "texture": texture}
    e = {"from": lo, "to": hi, "faces": f}
    if emission:
        e["light_emission"] = emission
    return e


def save64(name: str, rgb, height, smooth, f0, porosity=0.1, emissive=0.0) -> None:
    hh = np.broadcast_to(np.asarray(height, np.float32), (S, S))
    l7.save_pbr(name, np.clip(rgb, 0, 255), hh, smooth, f0, porosity, emissive)
    small(name)


def facing_block(name: str, elements, tex_map: dict[str, str]) -> None:
    model(name, tex_map, elements)
    variants = {}
    for facing, y in FACING_Y.items():
        v = {"model": tex(name)}
        if y:
            v["y"] = y
        variants[f"facing={facing}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": tex(name)}})
    l9.self_drop(name)


def build_textures() -> None:
    gp = l7.photo("Plastic006", 1391)
    gpl = l7.photo("PaintedPlaster017", 1392)
    gm = l7.photo("Metal032", 1393)

    # 1. Foil microwave tray & stained napkin clutter
    tray_rgb = np.array((198, 202, 204), np.float32) * (0.92 + gm[..., None] * 0.14)
    stain = (pfbm(S, 1394, 3, grids=(8, 16, 32)) > 0.56) & (X > 24) & (X < 104) & (Y > 24) & (Y < 104)
    tray_rgb = np.where(stain[..., None], np.array((156, 86, 48), np.float32), tray_rgb)
    save64("l13_foil_tray", tray_rgb, 0.52 + gm * 0.12, np.full((S, S), 0.72, np.float32), 0.55, 0.05)

    # 2. Puddle ring / damp ring for tipped orange cup (subtle floor stain mat)
    dist = np.hypot(X - 64, Y - 64)
    puddle = np.clip(1.0 - (dist / 42.0), 0.0, 1.0)
    spill_rgb = np.array((196, 118, 42), np.float32) * (0.85 + gp[..., None] * 0.15)
    spill_rgb = l7.tint((74, 58, 48), spill_rgb, puddle)
    save64("l13_cup_spill", spill_rgb, 0.48 + puddle * 0.06, 0.25 + puddle * 0.65, 0.05, 0.1)

    # 3. Faded old clothbound book covers & yellowed page edges
    save64("l13_old_book_cover",
           np.array((108, 56, 48), np.float32) * (0.88 + gpl[..., None] * 0.24),
           0.5 + gpl * 0.2, np.full((S, S), 0.18, np.float32), 0.04, 0.4)
    save64("l13_old_book_olive",
           np.array((76, 90, 66), np.float32) * (0.88 + gpl[..., None] * 0.24),
           0.5 + gpl * 0.2, np.full((S, S), 0.18, np.float32), 0.04, 0.4)
    pages = np.array((224, 212, 178), np.float32) * (0.94 + np.sin(Y * 0.8)[..., None] * 0.06)
    save64("l13_old_book_pages", pages, 0.50, np.full((S, S), 0.14, np.float32), 0.04, 0.45)

    # 4. Yellowed 20th-century wall calendar (top muted photo, bottom 7x5 day grid, red circle mark)
    cal_rgb = np.array((232, 224, 198), np.float32) * (0.94 + gpl[..., None] * 0.10)
    header = (Y >= 8) & (Y <= 52) & (X >= 10) & (X <= 118)
    hdr_band = header & (Y >= 28)
    cal_rgb = np.where(header[..., None], np.array((116, 148, 168), np.float32), cal_rgb)
    cal_rgb = np.where(hdr_band[..., None], np.array((162, 128, 86), np.float32), cal_rgb)
    grid = (Y >= 60) & (Y <= 116) & (X >= 10) & (X <= 118) & ((((X - 10) % 16) < 2) | (((Y - 60) % 11) < 2))
    cal_rgb = np.where(grid[..., None], np.array((98, 94, 88), np.float32), cal_rgb)
    ring = (np.abs(np.hypot(X - 82, Y - 92) - 5.0) < 1.5)
    cal_rgb = np.where(ring[..., None], np.array((186, 48, 42), np.float32), cal_rgb)
    save64("l13_calendar_face", cal_rgb, 0.52, np.full((S, S), 0.22, np.float32), 0.04, 0.35)


def build_models() -> None:
    foil = tex("l13_foil_tray")
    sheet = tex("l13_white_sheet")
    cola = tex("l13_bottle_cola")
    cup = tex("l13_orange_cup")
    spill = tex("l13_cup_spill")
    red_b = tex("l13_old_book_cover")
    olive_b = tex("l13_old_book_olive")
    pages = tex("l13_old_book_pages")
    cal = tex("l13_calendar_face")
    chrome = tex("l13_metal_chrome")

    # 1. l13_meal_clutter (crumpled takeout napkin, foil microwave tray, fallen soda can)
    facing_block("l13_meal_clutter", [
        box([2.2, 0, 3.0], [10.8, 0.3, 12.2], "#nap"),
        box([3.0, 0.3, 3.8], [9.8, 1.8, 10.6], "#foil"),
        box([4.2, 1.8, 5.2], [9.4, 2.2, 9.8], "#nap"),
        box([10.8, 0, 6.2], [13.2, 3.8, 8.6], "#cola"),
        box([11.3, 3.8, 6.7], [12.7, 4.1, 8.1], "#chr"),
    ], {"foil": foil, "nap": sheet, "cola": cola, "chr": chrome, "particle": foil})

    # 2. l13_tipped_cup (spilled orange cup lying on its side next to a half meal tray)
    facing_block("l13_tipped_cup", [
        box([3.0, 0, 3.2], [12.8, 0.2, 12.4], "#sp"),
        box([3.6, 0.2, 6.2], [7.8, 2.6, 8.8], "#cup"),    # horizontal fallen tumbler
        box([8.4, 0.2, 4.4], [12.6, 1.6, 10.8], "#foil"), # half-eaten foil tray beside it
    ], {"cup": cup, "sp": spill, "foil": foil, "particle": cup})

    # 3. l13_old_books_stack (3 misaligned faded books stacked unevenly)
    facing_block("l13_old_books_stack", [
        box([3.2, 0, 3.2], [12.6, 1.9, 12.2], "#red"),
        box([3.6, 0.3, 3.6], [12.5, 1.6, 12.1], "#pg"),
        box([4.0, 1.9, 3.8], [12.8, 3.7, 12.6], "#ol"),
        box([4.3, 2.2, 4.2], [12.7, 3.4, 12.5], "#pg"),
        box([3.8, 3.7, 4.2], [11.6, 5.5, 11.4], "#red"),
        box([4.1, 4.0, 4.5], [11.5, 5.2, 11.3], "#pg"),
    ], {"red": red_b, "ol": olive_b, "pg": pages, "particle": red_b})

    # 4. l13_wall_calendar (wall-mounted back flush at z=16, spiral clip + yellowed page)
    facing_block("l13_wall_calendar", [
        custom_box([3.2, 3.0, 15.4], [12.8, 13.8, 16.0], "#cal", uv=[0, 0, 16, 16]),
        box([7.4, 13.8, 15.2], [8.6, 14.5, 16.0], "#chr"),
    ], {"cal": cal, "chr": chrome, "particle": cal})


def main() -> None:
    build_textures()
    build_models()
    print("Generated Phase 2 textures, models, blockstates, items, and loot tables for 4 new l13_ blocks.")


if __name__ == "__main__":
    main()
