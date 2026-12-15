"""Level 9 Phase 3 assets (後排變形怪屋 ＋ 地標材質去原版化 ＋ 機場航廈).

Standalone rerunnable generator (does NOT touch p1/p2/base scripts):
- 11 seamless 128px labPBR architectural/anomaly blocks:
  l9_moth_cocoon, l9_corroded_wood, l9_clump_flesh, l9_clump_limb,
  l9_play_tube, l9_play_tube_window, l9_play_metal, l9_timber_daub,
  l9_thatch_roof, l9_terminal_glass, l9_terminal_panel
- 2 realistic 64px airport props ([0..16]): l9_departure_board, l9_runway_light

Run from repo root:
  ~/miniconda3/python tools/make_level9_upgrade_p3.py
  ~/miniconda3/python tools/resize_realistic.py
  ~/miniconda3/python tools/make_level_block_drops.py
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402
from make_level9_upgrade_p1 import (  # noqa: E402
    box,
    box_full,
    cube_variants,
    dump,
    facing_states,
    item,
    prop_model,
    save_tex64,
    self_drop,
    tex,
)

l7.TEX_BASE = l7.ASSETS / "textures/block/level9"
l7.TEX_REAL = l7.REAL / "textures/block/level9"
MODELS = l7.ASSETS / "models/block/level9"
STATES = l7.ASSETS / "blockstates"

S = l7.S
X, Y = l7.X, l7.Y


def make_moth_cocoon(seed):
    g = l7.photo("Concrete019", seed)
    strand = np.sin((X + Y * 0.6) * l7.TAU / S * 5 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    vein = pfbm(S, seed + 2, 4, grids=(8, 16, 32))
    rgb = l7.tint((178, 128, 52), (112, 74, 28), strand * 0.45 + vein * 0.4) * (1.0 + g[..., None] * 0.14)
    core = np.clip((1.0 - np.hypot(X - 64, Y - 64) / 48.0), 0, 1)
    rgb = rgb + np.array((46, 28, 6), np.float32) * core[..., None]
    hh = 0.48 + strand * 0.22 + vein * 0.14
    em = core * 0.35 + 0.1
    return rgb, hh, 0.38, 0.05, 0.2, em


def make_corroded_wood(seed):
    g = l7.photo("Wood049", seed)
    grain = np.sin(Y * l7.TAU / S * 4 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    acid = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.52) * 3.2, 0, 1)
    rgb = l7.tint((54, 46, 38), (28, 22, 18), grain * 0.6) * (1.0 + g[..., None] * 0.2)
    rgb = rgb + (np.array((22, 18, 12), np.float32) - rgb) * (acid[..., None] * 0.72)
    seam = Y % 16 < 2
    rgb = np.where(seam[..., None], rgb * 0.58, rgb)
    hh = np.where(seam, 0.2, 0.48 + grain * 0.16 - acid * 0.18)
    return rgb, hh, np.where(acid > 0.4, 0.48, 0.16), 0.04, 0.55


def make_clump_flesh(seed):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    vein = np.abs(np.sin((X * 0.5 + Y * 0.8) * l7.TAU / S * 3 + n * 7.0)) < 0.14
    rgb = l7.tint((108, 42, 40), (62, 20, 22), n) * (1.0 + g[..., None] * 0.18)
    rgb = np.where(vein[..., None], np.array((44, 14, 18), np.float32), rgb)
    hh = 0.5 + n * 0.28 + np.where(vein, 0.16, 0.0)
    return rgb, hh, 0.62, 0.05, 0.15


def make_clump_limb(seed):
    rgb, hh, sm, f0, por = make_clump_flesh(seed)
    for cx, cy, ang in ((42, 48, 0.4), (86, 78, -0.6)):
        dx = (X - cx) * np.cos(ang) + (Y - cy) * np.sin(ang)
        dy = -(X - cx) * np.sin(ang) + (Y - cy) * np.cos(ang)
        limb = (np.abs(dx) < 12) & (np.abs(dy) < 38)
        knuckle = np.hypot(X - cx, Y - cy) < 15
        bone = limb | knuckle
        rgb = np.where(bone[..., None], np.array((174, 152, 138), np.float32) * (0.9 + (X % 7) * 0.02)[..., None], rgb)
        hh = np.where(bone, 0.85, hh)
        sm = np.where(bone, 0.28, sm)
    return rgb, hh, sm, f0, por


def make_play_tube(seed):
    g = l7.photo("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((138, 156, 174), (108, 124, 142), n * 0.45) * (1.0 + g[..., None] * 0.12)
    rib = (X % 32) < 4
    rgb = np.where(rib[..., None], rgb * 0.84, rgb)
    hh = np.where(rib, 0.32, 0.56 + g * 0.08)
    return rgb, hh, 0.48, 0.05, 0.0


def make_play_tube_window(seed):
    g = l7.photo("Concrete019", seed)
    rgb = l7.tint((152, 168, 184), (124, 138, 154), pfbm(S, seed, 2)) * (1.0 + g[..., None] * 0.1)
    r = np.hypot(X - 64, Y - 64)
    ring = (r >= 42) & (r <= 50)
    glow = r < 42
    rgb = np.where(ring[..., None], np.array((198, 198, 188), np.float32), rgb)
    rgb = np.where(glow[..., None], np.array((246, 248, 250), np.float32), rgb)
    em = np.where(glow, 1.0, 0.0)
    hh = np.where(ring, 0.75, 0.5)
    return rgb, hh, np.where(glow, 0.85, 0.42), 0.05, 0.0, em


def make_play_metal(seed):
    g = l7.photo("PaintedMetal004", seed)
    rust = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.62) * 3.8, 0, 1)
    rgb = l7.tint((172, 144, 62), (142, 118, 48), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.15)
    rgb = rgb + (np.array((98, 52, 32), np.float32) - rgb) * (rust[..., None] * 0.72)
    hh = 0.54 + g * 0.12 - rust * 0.12
    return rgb, hh, 0.35 - rust * 0.2, np.where(rust > 0.3, 0.1, 0.55), 0.1


def make_timber_daub(seed):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    rgb = l7.tint((196, 192, 178), (156, 150, 136), n * 0.6) * (1.0 + g[..., None] * 0.15)
    frame = (X < 12) | (X >= S - 12) | (Y < 12) | (Y >= S - 12)
    brace = np.abs(X - Y) < 10
    beam = frame | brace
    wood = np.array((56, 42, 30), np.float32) * (1.0 + l7.photo("Wood049", seed + 3)[..., None] * 0.25)
    rgb = np.where(beam[..., None], wood, rgb)
    crack = (~beam) & (np.abs(n - 0.5) < 0.015)
    rgb = np.where(crack[..., None], rgb * 0.68, rgb)
    hh = np.where(beam, 0.68, 0.45 + g * 0.1)
    return rgb, hh, 0.14, 0.04, 0.45


def make_thatch_roof(seed):
    g = l7.photo("Concrete019", seed)
    straw = np.sin(X * l7.TAU / S * 24 + pfbm(S, seed + 1, 3) * 4.0) * 0.5 + 0.5
    tier = (Y % 32) < 3
    mold = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.6) * 3.5, 0, 1)
    rgb = l7.tint((104, 88, 56), (72, 58, 36), straw) * (1.0 + g[..., None] * 0.18)
    rgb = rgb + (np.array((46, 48, 34), np.float32) - rgb) * (mold[..., None] * 0.55)
    rgb = np.where(tier[..., None], rgb * 0.65, rgb)
    hh = 0.4 + straw * 0.35 - np.where(tier, 0.22, 0.0)
    return rgb, hh, 0.08, 0.04, 0.72


def make_terminal_panel(seed):
    g = l7.photo("Metal049A", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((128, 132, 136), (104, 108, 112), n * 0.5) * (1.0 + g[..., None] * 0.16)
    seam = (X % 64 < 2) | (Y % 64 < 2)
    rgb = np.where(seam[..., None], rgb * 0.68, rgb)
    hh = np.where(seam, 0.25, 0.55 + g * 0.12)
    return rgb, hh, 0.45, 190 / 255, 0.02


def cube_variants_auto(name, variants):
    base5 = l7.share([f[:5] for _, f in variants])
    names = []
    for (suffix, orig), f5 in zip(variants, base5):
        n = name + suffix
        em = orig[5] if len(orig) > 5 else 0.0
        l7.save_pbr(n, np.clip(f5[0], 0, 255), *f5[1:], em)
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}})
        names.append(n)
    dump(STATES / f"{name}.json", {"variants": {"": [
        {"model": tex(m), "weight": 6 if i == 0 else 2} for i, m in enumerate(names)
    ]}})
    item(name)
    self_drop(name)


def build_blocks():
    for name, fn, seed in (
        ("l9_moth_cocoon", make_moth_cocoon, 3101),
        ("l9_corroded_wood", make_corroded_wood, 3111),
        ("l9_clump_flesh", make_clump_flesh, 3121),
        ("l9_clump_limb", make_clump_limb, 3131),
        ("l9_play_tube", make_play_tube, 3141),
        ("l9_play_tube_window", make_play_tube_window, 3151),
        ("l9_play_metal", make_play_metal, 3161),
        ("l9_timber_daub", make_timber_daub, 3171),
        ("l9_thatch_roof", make_thatch_roof, 3181),
        ("l9_terminal_panel", make_terminal_panel, 3191),
    ):
        cube_variants_auto(name, [("", fn(seed)), ("_v1", fn(seed + 100))])

    # l9_terminal_glass (RGBA semi-transparent curtain wall glass + frame mullions)
    g = l7.photo("Concrete019", 3201)
    frame = (X < 8) | (X >= S - 8) | (Y < 8) | (Y >= S - 8) | (np.abs(Y - 64) < 3)
    glass = np.full((S, S, 4), (72, 82, 88, 132), np.float32)
    mullion = np.full((S, S, 4), (44, 48, 52, 255), np.float32) * (1.0 + g[..., None] * 0.1)
    rgba = np.where(frame[..., None], mullion, glass)
    rgba = np.clip(rgba, 0, 255)
    hh = np.where(frame, 0.65, 0.45)
    l7.save_pbr_rgba("l9_terminal_glass", rgba, hh, np.where(frame, 0.35, 0.92), np.where(frame, 0.5, 0.14), 0.0)
    dump(MODELS / "l9_terminal_glass.json", {
        "parent": "minecraft:block/cube_all",
        "render_type": "minecraft:translucent",
        "textures": {"all": tex("l9_terminal_glass")},
    })
    dump(STATES / "l9_terminal_glass.json", {"variants": {"": {"model": tex("l9_terminal_glass")}}})
    item("l9_terminal_glass")
    self_drop("l9_terminal_glass")


def build_props():
    # l9_departure_board texture
    g = l7.photo("PaintedMetal004", 3301)
    rgb = np.full((S, S, 3), (24, 26, 28), np.float32) * (1.0 + g[..., None] * 0.15)
    frame = (X < 8) | (X >= S - 8) | (Y < 8) | (Y >= S - 8)
    rgb = np.where(frame[..., None], np.array((76, 80, 84), np.float32), rgb)
    em = np.zeros((S, S), np.float32)
    for row_y in (22, 40, 58, 76, 94):
        glyphs = (Y >= row_y) & (Y <= row_y + 8) & (X >= 16) & (X < S - 18) & (((X * 5 + row_y) % 11) > 2)
        cancelled = (row_y in (40, 76)) & (X >= 84) & (X < S - 16) & (Y >= row_y) & (Y <= row_y + 8)
        rgb = np.where(glyphs[..., None], np.array((214, 154, 48), np.float32), rgb)
        rgb = np.where(cancelled[..., None], np.array((196, 56, 44), np.float32), rgb)
        em = np.where(glyphs | cancelled, 0.65, em)
    save_tex64("l9_departure_board_face", rgb, np.full((S, S), 0.5, np.float32), 0.45, 0.2, 0.0, em)

    prop_model("l9_departure_board", {"f": "l9_departure_board_face", "p": "l9_terminal_panel"}, [
        box([0, 1, 13], [16, 15, 16], "#p"),
        box_full([0.5, 1.5, 12.2], [15.5, 14.5, 13], "#f"),
    ], "l9_departure_board_face")
    facing_states("l9_departure_board")
    item("l9_departure_board")
    self_drop("l9_departure_board")

    # l9_runway_light texture
    sm_base = np.full((S, S), 0.55, np.float32)
    lens_col = l7.tint((74, 152, 224), (218, 162, 58), (Y > 64).astype(np.float32))
    save_tex64("l9_runway_lens", lens_col, np.full((S, S), 0.55, np.float32), 0.88, 0.12, 0.0, 0.85)
    save_tex64("l9_runway_housing", *(
        np.full((S, S, 3), (62, 66, 70), np.float32) * (1.0 + l7.photo("Metal049A", 3310)[..., None] * 0.2),
        np.full((S, S), 0.52, np.float32), sm_base, 180 / 255, 0.02))

    prop_model("l9_runway_light", {"h": "l9_runway_housing", "l": "l9_runway_lens"}, [
        box([5, 0, 5], [11, 2, 11], "#h"),
        box_full([6, 2, 6], [10, 4.5, 10], "#l"),
        box([5.8, 4.5, 5.8], [10.2, 5.2, 10.2], "#h"),
    ], "l9_runway_lens")
    facing_states("l9_runway_light")
    item("l9_runway_light")
    self_drop("l9_runway_light")


def main():
    build_blocks()
    build_props()
    print("generated Phase 3 back-band/airport blocks (11) and props (2)")


if __name__ == "__main__":
    main()
