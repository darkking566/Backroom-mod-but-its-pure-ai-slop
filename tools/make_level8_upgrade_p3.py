"""Level 8 Phase 3 assets: climb holds, old plank bridges, spider glyphs, field notes & abandoned packs.

Standalone rerunnable generator (does NOT touch b07 / b09 / b12 / p1 / p2 scripts):
- l8_climb_hold (chipped limestone cliff handgrips, 6-direction facing)
- l8_old_plank_bridge (weathered plank slab, cracked=false/true, 4 horizontal facings)
- l8_spider_glyph (glowing #8CFFA0 arachnid rune cutout, 6-direction facing, high labPBR emissive)
- l8_field_note (3 paper variants, 4 horizontal facings)
- l8_abandoned_pack (looted=false/true canvas explorer pack, 4 horizontal facings)

Run from repo root:
  $env:USERPROFILE\\miniconda3\\python.exe tools/make_level8_upgrade_p3.py
  $env:USERPROFILE\\miniconda3\\python.exe tools/resize_realistic.py
  $env:USERPROFILE\\miniconda3\\python.exe tools/make_level_block_drops.py
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level8_upgrade_p1 as p1  # noqa: E402

l7 = p1.l7
pfbm = p1.pfbm
S, X, Y = p1.S, p1.X, p1.Y
MODELS = p1.MODELS
STATES = p1.STATES
tex = p1.tex
dump = p1.dump
box = p1.box
save_tex64 = p1.save_tex64
prop_model = p1.prop_model
facing_states = p1.facing_states
block_item = p1.block_item
self_drop = p1.self_drop


SIX_DIR_ROT = {
    "up": {},
    "down": {"x": 180},
    "north": {"x": 90},
    "south": {"x": 90, "y": 180},
    "west": {"x": 90, "y": 270},
    "east": {"x": 90, "y": 90},
}


def six_dir_states(name, model_name):
    variants = {}
    for d, rot in SIX_DIR_ROT.items():
        v = {"model": tex(model_name)}
        v.update(rot)
        variants[f"facing={d}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})


def build_climb_hold():
    g = l7.photo("Rock030", 8701)
    gv = l7.photo("Gravel022", 8702)
    n = pfbm(S, 8703, 3, grids=(8, 16, 32))
    rgb = l7.tint((116, 118, 112), (68, 70, 68), n * 0.65) * (1.0 + (g * 0.20 + gv * 0.14)[..., None])
    wet = pfbm(S, 8704, 2) > 0.58
    rgb = np.where(wet[..., None], rgb * 0.80, rgb)
    chisel = (Y % 32 < 3) | (X % 40 < 2)
    rgb = np.where(chisel[..., None], rgb * 0.72, rgb)
    hh = 0.52 + g * 0.16 + np.where(chisel, -0.18, 0.05)
    sm = np.where(wet, 0.54, 0.22)
    save_tex64("l8_climb_hold", rgb, hh, sm, 0.04, 0.32)

    elements = [
        box([2.0, 0.0, 2.0], [7.5, 2.4, 5.5], "#stone"),
        box([8.5, 0.0, 6.0], [14.5, 2.8, 9.8], "#stone"),
        box([3.0, 0.0, 10.5], [10.0, 2.2, 14.0], "#stone"),
        box([9.5, 0.0, 2.2], [13.2, 1.5, 4.8], "#stone"),
    ]
    prop_model("l8_climb_hold", {"stone": "l8_climb_hold"}, elements)
    six_dir_states("l8_climb_hold", "l8_climb_hold")
    block_item("l8_climb_hold")
    self_drop("l8_climb_hold")


def build_old_plank_bridge():
    n = pfbm(S, 8711, 3, grids=(8, 16, 32))
    g = l7.photo("Gravel022", 8712)
    grain = np.sin(X * 0.65 + n * 4.5) * 0.5 + 0.5
    wood = l7.tint((116, 92, 64), (66, 50, 34), grain * 0.7) * (1.0 + g[..., None] * 0.14)
    damp = pfbm(S, 8713, 3) < 0.34
    wood = np.where(damp[..., None], wood * np.array((0.76, 0.82, 0.70), np.float32), wood)
    save_tex64("l8_old_plank_bridge", wood, 0.50 + grain * 0.12, 0.20, 0.03, 0.45)

    split = wood.copy()
    crack = (np.abs(X - 64 + n * 10) < 5) | (np.abs(Y - 64 - n * 8) < 4)
    split = np.where(crack[..., None], split * 0.42, split)
    save_tex64("l8_old_plank_bridge_cracked", split, 0.48 - np.where(crack, 0.28, 0.0), 0.18, 0.03, 0.48)

    rope = l7.tint((136, 114, 78), (88, 72, 48), n * 0.5)
    save_tex64("l8_old_plank_rope", rope, 0.56, 0.12, 0.02, 0.55)

    intact_els = [
        box([0.0, 12.2, 0.5], [16.0, 15.8, 4.8], "#wood"),
        box([0.0, 12.0, 5.6], [16.0, 15.6, 10.2], "#wood"),
        box([0.0, 12.3, 11.0], [16.0, 15.9, 15.5], "#wood"),
        box([1.8, 11.8, 0.2], [3.2, 16.0, 15.8], "#rope"),
        box([12.8, 11.8, 0.2], [14.2, 16.0, 15.8], "#rope"),
    ]
    cracked_els = [
        box([0.0, 12.0, 0.5], [7.4, 15.4, 4.8], "#wood"),
        box([8.4, 11.5, 0.8], [16.0, 15.0, 5.0], "#wood"),
        box([0.0, 11.3, 6.0], [6.4, 14.8, 10.0], "#wood"),
        box([9.8, 11.6, 6.2], [16.0, 15.1, 10.2], "#wood"),
        box([0.5, 12.1, 11.2], [8.2, 15.6, 15.4], "#wood"),
        box([9.0, 11.7, 11.4], [15.8, 15.2, 15.5], "#wood"),
        box([1.8, 11.7, 0.2], [3.0, 15.7, 15.7], "#rope"),
        box([13.0, 11.4, 0.4], [14.1, 15.4, 15.6], "#rope"),
    ]
    prop_model("l8_old_plank_bridge", {"wood": "l8_old_plank_bridge", "rope": "l8_old_plank_rope"}, intact_els)
    prop_model("l8_old_plank_bridge_cracked", {"wood": "l8_old_plank_bridge_cracked", "rope": "l8_old_plank_rope"}, cracked_els)

    variants = {}
    for d, rot in p1.FACING_Y.items():
        for cr, mod in (("false", "l8_old_plank_bridge"), ("true", "l8_old_plank_bridge_cracked")):
            v = {"model": tex(mod)}
            if rot:
                v["y"] = rot
            variants[f"facing={d},cracked={cr}"] = v
    dump(STATES / "l8_old_plank_bridge.json", {"variants": variants})
    block_item("l8_old_plank_bridge")
    self_drop("l8_old_plank_bridge")


def build_spider_glyph():
    # 64x64 sickly-green glowing arachnid glyph (alpha cutout + high labPBR Blue emissive)
    sz = 64
    gx, gy = np.meshgrid(np.arange(sz, dtype=np.float32), np.arange(sz, dtype=np.float32))
    mask = np.zeros((sz, sz), bool)
    # Central hourglass diamond + eyes
    mask |= (np.abs(gx - 31.5) * 1.4 + np.abs(gy - 31.5) <= 9.5)
    mask &= ~((np.abs(gx - 31.5) <= 2.2) & (np.abs(gy - 31.5) <= 2.2))
    # Outer ritual ring broken into 4 arcs
    rad = np.hypot(gx - 31.5, gy - 31.5)
    ring = (rad >= 22.0) & (rad <= 25.0) & ((np.abs(gx - 31.5) > 5.0) | (np.abs(gy - 31.5) > 5.0))
    mask |= ring
    # 8 jagged spider legs radiating outward
    for sgnx in (-1.0, 1.0):
        for ly, slope, midx in ((22.0, -0.55, 16.0), (28.0, -0.22, 19.0), (35.0, 0.22, 19.0), (42.0, 0.58, 15.0)):
            dx = (gx - 31.5) * sgnx
            inner = (dx >= 7.0) & (dx <= midx) & (np.abs(gy - (ly + (dx - 7.0) * slope)) <= 1.45)
            outer = (dx >= midx - 0.5) & (dx <= 28.0) & (np.abs(gy - (ly + (midx - 7.0) * slope + (dx - midx) * slope * 1.6)) <= 1.25)
            mask |= inner | outer

    rgba = np.zeros((sz, sz, 4), np.uint8)
    core = mask & (rad < 20.0)
    rgba[mask, 0] = np.where(core[mask], 140, 88)
    rgba[mask, 1] = np.where(core[mask], 255, 224)
    rgba[mask, 2] = np.where(core[mask], 160, 118)
    rgba[mask, 3] = 255

    norm = np.zeros((sz, sz, 4), np.uint8)
    norm[..., 0] = 128
    norm[..., 1] = 128
    norm[..., 2] = 255
    norm[..., 3] = 255

    spec = np.zeros((sz, sz, 4), np.uint8)
    spec[mask, 0] = 60   # smoothness
    spec[mask, 1] = 0    # dielectric F0
    spec[..., 2] = 0     # porosity
    spec[..., 3] = np.where(mask, np.where(core, 244, 216), 0)  # labPBR 1.3 emission in Alpha (0..254)

    for folder in (l7.TEX_BASE, l7.TEX_REAL):
        folder.mkdir(parents=True, exist_ok=True)
        Image.fromarray(rgba, "RGBA").save(folder / "l8_spider_glyph.png")
    Image.fromarray(norm, "RGBA").save(l7.TEX_REAL / "l8_spider_glyph_n.png")
    Image.fromarray(spec, "RGBA").save(l7.TEX_REAL / "l8_spider_glyph_s.png")

    dump(MODELS / "l8_spider_glyph.json", {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "render_type": "minecraft:cutout",
        "textures": {
            "glyph": tex("l8_spider_glyph"),
            "particle": tex("l8_spider_glyph"),
        },
        "elements": [{
            "from": [1.0, 0.1, 1.0],
            "to": [15.0, 0.1, 15.0],
            "shade": False,
            "light_emission": 10,
            "faces": {
                "up": {"uv": [0, 0, 16, 16], "texture": "#glyph"},
                "down": {"uv": [0, 0, 16, 16], "texture": "#glyph"},
            },
        }],
    })
    six_dir_states("l8_spider_glyph", "l8_spider_glyph")
    block_item("l8_spider_glyph")


def build_field_notes():
    variants = {}
    for v_idx, seed in ((0, 8721), (1, 8722), (2, 8723)):
        g = l7.photo("Fabric028", seed)
        n = pfbm(S, seed + 1, 3)
        c0 = (212, 194, 152) if v_idx == 0 else (200, 196, 176) if v_idx == 1 else (196, 176, 134)
        c1 = (164, 146, 108) if v_idx == 0 else (150, 146, 126) if v_idx == 1 else (142, 122, 86)
        paper = l7.tint(c0, c1, n * 0.6) * (1.0 + g[..., None] * 0.12)
        lines = ((Y % 16) >= 6) & ((Y % 16) <= 8) & (X >= 18) & (X <= 108) & (pfbm(S, seed + 2, 3) > 0.36)
        ink = np.array((46, 42, 38) if v_idx != 2 else (86, 30, 26), np.float32)
        paper = np.where(lines[..., None], ink, paper)
        stain = pfbm(S, seed + 3, 2) < 0.22
        paper = np.where(stain[..., None], paper * 0.72, paper)
        tex_name = f"l8_field_note_{v_idx}"
        save_tex64(tex_name, paper, 0.50 + g * 0.08, 0.16, 0.02, 0.55)
        els = [
            box([2.2, 0.0, 2.5], [13.5, 0.45, 13.8], "#paper"),
            box([9.2, 0.45, 3.0], [13.2, 0.75, 7.2], "#paper") if v_idx == 0
            else box([3.0, 0.45, 4.0], [12.5, 0.75, 12.2], "#paper"),
        ]
        prop_model(tex_name, {"paper": tex_name}, els)
        for d, rot in p1.FACING_Y.items():
            entry = {"model": tex(tex_name)}
            if rot:
                entry["y"] = rot
            variants[f"facing={d},variant={v_idx}"] = entry
    dump(STATES / "l8_field_note.json", {"variants": variants})
    block_item("l8_field_note", tex("l8_field_note_0"))
    self_drop("l8_field_note")


def build_abandoned_pack():
    f_canvas = l7.photo("Fabric030", 8731)
    f_leather = l7.photo("Leather026", 8732)
    n = pfbm(S, 8733, 3)
    pack = l7.tint((112, 92, 62), (72, 58, 38), n * 0.65) * (1.0 + f_canvas[..., None] * 0.16)
    save_tex64("l8_abandoned_pack", pack, 0.52 + f_canvas * 0.14, 0.16, 0.03, 0.50)

    strap = l7.tint((68, 44, 28), (44, 28, 18), n * 0.5) * (1.0 + f_leather[..., None] * 0.18)
    buckle = np.zeros_like(strap)
    buckle[:] = (164, 138, 72)
    is_buckle = (np.abs(X - 64) <= 10) & (np.abs(Y - 64) <= 10)
    strap_rgb = np.where(is_buckle[..., None], buckle, strap)
    save_tex64("l8_abandoned_pack_strap", strap_rgb, 0.55, np.where(is_buckle, 0.75, 0.25),
               np.where(is_buckle, 0.85, 0.04), np.where(is_buckle, 0.0, 0.25))

    dark_in = l7.tint((28, 22, 18), (16, 12, 10), n * 0.5)
    save_tex64("l8_abandoned_pack_inside", dark_in, 0.40, 0.12, 0.02, 0.60)

    full_els = [
        box([3.2, 0.0, 3.8], [12.8, 9.8, 11.8], "#pack"),
        box([3.8, 9.2, 4.0], [12.2, 11.8, 12.2], "#pack"),   # top flap
        box([3.5, 9.8, 11.0], [12.5, 12.2, 14.0], "#strap"),  # rolled bedroll/strap at back
        box([2.2, 1.5, 5.0], [3.4, 7.5, 10.2], "#pack"),      # left side pouch
        box([12.6, 1.5, 5.0], [13.8, 7.5, 10.2], "#pack"),    # right side pouch
        box([5.0, 2.0, 3.4], [6.4, 10.2, 4.1], "#strap"),     # left harness strap
        box([9.6, 2.0, 3.4], [11.0, 10.2, 4.1], "#strap"),    # right harness strap
    ]
    looted_els = [
        box([3.0, 0.0, 4.2], [13.0, 5.5, 12.0], "#pack"),
        box([4.2, 5.5, 5.2], [11.8, 6.2, 10.8], "#inside"),   # open empty mouth
        box([3.8, 5.6, 10.8], [12.2, 7.4, 14.2], "#strap"),   # thrown-back flap
        box([2.0, 0.5, 5.5], [3.2, 4.5, 9.8], "#pack"),
        box([12.8, 0.5, 5.5], [14.0, 4.5, 9.8], "#pack"),
    ]
    prop_model("l8_abandoned_pack", {
        "pack": "l8_abandoned_pack",
        "strap": "l8_abandoned_pack_strap",
    }, full_els)
    prop_model("l8_abandoned_pack_looted", {
        "pack": "l8_abandoned_pack",
        "strap": "l8_abandoned_pack_strap",
        "inside": "l8_abandoned_pack_inside",
    }, looted_els)

    variants = {}
    for d, rot in p1.FACING_Y.items():
        for lt, mod in (("false", "l8_abandoned_pack"), ("true", "l8_abandoned_pack_looted")):
            v = {"model": tex(mod)}
            if rot:
                v["y"] = rot
            variants[f"facing={d},looted={lt}"] = v
    dump(STATES / "l8_abandoned_pack.json", {"variants": variants})
    block_item("l8_abandoned_pack")
    self_drop("l8_abandoned_pack")


def main():
    build_climb_hold()
    build_old_plank_bridge()
    build_spider_glyph()
    build_field_notes()
    build_abandoned_pack()
    print("Level 8 Phase 3 assets written successfully.")


if __name__ == "__main__":
    main()
