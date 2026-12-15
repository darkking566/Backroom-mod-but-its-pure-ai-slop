"""Level 9 Phase 2 assets (六大據點與樹屋酒吧翻新 ＋ 據點家具去原版化).

Standalone rerunnable generator (does NOT touch make_level9_assets.py or p1):
- 3 architectural 128px seamless blocks: l9_outpost_concrete, l9_aeg_panel, l9_gothic_arch
- 11 realistic 64px settlement furniture & faction props (multi-element models [0..16]):
  l9_service_counter, l9_radio_console, l9_clinic_bed_side, l9_iv_stand,
  l9_lab_equipment, l9_market_shelf, l9_sandbag, l9_meat_freezer (2-tall BigProp),
  l9_eye_jar, l9_bar_counter, l9_bottle_rack

Run from repo root:
  ~/miniconda3/python tools/make_level9_upgrade_p2.py
  ~/miniconda3/python tools/resize_realistic.py
  ~/miniconda3/python tools/make_level_block_drops.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402
from make_level9_upgrade_p1 import (  # noqa: E402
    box,
    box_full,
    cube_variants,
    dump,
    facing_states,
    big_prop_states,
    item,
    prop_model,
    save_tex64,
    self_drop,
    tex,
    tex_chrome,
    tex_formica,
    tex_porcelain,
)

l7.TEX_BASE = l7.ASSETS / "textures/block/level9"
l7.TEX_REAL = l7.REAL / "textures/block/level9"
MODELS = l7.ASSETS / "models/block/level9"
STATES = l7.ASSETS / "blockstates"

S = l7.S
X, Y = l7.X, l7.Y


# ------------------------------------------------------------------ 128px architectural blocks

def make_outpost_concrete(seed, cracked=False):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    damp = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.62) * 3.8, 0, 1)
    seam = (Y % 64 < 2) | ((X % 64 < 2) & ((Y // 64) % 2 == 0))
    rgb = l7.tint((118, 122, 118), (94, 98, 96), n * 0.65) * (1.0 + g[..., None] * 0.14)
    rgb = rgb + (np.array((62, 68, 60), np.float32) - rgb) * (damp[..., None] * 0.45)
    rgb = np.where(seam[..., None], rgb * 0.68, rgb)
    tie_holes = ((np.hypot((X % 64) - 16, (Y % 64) - 16) < 2.5)
                 | (np.hypot((X % 64) - 48, (Y % 64) - 48) < 2.5))
    rgb = np.where(tie_holes[..., None], rgb * 0.55, rgb)
    hh = 0.55 + g * 0.14 - np.where(seam, 0.25, 0.0) - np.where(tie_holes, 0.22, 0.0)
    if cracked:
        crack = np.abs(X - Y * 0.8 + (n - 0.5) * 18) < 1.6
        rgb = np.where(crack[..., None], rgb * 0.52, rgb)
        hh = np.where(crack, 0.15, hh)
    return rgb, hh, np.where(damp > 0.3, 0.45, 0.18), 0.04, 0.42


def make_aeg_panel(seed):
    g = l7.photo("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((58, 60, 64), (42, 44, 48), n) * (1.0 + g[..., None] * 0.18)
    # Center red-black A.E.G. hazard stripe waist band (Y 48..79)
    band = (Y >= 48) & (Y < 80)
    trim = ((Y >= 45) & (Y < 48)) | ((Y >= 80) & (Y < 83))
    diag = ((X + Y) // 16) % 2 == 0
    stripe_rgb = np.where(diag[..., None], np.array((156, 32, 32), np.float32), np.array((28, 28, 30), np.float32))
    rgb = np.where(band[..., None], stripe_rgb * (1.0 + g[..., None] * 0.15), rgb)
    rgb = np.where(trim[..., None], np.array((86, 88, 92), np.float32), rgb)
    # Rivet joints near edges
    seam = (X < 2) | (X >= S - 2) | (Y < 2) | (Y >= S - 2)
    rivet = (np.hypot((X % 32) - 8, (Y % 32) - 8) < 2.0) & ((Y < 44) | (Y >= 84))
    rgb = np.where(seam[..., None], rgb * 0.55, rgb)
    rgb = np.where(rivet[..., None], np.array((118, 120, 124), np.float32), rgb)
    hh = 0.55 + g * 0.16 - np.where(seam, 0.25, 0.0) + np.where(rivet, 0.2, 0.0)
    return rgb, hh, 0.42, 185 / 255, 0.04


def make_gothic_stone(seed):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    rgb = l7.tint((44, 44, 48), (28, 28, 32), n) * (1.0 + g[..., None] * 0.22)
    mortar = (Y % 32 < 2) | ((X % 64 < 2) & ((Y // 32) % 2 == 0)) | ((((X + 32) % 64) < 2) & ((Y // 32) % 2 == 1))
    rgb = np.where(mortar[..., None], rgb * 0.65, rgb)
    hh = np.where(mortar, 0.25, 0.6 + g * 0.2)
    return rgb, hh, 0.2, 0.04, 0.35


def build_architectural():
    cube_variants("l9_outpost_concrete", [
        ("", make_outpost_concrete(2101, False)),
        ("_v1", make_outpost_concrete(2111, False)),
        ("_3", make_outpost_concrete(2121, True)),
    ])
    cube_variants("l9_aeg_panel", [
        ("", make_aeg_panel(2141)),
        ("_v1", make_aeg_panel(2151)),
    ])

    # l9_gothic_arch: 3D pointed dark-stone gothic frame with symmetric wrought iron bars (no facing property needed)
    stone_f = make_gothic_stone(2161)
    l7.save_pbr("l9_gothic_arch_stone", np.clip(stone_f[0], 0, 255), *stone_f[1:])
    iron_f = (np.full((S, S, 3), (36, 38, 42), np.float32) * (1.0 + l7.photo("Metal049A", 2165)[..., None] * 0.25),
              np.full((S, S), 0.55, np.float32), 0.5, 220 / 255, 0.02)
    l7.save_pbr("l9_wrought_iron", np.clip(iron_f[0], 0, 255), *iron_f[1:])

    prop_model("l9_gothic_arch", {"s": "l9_gothic_arch_stone", "i": "l9_wrought_iron"}, [
        box([0, 0, 0], [3, 16, 16], "#s"),      # left pier
        box([13, 0, 0], [16, 16, 16], "#s"),    # right pier
        box([3, 13, 0], [13, 16, 16], "#s"),    # top lintel
        box([3, 10, 0], [6, 13, 16], "#s"),     # left arch shoulder
        box([10, 10, 0], [13, 13, 16], "#s"),   # right arch shoulder
        box([3, 0, 6.5], [13, 1, 9.5], "#s"),   # sill
        # Cross iron bars centered on Z (works along both N/S & E/W perimeter walls)
        box([5.5, 1, 7.5], [6.5, 13, 8.5], "#i"),
        box([9.5, 1, 7.5], [10.5, 13, 8.5], "#i"),
        box([7.5, 1, 5.5], [8.5, 13, 6.5], "#i"),
        box([7.5, 1, 9.5], [8.5, 13, 10.5], "#i"),
        box([3, 6.5, 7.5], [13, 7.5, 8.5], "#i"),
    ], "l9_gothic_arch_stone")
    dump(STATES / "l9_gothic_arch.json", {"variants": {"": {"model": tex("l9_gothic_arch")}}})
    item("l9_gothic_arch")
    self_drop("l9_gothic_arch")


# ------------------------------------------------------------------ 64px settlement props

def tex_dark_walnut(seed, brass_rail=False):
    g = l7.photo("Wood049", seed)
    grain = np.sin(X * l7.TAU / S * 3 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    rgb = l7.tint((86, 54, 34), (58, 36, 22), grain) * (1.0 + g[..., None] * 0.25)
    trim = (Y < 8) | (Y >= S - 8) | (X % 64 < 3)
    rgb = np.where(trim[..., None], rgb * 0.72, rgb)
    sm = np.full((S, S), 0.36, np.float32)
    f0 = np.full((S, S), 0.04, np.float32)
    if brass_rail:
        rail = (Y >= 106) & (Y <= 116)
        rgb = np.where(rail[..., None], np.array((178, 142, 68), np.float32), rgb)
        sm = np.where(rail, 0.75, sm)
        f0 = np.where(rail, 210 / 255, f0)
    return rgb, 0.5 + g * 0.16, sm, f0, 0.35


def tex_frosted_glass(seed, tint=(154, 178, 176)):
    g = l7.photo("Concrete019", seed)
    edge = (X < 6) | (X >= S - 6) | (Y < 6) | (Y >= S - 6)
    rgb = np.full((S, S, 3), tint, np.float32) * (1.0 + g[..., None] * 0.08)
    rgb = np.where(edge[..., None], np.array((118, 122, 124), np.float32), rgb)
    return rgb, np.full((S, S), 0.45, np.float32), np.where(edge, 0.4, 0.88), np.where(edge, 0.5, 0.14), 0.0


def tex_radio_panel(seed):
    g = l7.photo("Metal049A", seed)
    rgb = np.full((S, S, 3), (48, 52, 50), np.float32) * (1.0 + g[..., None] * 0.18)
    dial_win = (X >= 18) & (X < S - 18) & (Y >= 24) & (Y <= 52)
    freq_bar = (X >= 22) & (X < S - 22) & (Y >= 34) & (Y <= 40)
    ticks = dial_win & (X % 8 == 0) & (Y >= 28) & (Y <= 48)
    knobs = ((np.hypot(X - 30, Y - 86) < 10) | (np.hypot(X - 64, Y - 86) < 10)
             | (np.hypot(X - 98, Y - 86) < 10))
    grill = (Y >= 58) & (Y <= 72) & (X >= 20) & (X < S - 20) & ((X % 4) < 2)
    rgb = np.where(dial_win[..., None], np.array((18, 28, 22), np.float32), rgb)
    rgb = np.where(ticks[..., None], np.array((98, 148, 112), np.float32), rgb)
    rgb = np.where(freq_bar[..., None], np.array((86, 198, 118), np.float32), rgb)
    rgb = np.where(grill[..., None], np.array((24, 26, 26), np.float32), rgb)
    rgb = np.where(knobs[..., None], np.array((136, 138, 134), np.float32), rgb)
    em = np.where(freq_bar, 0.55, 0.0)
    return rgb, 0.5 + g * 0.14, 0.42, 0.45, 0.04, em


def tex_burlap(seed):
    g = l7.photo("Concrete019", seed)
    weave = ((X // 3).astype(int) % 2) ^ ((Y // 3).astype(int) % 2)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((142, 128, 102), (104, 92, 72), n * 0.6 + weave * 0.25) * (1.0 + g[..., None] * 0.16)
    seam = (np.abs(Y - 64) < 3) | (np.abs(X - 64) < 2)
    rgb = np.where(seam[..., None], rgb * 0.7, rgb)
    hh = 0.5 + weave * 0.12 - np.where(seam, 0.2, 0.0)
    return rgb, hh, 0.12, 0.04, 0.65


def tex_freezer_metal(seed, door=True):
    g = l7.photo("Metal049A", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((188, 192, 194), (150, 154, 158), n * 0.45) * (1.0 + g[..., None] * 0.2)
    frost = np.clip((pfbm(S, seed + 3, 4, grids=(8, 16, 32)) - 0.68) * 5.0, 0, 1)
    rgb = rgb + (np.array((224, 232, 236), np.float32) - rgb) * (frost[..., None] * 0.4)
    if door:
        seam = (X < 8) | (X >= S - 8) | (Y < 8) | (Y >= S - 8)
        rgb = np.where(seam[..., None], rgb * 0.68, rgb)
        handle = (X >= 14) & (X <= 22) & (Y >= 40) & (Y <= 92)
        latch = (X >= 10) & (X <= 26) & (Y >= 60) & (Y <= 72)
        rgb = np.where(handle[..., None], np.array((116, 120, 124), np.float32), rgb)
        rgb = np.where(latch[..., None], np.array((82, 86, 90), np.float32), rgb)
    return rgb, 0.52 + g * 0.14, np.where(frost > 0.3, 0.45, 0.72), 220 / 255, 0.02


def tex_eye_formalin(seed):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((98, 152, 118), (64, 108, 84), n * 0.6) * (1.0 + g[..., None] * 0.1)
    em = np.full((S, S), 0.16, np.float32)
    for cx, cy, r_eye in ((44, 48, 18), (84, 58, 17), (58, 92, 18)):
        dist = np.hypot(X - cx, Y - cy)
        sclera = dist < r_eye
        iris = dist < (r_eye * 0.55)
        pupil = dist < (r_eye * 0.25)
        rgb = np.where(sclera[..., None], np.array((212, 214, 198), np.float32), rgb)
        rgb = np.where(iris[..., None], np.array((64, 96, 88), np.float32), rgb)
        rgb = np.where(pupil[..., None], np.array((14, 14, 16), np.float32), rgb)
        em = np.where(sclera & ~pupil, 0.38, em)
    glint = (X >= 16) & (X <= 22) & (Y >= 16) & (Y <= 112)
    rgb = np.where(glint[..., None], np.array((196, 224, 210), np.float32), rgb)
    return rgb, np.full((S, S), 0.5, np.float32), 0.88, 0.06, 0.0, em


def tex_market_goods(seed):
    g = l7.photo("Concrete019", seed)
    rgb = np.full((S, S, 3), (62, 50, 38), np.float32) * (1.0 + g[..., None] * 0.2)
    for tier_y in (20, 62, 102):
        # Shelf board
        board = (Y >= tier_y + 14) & (Y < tier_y + 20)
        rgb = np.where(board[..., None], np.array((98, 76, 52), np.float32), rgb)
        # Canned tins & supply pouches across tier
        for sx, cw, ch, col in (
            (10, 14, 16, (164, 62, 54)),
            (28, 12, 14, (176, 152, 68)),
            (44, 16, 16, (72, 118, 92)),
            (66, 20, 14, (132, 138, 142)),
            (92, 14, 16, (182, 168, 128)),
            (110, 10, 15, (68, 92, 134)),
        ):
            item_box = (X >= sx) & (X < sx + cw) & (Y >= tier_y + 14 - ch) & (Y < tier_y + 14)
            rgb = np.where(item_box[..., None], np.array(col, np.float32), rgb)
    return rgb, 0.52 + g * 0.12, 0.35, 0.1, 0.25


def tex_bottle_rack(seed):
    g = l7.photo("Wood049", seed)
    rgb = l7.tint((74, 48, 30), (54, 34, 20), pfbm(S, seed, 2)) * (1.0 + g[..., None] * 0.22)
    shelf = (Y >= 56) & (Y < 64) | (Y >= 112) & (Y < 122)
    rgb = np.where(shelf[..., None], np.array((96, 64, 40), np.float32), rgb)
    sm = np.full((S, S), 0.28, np.float32)
    for tier_base, cols in ((56, ((68, 128, 72), (162, 108, 42), (48, 92, 132), (144, 68, 52))),
                            (112, ((152, 112, 46), (72, 118, 78), (138, 54, 48), (82, 112, 136)))):
        for i, col in enumerate(cols):
            bx = 16 + i * 26
            body = (X >= bx) & (X < bx + 16) & (Y >= tier_base - 32) & (Y < tier_base)
            neck = (X >= bx + 5) & (X < bx + 11) & (Y >= tier_base - 44) & (Y < tier_base - 32)
            mask = body | neck
            rgb = np.where(mask[..., None], np.array(col, np.float32), rgb)
            sm = np.where(mask, 0.86, sm)
    return rgb, 0.52 + g * 0.14, sm, np.where(sm > 0.8, 0.1, 0.04), 0.15


def build_props():
    save_tex64("l9_walnut_wood", *tex_dark_walnut(2201, False))
    save_tex64("l9_bar_front", *tex_dark_walnut(2202, True))
    save_tex64("l9_formica_top", *tex_formica(2204))
    save_tex64("l9_counter_glass", *tex_frosted_glass(2205))
    save_tex64("l9_radio_panel", *tex_radio_panel(2210))
    save_tex64("l9_radio_body", *(
        np.full((S, S, 3), (58, 62, 60), np.float32) * (1.0 + l7.photo("Metal049A", 2212)[..., None] * 0.2),
        np.full((S, S), 0.5, np.float32), 0.4, 180 / 255, 0.05))
    save_tex64("l9_porcelain_p2", *tex_porcelain(2220))
    save_tex64("l9_chrome_p2", *tex_chrome(2222))
    save_tex64("l9_curtain_fabric", *(
        l7.tint((214, 212, 202), (186, 184, 174), pfbm(S, 2225, 3, grids=(8, 16, 32))),
        0.5 + np.sin(X * l7.TAU / S * 6) * 0.1, 0.12, 0.04, 0.55))
    save_tex64("l9_lab_scope", *(
        np.full((S, S, 3), (192, 194, 190), np.float32) * (1.0 + l7.photo("Metal049A", 2230)[..., None] * 0.18),
        np.full((S, S), 0.52, np.float32), 0.58, 120 / 255, 0.05))
    save_tex64("l9_lab_vials", *(
        l7.tint((92, 174, 148), (196, 148, 72), (X > 64).astype(np.float32)),
        np.full((S, S), 0.5, np.float32), 0.85, 0.1, 0.0, 0.18))
    save_tex64("l9_burlap", *tex_burlap(2240))
    save_tex64("l9_freezer_door", *tex_freezer_metal(2250, True))
    save_tex64("l9_freezer_side", *tex_freezer_metal(2252, False))
    save_tex64("l9_eye_jar_body", *tex_eye_formalin(2260))
    save_tex64("l9_market_goods", *tex_market_goods(2270))
    save_tex64("l9_bottle_rack", *tex_bottle_rack(2280))

    # 1. l9_service_counter
    prop_model("l9_service_counter", {"w": "l9_walnut_wood", "t": "l9_formica_top", "g": "l9_counter_glass"}, [
        box([0, 0, 1], [16, 10, 15], "#w"),
        box([0, 10, 0], [16, 11.5, 16], "#t"),
        box([0.5, 11.5, 1.5], [15.5, 16, 2.5], "#g"),
        box([0.5, 11.5, 1.2], [1.5, 16, 2.8], "#w"),
        box([14.5, 11.5, 1.2], [15.5, 16, 2.8], "#w"),
    ], "l9_walnut_wood")
    facing_states("l9_service_counter")
    item("l9_service_counter")
    self_drop("l9_service_counter")

    # 2. l9_radio_console
    prop_model("l9_radio_console", {"f": "l9_radio_panel", "b": "l9_radio_body", "m": "l9_chrome_p2", "w": "l9_walnut_wood"}, [
        box([1, 0, 1], [15, 8, 15], "#w"),      # lower desk
        box([1.5, 8, 3], [14.5, 13.5, 14], "#b"),  # transceiver box
        box_full([2, 8.5, 2.2], [14, 13, 3.2], "#f"), # front frequency display & dials
        box([12.5, 13.5, 9], [13.5, 16, 10], "#m"),   # whip antenna mast
        box([3.5, 8, 1], [5.5, 9.2, 2.5], "#b"),      # desk microphone base
    ], "l9_radio_panel")
    facing_states("l9_radio_console")
    item("l9_radio_console")
    self_drop("l9_radio_console")

    # 3. l9_clinic_bed_side
    prop_model("l9_clinic_bed_side", {"p": "l9_porcelain_p2", "m": "l9_chrome_p2", "c": "l9_curtain_fabric"}, [
        box([3, 0, 3], [13, 9, 13], "#p"),      # medical cabinet
        box([1, 0, 1], [2, 16, 2], "#m"),       # curtain rod pole
        box([1, 14.5, 1], [15, 15.5, 2], "#m"), # top rod rail
        box([2, 2, 1.2], [14.5, 14.5, 2.2], "#c"), # privacy drape
    ], "l9_porcelain_p2")
    facing_states("l9_clinic_bed_side")
    item("l9_clinic_bed_side")
    self_drop("l9_clinic_bed_side")

    # 4. l9_iv_stand
    prop_model("l9_iv_stand", {"m": "l9_chrome_p2", "b": "l9_curtain_fabric"}, [
        box([5, 0, 7.3], [11, 1.2, 8.7], "#m"), # base cross X
        box([7.3, 0, 5], [8.7, 1.2, 11], "#m"), # base cross Z
        box([7.4, 1.2, 7.4], [8.6, 15.5, 8.6], "#m"), # vertical mast
        box([5.5, 14.5, 7.5], [10.5, 15.5, 8.5], "#m"), # top hooks
        box([5.2, 10.5, 7], [7.2, 14, 9], "#b"), # saline bag
    ], "l9_chrome_p2")
    facing_states("l9_iv_stand")
    item("l9_iv_stand")
    self_drop("l9_iv_stand")

    # 5. l9_lab_equipment
    prop_model("l9_lab_equipment", {"t": "l9_formica_top", "s": "l9_lab_scope", "v": "l9_lab_vials", "b": "l9_radio_body"}, [
        box([1, 0, 2], [15, 8, 15], "#b"),       # lab bench base
        box([0.5, 8, 1.5], [15.5, 9.2, 15.5], "#t"), # chemical-resistant top
        box([2.5, 9.2, 6], [6, 10.2, 10], "#s"), # microscope stage
        box([4.2, 10.2, 8.5], [5.8, 14, 10], "#s"), # microscope arm
        box([3.2, 12.2, 6], [5.2, 14.2, 8], "#s"), # objective & eyepiece
        box([8.5, 9.2, 5.5], [13.5, 12, 9.5], "#b"), # centrifuge unit
        box([9, 9.2, 10.5], [14, 11.8, 13], "#v"),   # glowing test tube rack
    ], "l9_lab_scope")
    facing_states("l9_lab_equipment")
    item("l9_lab_equipment")
    self_drop("l9_lab_equipment")

    # 6. l9_market_shelf
    prop_model("l9_market_shelf", {"w": "l9_walnut_wood", "g": "l9_market_goods"}, [
        box([0.5, 0, 2], [2, 16, 14], "#w"),      # left frame
        box([14, 0, 2], [15.5, 16, 14], "#w"),    # right frame
        box([2, 0, 12.5], [14, 16, 14], "#w"),    # back panel
        box_full([2, 1, 3], [14, 15, 12.5], "#g"),# stocked canned & supply goods
    ], "l9_market_goods")
    facing_states("l9_market_shelf")
    item("l9_market_shelf")
    self_drop("l9_market_shelf")

    # 7. l9_sandbag
    prop_model("l9_sandbag", {"b": "l9_burlap"}, [
        box([0, 0, 2], [8, 4.5, 14], "#b"),
        box([8, 0, 2], [16, 4.5, 14], "#b"),
        box([1, 4.5, 2.5], [10, 9, 13.5], "#b"),
        box([10, 4.5, 2.5], [16, 9, 13.5], "#b"),
        box([2, 9, 3.5], [14, 13.5, 12.5], "#b"),
    ], "l9_burlap")
    facing_states("l9_sandbag")
    item("l9_sandbag")
    self_drop("l9_sandbag")

    # 8. l9_meat_freezer (2-block tall BigPropBlock)
    prop_model("l9_meat_freezer_p0", {"f": "l9_freezer_door", "s": "l9_freezer_side", "m": "l9_radio_body"}, [
        box([1, 0, 1], [15, 3, 15], "#m"),        # compressor plinth
        box([0.8, 3, 2], [15.2, 16, 15.2], "#s"), # lower cabinet body
        box_full([1.2, 3.5, 1.2], [14.8, 16, 2], "#f"),
    ], "l9_freezer_door")
    prop_model("l9_meat_freezer_p1", {"f": "l9_freezer_door", "s": "l9_freezer_side"}, [
        box([0.8, 0, 2], [15.2, 15.5, 15.2], "#s"), # upper cabinet body
        box_full([1.2, 0, 1.2], [14.8, 15, 2], "#f"),
    ], "l9_freezer_door")
    big_prop_states("l9_meat_freezer", 2)
    item("l9_meat_freezer", model=tex("l9_meat_freezer_p0"))
    self_drop("l9_meat_freezer")

    # 9. l9_eye_jar
    prop_model("l9_eye_jar", {"j": "l9_eye_jar_body", "m": "l9_radio_body"}, [
        box([4.2, 0, 4.2], [11.8, 1.5, 11.8], "#m"),  # weighted base
        box_full([4.5, 1.5, 4.5], [11.5, 10.5, 11.5], "#j"), # glass cylinder
        box([4.2, 10.5, 4.2], [11.8, 12, 11.8], "#m"), # lid cap
    ], "l9_eye_jar_body")
    facing_states("l9_eye_jar")
    item("l9_eye_jar")
    self_drop("l9_eye_jar")

    # 10. l9_bar_counter
    prop_model("l9_bar_counter", {"w": "l9_walnut_wood", "f": "l9_bar_front", "m": "l9_chrome_p2"}, [
        box([0, 0, 2], [16, 13.5, 15], "#w"),     # main cabinet
        box_full([0, 0, 1.4], [16, 13.5, 2], "#f"), # brass rail front
        box([0, 13.5, 0], [16, 15.5, 16], "#w"),  # wide top bar
        box([1, 2, 0.4], [15, 3, 1.4], "#m"),     # physical brass foot rail
    ], "l9_bar_front")
    facing_states("l9_bar_counter")
    item("l9_bar_counter")
    self_drop("l9_bar_counter")

    # 11. l9_bottle_rack
    prop_model("l9_bottle_rack", {"r": "l9_bottle_rack", "w": "l9_walnut_wood"}, [
        box([0.5, 1, 14.5], [15.5, 15, 16], "#w"),
        box_full([1, 2, 11.5], [15, 14.5, 14.5], "#r"),
    ], "l9_bottle_rack")
    facing_states("l9_bottle_rack")
    item("l9_bottle_rack")
    self_drop("l9_bottle_rack")


def main():
    build_architectural()
    build_props()
    print("generated Phase 2 architectural blocks (3) and props (11)")


if __name__ == "__main__":
    main()
