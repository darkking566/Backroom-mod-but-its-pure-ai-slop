"""Level 13 Upgrade Phase 1 textures (64px + labPBR), 3D models, blockstates & item definitions.

Independent, rerunnable script for Phase 1 bathroom & residential staple furniture:
  l13_toilet, l13_bath_vanity, l13_towel_rack, l13_wardrobe_lower, l13_wardrobe_upper,
  l13_bookshelf, l13_microwave, l13_radiator, l13_dinette_table.

Does NOT modify or overwrite pre-existing make_level13_assets.py textures/models.
Run from repo root:
  ~/miniconda3/python -I tools/make_level13_upgrade_p1.py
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
    gp = l7.photo("Plastic006", 1381)
    gw = l7.photo("Wood051", 1382)
    gm = l7.photo("Metal032", 1383)
    gt = l7.photo("Tiles107", 1384)
    gpl = l7.photo("PaintedPlaster017", 1385)

    # 1. Glazed off-white porcelain for toilet & bathroom basin
    porcelain_rgb = np.array((236, 234, 228), np.float32) * (1.0 + gp[..., None] * 0.05)
    save64("l13_porcelain_glazed", porcelain_rgb, 0.55 + gp * 0.04, np.full((S, S), 0.80, np.float32), 0.05, 0.0)

    # 2. Reflective silver-backed bathroom vanity mirror with subtle glass edge bevel & light patina
    edge = (X < 6) | (X > S - 7) | (Y < 6) | (Y > S - 7)
    smudge = pfbm(S, 1386, 3, grids=(8, 16, 32))
    mirror_rgb = np.array((198, 208, 210), np.float32) * (0.94 + smudge[..., None] * 0.08)
    mirror_rgb = np.where(edge[..., None], np.array((218, 222, 222), np.float32), mirror_rgb)
    mirror_sm = np.where(edge, 0.72, 0.94 - smudge * 0.06).astype(np.float32)
    mirror_f0 = np.where(edge, 0.25, 0.92).astype(np.float32)
    save64("l13_vanity_mirror", mirror_rgb, np.where(edge, 0.58, 0.50), mirror_sm, mirror_f0, 0.0)

    # 3. Recessed mid-tone oak wardrobe door panel
    grain = np.sin(X * 0.16 + pfbm(S, 1387, 3) * 4.5) * 0.5 + 0.5
    door_rgb = l7.tint((152, 114, 72), (118, 86, 52), grain * 0.65) * (1.0 + gw[..., None] * 0.22)
    frame_inset = ((X > 14) & (X < S - 14) & (Y > 14) & (Y < S - 14)) & ((X < 20) | (X > S - 20) | (Y < 20) | (Y > S - 20))
    door_rgb = np.where(frame_inset[..., None], door_rgb * 0.74, door_rgb)
    door_hh = 0.52 + gw * 0.20 - frame_inset.astype(np.float32) * 0.18
    save64("l13_wardrobe_door", door_rgb, door_hh, np.full((S, S), 0.42, np.float32), 0.04, 0.15)

    # 4. Bookshelf spines: faded vintage hardcovers & paperbacks of varied height & color
    spine_cols = [
        (118, 52, 48), (64, 88, 66), (176, 146, 84), (56, 74, 108),
        (188, 178, 152), (134, 86, 54), (92, 66, 94), (72, 108, 108),
    ]
    books_rgb = np.full((S, S, 3), (44, 34, 24), np.float32)
    books_hh = np.full((S, S), 0.35, np.float32)
    col_width = 16
    for idx in range(S // col_width):
        x0, x1 = idx * col_width, (idx + 1) * col_width
        top_y = 10 + ((idx * 7 + 3) % 24)
        col = np.array(spine_cols[idx % len(spine_cols)], np.float32)
        mask = (X >= x0 + 1) & (X < x1 - 1) & (Y >= top_y) & (Y < S - 2)
        band = mask & ((Y == top_y + 14) | (Y == top_y + 15) | (Y == S - 14))
        spine = np.where(band[..., None], np.array((212, 198, 160), np.float32), col * (0.90 + gpl[..., None] * 0.18))
        books_rgb = np.where(mask[..., None], spine, books_rgb)
        books_hh = np.where(mask, 0.62, books_hh)
    save64("l13_bookshelf_books", books_rgb, books_hh, np.full((S, S), 0.24, np.float32), 0.04, 0.30)

    # 5. Retro off-white knob microwave front (dark glass window on left, dial & faint green LED on right)
    mw_rgb = np.array((224, 220, 210), np.float32) * (1.0 + gp[..., None] * 0.06)
    mw_sm = np.full((S, S), 0.62, np.float32)
    mw_f0 = np.full((S, S), 0.04, np.float32)
    mw_em = np.zeros((S, S), np.float32)
    win_frame = (X >= 12) & (X <= 84) & (Y >= 22) & (Y <= 106)
    win_glass = (X >= 18) & (X <= 78) & (Y >= 28) & (Y <= 100)
    led = (X >= 96) & (X <= 116) & (Y >= 26) & (Y <= 38)
    dial1 = np.hypot(X - 106, Y - 62) <= 7
    dial2 = np.hypot(X - 106, Y - 88) <= 7
    mw_rgb = np.where(win_frame[..., None], np.array((56, 56, 60), np.float32), mw_rgb)
    mw_rgb = np.where(win_glass[..., None], np.array((24, 30, 32), np.float32), mw_rgb)
    mw_rgb = np.where(led[..., None], np.array((96, 192, 118), np.float32), mw_rgb)
    mw_rgb = np.where((dial1 | dial2)[..., None], np.array((70, 70, 74), np.float32), mw_rgb)
    mw_sm = np.where(win_glass, 0.90, mw_sm).astype(np.float32)
    mw_f0 = np.where(win_glass, 0.12, mw_f0).astype(np.float32)
    mw_em = np.where(led, 0.45, mw_em).astype(np.float32)
    save64("l13_microwave_front", mw_rgb, 0.54, mw_sm, mw_f0, 0.0, mw_em)

    # 6. Painted cast-iron radiator enamel
    rad_rgb = np.array((198, 194, 184), np.float32) * (0.94 + gm[..., None] * 0.16 + gt[..., None] * 0.08)
    save64("l13_radiator_iron", rad_rgb, 0.50 + gm * 0.18, np.full((S, S), 0.44, np.float32), 0.35, 0.05)

    # 7. Retro warm-cream speckled laminate dinette tabletop
    speck = pfbm(S, 1388, 2, grids=(32, 64, 128))
    din_rgb = np.array((224, 214, 192), np.float32) * (0.92 + gt[..., None] * 0.12 + (speck[..., None] - 0.5) * 0.14)
    save64("l13_dinette_top", din_rgb, 0.52 + gt * 0.04, np.full((S, S), 0.60, np.float32), 0.04, 0.0)


def build_models() -> None:
    porc = tex("l13_porcelain_glazed")
    enam = tex("l13_fridge_enamel")
    mirr = tex("l13_vanity_mirror")
    oak = tex("l13_wood_oak_light")
    wdoor = tex("l13_wardrobe_door")
    wdark = tex("l13_wood_dark")
    chrome = tex("l13_metal_chrome")
    black = tex("l13_metal_black")
    towel = tex("l13_blue_towel")
    books = tex("l13_bookshelf_books")
    mwf = tex("l13_microwave_front")
    rad = tex("l13_radiator_iron")
    dtop = tex("l13_dinette_top")

    # 1. l13_toilet (back tank at z=11..15 facing NORTH z=0)
    facing_block("l13_toilet", [
        box([4.5, 0, 4.5], [11.5, 4.5, 13.5], "#porc"),     # pedestal base
        box([3.5, 4.5, 2.5], [12.5, 8.2, 11.5], "#porc"),    # lower bowl shell
        box([3.8, 8.2, 2.8], [12.2, 9.0, 11.2], "#seat"),    # seat rim
        box([3.2, 8.0, 10.8], [12.8, 14.5, 15.0], "#porc"),  # rear cistern tank
        box([2.8, 14.2, 10.5], [13.2, 15.0, 15.2], "#porc"), # tank lid
        box([2.6, 12.6, 11.4], [3.3, 13.4, 12.8], "#chr"),   # chrome flush lever
    ], {"porc": porc, "seat": enam, "chr": chrome, "particle": porc})

    # 2. l13_bath_vanity (front at z=1, mirror mounted along back z=14.6..15.8)
    facing_block("l13_bath_vanity", [
        box([1.2, 0, 2.5], [14.8, 1.4, 15.0], "#cab"),       # toe kick plinth
        box([1, 1.4, 1.8], [15, 8.6, 15.0], "#cab"),         # vanity cabinet body
        box([1.4, 1.8, 1.2], [7.8, 8.2, 1.8], "#door"),      # left cabinet door
        box([8.2, 1.8, 1.2], [14.6, 8.2, 1.8], "#door"),     # right cabinet door
        box([6.9, 5.2, 0.8], [7.5, 6.6, 1.2], "#chr"),       # left handle
        box([8.5, 5.2, 0.8], [9.1, 6.6, 1.2], "#chr"),       # right handle
        box([0.8, 8.6, 1.2], [15.2, 9.8, 15.2], "#porc"),    # countertop
        box([3.2, 9.8, 3.0], [12.8, 10.4, 11.5], "#porc"),   # raised basin rim
        box([7.3, 9.8, 12.2], [8.7, 11.8, 13.6], "#chr"),    # faucet stem
        box([7.4, 11.2, 9.2], [8.6, 11.8, 12.4], "#chr"),    # faucet spout
        box([2.2, 11.2, 14.5], [13.8, 16.0, 15.7], "#oak"),  # mirror wood frame
        custom_box([2.8, 11.6, 14.2], [13.2, 15.6, 14.6], "#mirr", uv=[0, 0, 16, 16]),
    ], {"cab": enam, "door": enam, "oak": oak, "porc": porc, "chr": chrome, "mirr": mirr, "particle": enam})

    # 3. l13_towel_rack (wall-mounted with back flush at z=16, blue bath towel hanging forward)
    facing_block("l13_towel_rack", [
        box([2.5, 12.4, 14.6], [3.5, 13.6, 16.0], "#chr"),   # left wall mount
        box([12.5, 12.4, 14.6], [13.5, 13.6, 16.0], "#chr"), # right wall mount
        box([2.0, 12.7, 13.4], [14.0, 13.3, 14.6], "#chr"),  # horizontal rail
        box([3.8, 5.2, 12.6], [12.2, 13.6, 14.0], "#towel"), # folded bath towel front fold
        box([4.0, 6.2, 14.0], [12.0, 13.4, 14.6], "#towel"), # back layer of towel
    ], {"chr": chrome, "towel": towel, "particle": towel})

    # 4. l13_wardrobe_lower (solid lower oak wardrobe flush at z=16)
    facing_block("l13_wardrobe_lower", [
        box([1.2, 0, 2.2], [14.8, 1.5, 16.0], "#oak"),       # base plinth
        box([1.0, 1.5, 2.0], [15.0, 16.0, 16.0], "#oak"),    # lower carcass
        box([1.4, 2.0, 1.3], [7.8, 15.8, 2.0], "#wdoor"),    # left door panel
        box([8.2, 2.0, 1.3], [14.6, 15.8, 2.0], "#wdoor"),   # right door panel
        box([6.8, 12.5, 0.9], [7.4, 14.5, 1.3], "#chr"),     # left pull
        box([8.6, 12.5, 0.9], [9.2, 14.5, 1.3], "#chr"),     # right pull
    ], {"oak": oak, "wdoor": wdoor, "chr": chrome, "particle": oak})

    # 5. l13_wardrobe_upper (upper continuation for 2-block tall wardrobe at dy=2)
    facing_block("l13_wardrobe_upper", [
        box([1.0, 0, 2.0], [15.0, 13.8, 16.0], "#oak"),      # upper carcass
        box([1.4, 0.3, 1.3], [7.8, 13.2, 2.0], "#wdoor"),    # left upper door
        box([8.2, 0.3, 1.3], [14.6, 13.2, 2.0], "#wdoor"),   # right upper door
        box([6.8, 1.5, 0.9], [7.4, 3.2, 1.3], "#chr"),       # left lower pull
        box([8.6, 1.5, 0.9], [9.2, 3.2, 1.3], "#chr"),       # right lower pull
        box([0.6, 13.8, 1.2], [15.4, 15.2, 16.0], "#oak"),   # crown molding top lip
    ], {"oak": oak, "wdoor": wdoor, "chr": chrome, "particle": oak})

    # 6. l13_bookshelf (full-height 1-block bookcase flush at z=16, 3 shelves of old books)
    facing_block("l13_bookshelf", [
        box([1, 0, 14.8], [15, 16, 16.0], "#wood"),          # backboard
        box([1, 0, 2.0], [2.2, 16, 15.0], "#wood"),          # left stile
        box([13.8, 0, 2.0], [15, 16, 15.0], "#wood"),        # right stile
        box([2.2, 0, 2.2], [13.8, 1.2, 15.0], "#wood"),      # bottom shelf
        box([2.2, 5.2, 2.2], [13.8, 6.2, 15.0], "#wood"),    # mid shelf 1
        box([2.2, 10.2, 2.2], [13.8, 11.2, 15.0], "#wood"),  # mid shelf 2
        box([1.0, 15.0, 1.8], [15.0, 16.0, 15.2], "#wood"),  # top board
        custom_box([2.4, 1.2, 3.2], [13.6, 5.2, 13.8], "#books", uv=[0, 2, 16, 16]),
        custom_box([2.4, 6.2, 3.4], [13.6, 10.2, 13.8], "#books", uv=[3, 2, 16, 16]),
        custom_box([2.4, 11.2, 3.0], [13.6, 15.0, 13.8], "#books", uv=[6, 2, 16, 16]),
    ], {"wood": wdark, "books": books, "particle": wdark})

    # 7. l13_microwave (grounded retro white microwave + timber/enamel utility cart, dy=1)
    facing_block("l13_microwave", [
        box([2.0, 0, 2.0], [3.2, 8.0, 3.2], "#oak"),
        box([12.8, 0, 2.0], [14.0, 8.0, 3.2], "#oak"),
        box([2.0, 0, 12.8], [3.2, 8.0, 14.0], "#oak"),
        box([12.8, 0, 12.8], [14.0, 8.0, 14.0], "#oak"),
        box([2.2, 2.2, 2.2], [13.8, 3.0, 13.8], "#enam"),    # lower cart shelf
        box([1.5, 8.0, 1.5], [14.5, 9.0, 14.5], "#oak"),     # cart top
        box([2.2, 9.0, 3.2], [13.8, 15.2, 13.6], "#enam"),   # microwave housing
        custom_box([2.2, 9.2, 2.8], [13.8, 15.0, 3.2], "#front", uv=[0, 0, 16, 16], emission=4),
        box([9.2, 10.4, 2.3], [9.8, 13.6, 2.8], "#chr"),     # vertical door handle
    ], {"oak": oak, "enam": enam, "front": mwf, "chr": chrome, "particle": enam})

    # 8. l13_radiator (cast-iron ribbed steam radiator against back wall z=16)
    rad_els = [
        box([1.5, 1.2, 14.6], [2.5, 2.4, 16.0], "#blk"),     # left lower bracket
        box([13.5, 1.2, 14.6], [14.5, 2.4, 16.0], "#blk"),   # right lower bracket
        box([1.8, 2.0, 12.2], [14.2, 3.0, 13.4], "#rad"),    # bottom manifold
        box([1.8, 9.0, 12.2], [14.2, 10.0, 13.4], "#rad"),   # top manifold
        box([0.8, 2.0, 12.3], [1.8, 3.4, 13.3], "#chr"),     # side steam valve
    ]
    for rx in (2.2, 4.0, 5.8, 7.6, 9.4, 11.2, 13.0):
        rad_els.append(box([rx, 0.8, 11.2], [rx + 1.0, 10.8, 14.6], "#rad"))
    facing_block("l13_radiator", rad_els, {"rad": rad, "blk": black, "chr": chrome, "particle": rad})

    # 9. l13_dinette_table (retro 4-leg laminate kitchen dinette table)
    facing_block("l13_dinette_table", [
        box([1.5, 0, 1.5], [2.6, 12.6, 2.6], "#chr"),
        box([13.4, 0, 1.5], [14.5, 12.6, 2.6], "#chr"),
        box([1.5, 0, 13.4], [2.6, 12.6, 14.5], "#chr"),
        box([13.4, 0, 13.4], [14.5, 12.6, 14.5], "#chr"),
        box([2.0, 11.5, 2.0], [14.0, 12.8, 14.0], "#oak"),   # apron
        box([0.5, 12.8, 0.5], [15.5, 14.0, 15.5], "#top"),   # cream laminate top
    ], {"chr": chrome, "oak": oak, "top": dtop, "particle": dtop})


def main() -> None:
    build_textures()
    build_models()
    print("Generated Phase 1 textures, models, blockstates, items, and loot tables for 9 new l13_ blocks.")


if __name__ == "__main__":
    main()
