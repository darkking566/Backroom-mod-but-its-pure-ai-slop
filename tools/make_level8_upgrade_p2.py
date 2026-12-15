"""Level 8 Phase 2 assets: geological, danger-zone, and iconic landmark 3D prop upgrades.

Standalone rerunnable generator (does NOT touch b07 / b09 / b12 / p1 scripts):
- 12 surface & cordon blocks (128px base + labPBR _n/_s for surfaces; 64px 3D models for egg film / razor wire / searchlight)
- 13 carved wonders & ruins 3D props (64px base + _n/_s + [0..16] block models)

Run from repo root:
  $env:USERPROFILE\\miniconda3\\python.exe tools/make_level8_upgrade_p2.py
  $env:USERPROFILE\\miniconda3\\python.exe tools/resize_realistic.py
  $env:USERPROFILE\\miniconda3\\python.exe tools/make_level_block_drops.py
"""
import sys
from pathlib import Path

import numpy as np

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
cube_variants = p1.cube_variants
block_item = p1.block_item
self_drop = p1.self_drop


def simple_prop(name, textures_map, elements, particle=None):
    prop_model(name, textures_map, elements, particle)
    dump(STATES / f"{name}.json", {"variants": {"": {"model": tex(name)}}})
    block_item(name)
    self_drop(name)


def build_tar_surface():
    def make_tar(seed):
        g = l7.photo("Concrete019", seed)
        ripple = np.sin(X * 0.14 + pfbm(S, seed + 1, 2) * 3.2) * 0.5 + 0.5
        n = pfbm(S, seed + 2, 3, grids=(8, 16, 32))
        rgb = l7.tint((22, 23, 27), (10, 11, 13), n * 0.65) * (1.0 + g[..., None] * 0.12)
        rgb = rgb + ripple[..., None] * 5.0
        hh = 0.45 + ripple * 0.14 + g * 0.04
        sm = np.clip(0.84 + ripple * 0.08 - n * 0.06, 0.72, 0.94)
        return rgb, hh, sm, 0.08, 0.02

    cube_variants("l8_tar_surface", [("", make_tar(8601)), ("_1", make_tar(8602))], weights=[7, 4])


def build_asphalt():
    g = l7.photo("Concrete034", 8611)
    gv = l7.photo("Gravel022", 8612)
    n = pfbm(S, 8613, 4, grids=(8, 16, 32, 64))
    crack = np.abs(pfbm(S, 8614, 3) - 0.5) < 0.028
    wet = pfbm(S, 8615, 2) > 0.62
    base = l7.tint((60, 62, 66), (38, 40, 44), n * 0.7) * (1.0 + (g * 0.15 + gv * 0.15)[..., None])
    base = np.where(crack[..., None], base * 0.52, base)
    base = np.where(wet[..., None], base * 0.80, base)
    hh = 0.50 + gv * 0.14 - np.where(crack, 0.25, 0.0)
    sm = np.clip(0.24 + np.where(wet, 0.42, 0.0), 0.18, 0.72)

    def make_plain():
        return base.copy(), hh.copy(), sm.copy(), 0.04, 0.35

    cube_variants("l8_asphalt", [("", make_plain())])

    # Yellow faded dashed center line running along Z axis on top/ends
    line_mask = (np.abs(X - 64) <= 7) & ((Y % 64) >= 8) & ((Y % 64) <= 52)
    wear = pfbm(S, 8616, 3) > 0.38
    paint = l7.tint((178, 142, 46), (138, 108, 34), n * 0.5) * (1.0 + g[..., None] * 0.14)
    line_rgb = np.where((line_mask & wear)[..., None], paint, base)
    line_sm = np.where(line_mask & wear, np.clip(sm + 0.08, 0.2, 0.75), sm)
    l7.save_pbr("l8_asphalt_line", np.clip(line_rgb, 0, 255), hh, line_sm, 0.04, 0.30)
    dump(MODELS / "l8_asphalt_line.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": tex("l8_asphalt_line"), "side": tex("l8_asphalt_line")}
    })
    dump(STATES / "l8_asphalt_line.json", {
        "variants": {
            "axis=y": {"model": tex("l8_asphalt_line")},
            "axis=z": {"model": tex("l8_asphalt_line"), "x": 90},
            "axis=x": {"model": tex("l8_asphalt_line"), "x": 90, "y": 90},
        }
    })
    block_item("l8_asphalt_line")
    self_drop("l8_asphalt_line")


def build_sulfur_mat():
    def make_mat(seed, pale):
        g = l7.photo("Ground054", seed)
        r = l7.photo("Rock030", seed + 1)
        n = pfbm(S, seed + 2, 3, grids=(8, 16, 32))
        pores = pfbm(S, seed + 3, 4) < 0.28
        c0 = (206, 200, 172) if pale else (190, 174, 68)
        c1 = (158, 152, 128) if pale else (136, 122, 42)
        rgb = l7.tint(c0, c1, n * 0.65) * (1.0 + (g * 0.18 + r * 0.12)[..., None])
        rgb = np.where(pores[..., None], rgb * 0.62, rgb)
        hh = 0.52 + g * 0.14 - np.where(pores, 0.22, 0.0)
        sm = np.clip(0.42 + np.where(pores, 0.24, 0.0), 0.25, 0.70)
        return rgb, hh, sm, 0.04, 0.45

    fields = l7.share([make_mat(8621, False), make_mat(8622, True)])
    for v, f in enumerate(fields):
        n = f"l8_sulfur_mat_{v}"
        l7.save_pbr(n, np.clip(f[0], 0, 255), *f[1:])
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}})
    dump(STATES / "l8_sulfur_mat.json", {
        "variants": {
            "variant=0": {"model": tex("l8_sulfur_mat_0")},
            "variant=1": {"model": tex("l8_sulfur_mat_1")},
        }
    })
    block_item("l8_sulfur_mat", tex("l8_sulfur_mat_0"))
    self_drop("l8_sulfur_mat")


def build_hive_blocks():
    def make_cocoon(seed, dark):
        g = l7.photo("Fabric030", seed)
        n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
        fibers = ((np.sin((X * 0.35 + Y * 0.55) + n * 4.0) > 0.72)
                  | (np.sin((X * 0.45 - Y * 0.40) + n * 3.5) > 0.78))
        c0 = (190, 184, 172) if dark else (218, 212, 198)
        c1 = (146, 140, 128) if dark else (178, 170, 156)
        rgb = l7.tint(c0, c1, n * 0.6) * (1.0 + g[..., None] * 0.20)
        rgb = np.where(fibers[..., None], rgb * 1.12 + 8, rgb)
        hh = 0.48 + g * 0.14 + np.where(fibers, 0.14, 0.0)
        return rgb, hh, np.full((S, S), 0.14, np.float32), 0.03, 0.65

    fields = l7.share([make_cocoon(8631, False), make_cocoon(8632, True)])
    for v, f in enumerate(fields):
        n = f"l8_moth_cocoon_{v}"
        l7.save_pbr(n, np.clip(f[0], 0, 255), *f[1:])
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}})
    dump(STATES / "l8_moth_cocoon.json", {
        "variants": {
            "variant=0": {"model": tex("l8_moth_cocoon_0")},
            "variant=1": {"model": tex("l8_moth_cocoon_1")},
        }
    })
    block_item("l8_moth_cocoon", tex("l8_moth_cocoon_0"))
    self_drop("l8_moth_cocoon")

    # Egg film carpet/layer (64px)
    g = l7.photo("Fabric028", 8635)
    n = pfbm(S, 8636, 3)
    film = l7.tint((214, 210, 196), (176, 170, 154), n * 0.6) * (1.0 + g[..., None] * 0.15)
    eggs = np.zeros((S, S), bool)
    for cx, cy, rad in ((34, 38, 11), (56, 30, 10), (46, 58, 12), (82, 74, 13), (96, 52, 9), (74, 96, 11)):
        eggs |= ((X - cx) ** 2 + (Y - cy) ** 2) <= rad ** 2
    film = np.where(eggs[..., None], l7.tint((236, 228, 198), (206, 196, 168), n * 0.5), film)
    hh = 0.45 + g * 0.10 + np.where(eggs, 0.25, 0.0)
    sm = np.where(eggs, 0.72, 0.34)
    save_tex64("l8_moth_egg_film", film, hh, sm, 0.05, 0.25)
    simple_prop("l8_moth_egg_film", {"all": "l8_moth_egg_film"}, [box([0.0, 0.0, 0.0], [16.0, 1.5, 16.0], "#all")])


def build_flesh_boundary():
    g = l7.photo("Leather026", 8641)

    def make_flesh(seed, tendon=False):
        n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
        stripe = np.sin(X * 0.18 + n * 5.0) * 0.5 + 0.5
        if tendon:
            c0, c1 = (176, 98, 92), (102, 28, 30)
            cord = stripe > 0.64
            rgb = l7.tint(c0, c1, stripe * 0.8) * (1.0 + g[..., None] * 0.20)
            rgb = np.where(cord[..., None], rgb * 1.15 + np.array((18, 12, 12), np.float32), rgb)
            hh = 0.50 + g * 0.12 + np.where(cord, 0.20, 0.0)
            sm = np.full((S, S), 0.68, np.float32)
        else:
            rgb = l7.tint((118, 30, 32), (62, 14, 16), n * 0.7) * (1.0 + g[..., None] * 0.22)
            rgb = np.where((stripe > 0.78)[..., None], rgb * 1.24 + np.array((16, 6, 6), np.float32), rgb)
            hh = 0.48 + g * 0.16 + stripe * 0.10
            sm = np.clip(0.58 + stripe * 0.14, 0.45, 0.76)
        return rgb, hh, sm, 0.06, 0.20

    cube_variants("l8_flesh_wall", [("", make_flesh(8642)), ("_1", make_flesh(8643)), ("_2", make_flesh(8644))], weights=[6, 4, 3])
    cube_variants("l8_flesh_tendon", [("", make_flesh(8645, tendon=True))])


def build_mud_and_basalt():
    def make_mud(seed):
        g = l7.photo("Ground054", seed)
        n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
        wet = pfbm(S, seed + 2, 2) > 0.58
        rgb = l7.tint((62, 50, 40), (38, 30, 24), n * 0.75) * (1.0 + g[..., None] * 0.20)
        rgb = np.where(wet[..., None], rgb * 0.80, rgb)
        return rgb, 0.48 + g * 0.16, np.where(wet, 0.68, 0.28), 0.04, 0.55

    cube_variants("l8_dark_mud", [("", make_mud(8651)), ("_1", make_mud(8652))], weights=[6, 4])

    def make_basalt(seed):
        g = l7.photo("Rock023", seed)
        n = pfbm(S, seed + 1, 4, grids=(8, 16, 32, 64))
        seam = np.abs(((X + n * 10.0) % 32) - 16) < 1.3
        rgb = l7.tint((54, 56, 62), (32, 34, 38), n * 0.75) * (1.0 + g[..., None] * 0.22)
        rgb = np.where(seam[..., None], rgb * 0.62, rgb)
        return rgb, 0.52 + g * 0.18 - np.where(seam, 0.20, 0.0), np.full((S, S), 0.24, np.float32), 0.05, 0.25

    cube_variants("l8_cave_basalt", [("", make_basalt(8655)), ("_1", make_basalt(8656))], weights=[7, 3])


def build_cordon_props():
    g = l7.photo("Metal049A", 8661)
    steel = l7.tint((118, 122, 126), (72, 76, 80), pfbm(S, 8662, 3) * 0.6) * (1.0 + g[..., None] * 0.22)
    # Razor wire texture with barbed cross marks
    barb = ((np.abs(X - Y) < 3) | (np.abs((127 - X) - Y) < 3)) & ((X % 32 < 12) | (Y % 32 < 12))
    wire_rgb = np.where(barb[..., None], steel * 1.25 + 16, steel * 0.88)
    save_tex64("l8_razor_wire", wire_rgb, 0.55 + np.where(barb, 0.2, 0.0), 0.62, 0.85, 0.05)
    wire_elems = [
        box([2.0, 0.0, 2.0], [3.2, 12.5, 3.2], "#wire"),
        box([12.8, 0.0, 12.8], [14.0, 12.5, 14.0], "#wire"),
        box([1.5, 2.0, 1.5], [14.5, 3.3, 2.8], "#wire"),
        box([1.5, 2.0, 13.2], [14.5, 3.3, 14.5], "#wire"),
        box([1.5, 2.0, 2.8], [2.8, 3.3, 13.2], "#wire"),
        box([13.2, 2.0, 2.8], [14.5, 3.3, 13.2], "#wire"),
        box([2.0, 6.2, 2.0], [14.0, 7.5, 3.3], "#wire"),
        box([2.0, 6.2, 12.7], [14.0, 7.5, 14.0], "#wire"),
        box([2.0, 6.2, 3.3], [3.3, 7.5, 12.7], "#wire"),
        box([12.7, 6.2, 3.3], [14.0, 7.5, 12.7], "#wire"),
        box([2.5, 10.5, 2.5], [13.5, 11.8, 3.8], "#wire"),
        box([2.5, 10.5, 12.2], [13.5, 11.8, 13.5], "#wire"),
        box([2.5, 10.5, 3.8], [3.8, 11.8, 12.2], "#wire"),
        box([12.2, 10.5, 3.8], [13.5, 11.8, 12.2], "#wire"),
    ]
    simple_prop("l8_razor_wire", {"wire": "l8_razor_wire"}, wire_elems)

    # U.E.C. high-intensity searchlight turret
    dark_steel = l7.tint((62, 66, 70), (38, 42, 46), pfbm(S, 8665, 3) * 0.5) * (1.0 + g[..., None] * 0.2)
    save_tex64("l8_searchlight_body", dark_steel, 0.5 + g * 0.1, 0.52, 0.80, 0.05)
    lens = np.broadcast_to(np.array((244, 238, 198), np.float32), (S, S, 3)).copy()
    lens = np.where((np.hypot(X - 64, Y - 64) > 52)[..., None], dark_steel, lens)
    lens_em = np.where(np.hypot(X - 64, Y - 64) <= 50, 0.88, 0.0)
    save_tex64("l8_searchlight_lens", lens, 0.6, 0.82, 0.15, 0.0, em=lens_em)
    sl_elems = [
        box([3.0, 0.0, 3.0], [13.0, 2.0, 13.0], "#body"),
        box([6.5, 2.0, 6.5], [9.5, 7.0, 9.5], "#body"),
        box([3.5, 7.0, 4.0], [12.5, 14.5, 13.0], "#body"),
        box([4.2, 7.8, 3.0], [11.8, 13.8, 4.0], "#lens"),
    ]
    prop_model("l8_searchlight", {"body": "l8_searchlight_body", "lens": "l8_searchlight_lens"}, sl_elems, "l8_searchlight_body")
    facing_states("l8_searchlight")
    block_item("l8_searchlight")
    self_drop("l8_searchlight")


def build_instruments():
    g = l7.photo("Rock035", 8671)
    n = pfbm(S, 8672, 3, grids=(8, 16, 32))
    stone = l7.tint((118, 114, 108), (84, 80, 76), n * 0.65) * (1.0 + g[..., None] * 0.22)
    carved = stone * 0.78
    save_tex64("l8_stone_carved", stone, 0.52 + g * 0.15, 0.22, 0.04, 0.35)
    save_tex64("l8_stone_hollow", carved, 0.38 + g * 0.10, 0.18, 0.04, 0.45)

    # Violin mounted on south face (+Z=10..16), facing north
    violin_elems = [
        box([4.0, 1.5, 12.0], [12.0, 7.0, 16.0], "#stone"),
        box([5.5, 7.0, 12.5], [10.5, 9.5, 16.0], "#stone"),
        box([6.8, 9.5, 13.0], [9.2, 15.5, 16.0], "#stone"),
        box([5.5, 2.5, 11.4], [6.5, 6.0, 12.0], "#hollow"),
        box([9.5, 2.5, 11.4], [10.5, 6.0, 12.0], "#hollow"),
        box([7.3, 1.0, 11.0], [8.7, 15.0, 12.2], "#hollow"),
    ]
    prop_model("l8_stone_violin", {"stone": "l8_stone_carved", "hollow": "l8_stone_hollow"}, violin_elems, "l8_stone_carved")
    facing_states("l8_stone_violin")
    block_item("l8_stone_violin")
    self_drop("l8_stone_violin")

    # Guitar mounted on south face (+Z=10..16)
    guitar_elems = [
        box([3.0, 0.5, 11.5], [13.0, 8.5, 16.0], "#stone"),
        box([5.0, 5.5, 11.0], [11.0, 10.5, 16.0], "#stone"),
        box([6.2, 3.0, 10.6], [9.8, 6.4, 11.5], "#hollow"),
        box([6.8, 10.5, 12.5], [9.2, 16.0, 16.0], "#stone"),
        box([7.5, 11.0, 11.8], [8.5, 15.8, 12.5], "#hollow"),
    ]
    prop_model("l8_stone_guitar", {"stone": "l8_stone_carved", "hollow": "l8_stone_hollow"}, guitar_elems, "l8_stone_carved")
    facing_states("l8_stone_guitar")
    block_item("l8_stone_guitar")
    self_drop("l8_stone_guitar")

    # Trombone horizontal wide wall sculpture
    trombone_elems = [
        box([1.0, 4.0, 12.5], [12.0, 6.5, 16.0], "#stone"),
        box([1.0, 9.5, 12.5], [10.5, 12.0, 16.0], "#stone"),
        box([1.0, 4.0, 12.0], [3.0, 12.0, 16.0], "#stone"),
        box([10.5, 7.5, 11.0], [15.5, 13.5, 16.0], "#stone"),
        box([12.0, 9.0, 10.2], [14.5, 12.0, 11.0], "#hollow"),
    ]
    prop_model("l8_stone_trombone", {"stone": "l8_stone_carved", "hollow": "l8_stone_hollow"}, trombone_elems, "l8_stone_carved")
    facing_states("l8_stone_trombone")
    block_item("l8_stone_trombone")
    self_drop("l8_stone_trombone")

    # Wind chime (connects to ceiling iron chain at y=16)
    chime_elems = [
        box([5.0, 14.0, 5.0], [11.0, 16.0, 11.0], "#stone"),
        box([4.2, 4.0, 7.0], [5.8, 14.0, 8.6], "#stone"),
        box([6.8, 2.0, 5.2], [8.4, 14.0, 6.8], "#stone"),
        box([8.8, 5.0, 8.6], [10.4, 14.0, 10.2], "#stone"),
        box([10.5, 3.0, 5.8], [11.8, 14.0, 7.2], "#hollow"),
    ]
    prop_model("l8_stone_windchime", {"stone": "l8_stone_carved", "hollow": "l8_stone_hollow"}, chime_elems, "l8_stone_carved")
    facing_states("l8_stone_windchime")
    block_item("l8_stone_windchime")
    self_drop("l8_stone_windchime")

    # Natural stone toilet
    toilet_elems = [
        box([4.0, 0.0, 4.0], [12.0, 5.0, 12.0], "#stone"),
        box([3.0, 5.0, 2.0], [13.0, 9.5, 11.5], "#stone"),
        box([4.5, 8.0, 3.5], [11.5, 9.6, 10.0], "#hollow"),
        box([3.5, 5.0, 11.5], [12.5, 14.5, 15.0], "#stone"),
    ]
    prop_model("l8_stone_toilet", {"stone": "l8_stone_carved", "hollow": "l8_stone_hollow"}, toilet_elems, "l8_stone_carved")
    facing_states("l8_stone_toilet")
    block_item("l8_stone_toilet")
    self_drop("l8_stone_toilet")

    # Natural stone bongo drum
    lg = l7.photo("Leather026", 8678)
    head = l7.tint((152, 134, 104), (118, 102, 78), n * 0.45) * (1.0 + lg[..., None] * 0.16)
    save_tex64("l8_stone_bongo_head", head, 0.45 + lg * 0.08, 0.25, 0.04, 0.4)
    bongo_elems = [
        box([3.5, 0.0, 3.5], [9.5, 10.5, 9.5], "#stone"),
        box([4.0, 10.5, 4.0], [9.0, 11.2, 9.0], "#head"),
        box([8.5, 0.0, 7.0], [13.5, 8.5, 12.5], "#stone"),
        box([9.0, 8.5, 7.5], [13.0, 9.2, 12.0], "#head"),
    ]
    prop_model("l8_stone_bongo", {"stone": "l8_stone_carved", "head": "l8_stone_bongo_head"}, bongo_elems, "l8_stone_carved")
    facing_states("l8_stone_bongo")
    block_item("l8_stone_bongo")
    self_drop("l8_stone_bongo")


def build_woodland_props():
    g = l7.photo("Rock023", 8681)
    n = pfbm(S, 8682, 3, grids=(8, 16, 32))
    tendon = np.sin(X * 0.26 + n * 4.5) > 0.45
    bone = l7.tint((196, 186, 170), (146, 136, 122), n * 0.6) * (1.0 + g[..., None] * 0.18)
    bone = np.where(tendon[..., None], bone * 0.88, bone)
    save_tex64("l8_arm_bone", bone, 0.50 + g * 0.14 + np.where(tendon, 0.10, 0.0), 0.28, 0.04, 0.35)

    arm_elems = [
        box([2.5, 0.0, 2.5], [13.5, 16.0, 13.5], "#bone"),
        box([2.0, 0.0, 5.0], [14.0, 16.0, 11.0], "#bone"),
    ]
    simple_prop("l8_arm_pillar", {"bone": "l8_arm_bone"}, arm_elems)

    hand_elems = [
        box([2.5, 0.0, 3.0], [13.5, 8.0, 13.0], "#bone"),   # palm
        box([0.8, 3.0, 6.0], [3.5, 11.5, 9.0], "#bone"),    # thumb
        box([3.2, 8.0, 5.0], [5.4, 15.2, 7.6], "#bone"),    # index
        box([6.2, 8.0, 4.6], [8.6, 16.0, 7.4], "#bone"),    # middle
        box([9.2, 8.0, 5.2], [11.4, 15.0, 7.8], "#bone"),   # ring
        box([12.0, 8.0, 6.5], [14.0, 13.2, 9.0], "#bone"),  # pinky
    ]
    simple_prop("l8_arm_hand", {"bone": "l8_arm_bone"}, hand_elems)

    # Blood moss (flat=false cube + flat=true ground tendril layer, dimly glowing crimson veins)
    mg = l7.photo("Ground054", 8686)
    mn = pfbm(S, 8687, 3, grids=(8, 16, 32))
    vein = (np.abs(np.sin(X * 0.22 + mn * 5.0)) > 0.84) | (np.abs(np.cos(Y * 0.24 - mn * 4.5)) > 0.85)
    moss = l7.tint((86, 18, 22), (42, 10, 12), mn * 0.7) * (1.0 + mg[..., None] * 0.22)
    moss = np.where(vein[..., None], np.array((136, 26, 30), np.float32), moss)
    em = np.where(vein, 0.22, 0.0)
    l7.save_pbr("l8_blood_moss", np.clip(moss, 0, 255), 0.56 + mg * 0.14, np.where(vein, 0.35, 0.18), 0.04, 0.48, em)
    dump(MODELS / "l8_blood_moss.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex("l8_blood_moss")}})

    save_tex64("l8_blood_moss_flat", moss, 0.48 + mg * 0.14, np.where(vein, 0.55, 0.22), 0.04, 0.45, em=em)
    prop_model("l8_blood_moss_flat", {"all": "l8_blood_moss_flat"}, [box([0.0, 0.0, 0.0], [16.0, 2.0, 16.0], "#all")])
    dump(STATES / "l8_blood_moss.json", {
        "variants": {
            "flat=false": {"model": tex("l8_blood_moss")},
            "flat=true": {"model": tex("l8_blood_moss_flat")},
        }
    })
    block_item("l8_blood_moss")
    self_drop("l8_blood_moss")


def build_face_relief():
    g = l7.photo("Rock035", 8691)
    n = pfbm(S, 8692, 4, grids=(8, 16, 32, 64))
    stone = l7.tint((98, 95, 92), (62, 60, 58), n * 0.7) * (1.0 + g[..., None] * 0.22)
    variants = {}
    for part in range(9):
        rgb = stone.copy()
        hh = 0.50 + g * 0.16
        # Carve distinct facial furrows per part (0..2 brow, 3..5 cheeks/nose ridge, 6..8 jaw/chin)
        if part in (0, 2):
            furrow = (Y > 46) & (Y < 76)
            rgb = np.where(furrow[..., None], rgb * 0.76, rgb)
            hh = np.where(furrow, hh - 0.16, hh)
        elif part == 1:
            ridge = np.abs(X - 64) <= 18
            rgb = np.where(ridge[..., None], rgb * 1.12, rgb * 0.85)
            hh = np.where(ridge, hh + 0.18, hh - 0.08)
        elif part == 4:
            ridge = np.abs(X - 64) <= 22
            nostril = (Y > 88) & (Y < 108) & ((np.abs(X - 44) < 8) | (np.abs(X - 84) < 8))
            rgb = np.where(ridge[..., None], rgb * 1.14, rgb)
            rgb = np.where(nostril[..., None], rgb * 0.42, rgb)
            hh = np.where(ridge, hh + 0.22, hh)
            hh = np.where(nostril, 0.15, hh)
        elif part in (3, 5):
            fold = ((X + Y) if part == 3 else ((S - X) + Y)) > 130
            rgb = np.where(fold[..., None], rgb * 0.80, rgb)
            hh = np.where(fold, hh - 0.12, hh)
        elif part == 7:
            chin = (Y > 40) & (Y < 66) & (np.abs(X - 64) < 36)
            rgb = np.where(chin[..., None], rgb * 0.72, rgb)
            hh = np.where(chin, hh - 0.18, hh)
        name = f"l8_face_relief_p{part}"
        save_tex64(name, rgb, hh, 0.20, 0.04, 0.35)
        dump(MODELS / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(name)}})
        variants[f"part={part}"] = {"model": tex(name)}
    dump(STATES / "l8_face_relief.json", {"variants": variants})
    block_item("l8_face_relief", tex("l8_face_relief_p4"))
    self_drop("l8_face_relief")


def build_town_and_church():
    # Dead miner lamp post (unlit cage lantern)
    mg = l7.photo("Metal049A", 8701)
    iron = l7.tint((58, 60, 64), (36, 38, 42), pfbm(S, 8702, 3) * 0.5) * (1.0 + mg[..., None] * 0.22)
    glass = l7.tint((74, 80, 78), (52, 56, 54), pfbm(S, 8703, 2) * 0.5)
    save_tex64("l8_miner_lamp_iron", iron, 0.5 + mg * 0.12, 0.55, 0.80, 0.05)
    save_tex64("l8_miner_lamp_glass", glass, 0.5, 0.72, 0.08, 0.05)
    lamp_elems = [
        box([7.2, 11.0, 7.2], [8.8, 16.0, 8.8], "#iron"),
        box([4.5, 9.5, 4.5], [11.5, 11.0, 11.5], "#iron"),
        box([5.2, 3.5, 5.2], [10.8, 9.5, 10.8], "#glass"),
        box([4.5, 2.0, 4.5], [11.5, 3.5, 11.5], "#iron"),
    ]
    simple_prop("l8_miner_lamp_post", {"iron": "l8_miner_lamp_iron", "glass": "l8_miner_lamp_glass"}, lamp_elems, "l8_miner_lamp_iron")

    # Masked church stele (broken etched stele with mask emblem)
    sg = l7.photo("Rock035", 8711)
    sn = pfbm(S, 8712, 3)
    stele_stone = l7.tint((104, 102, 98), (68, 66, 64), sn * 0.65) * (1.0 + sg[..., None] * 0.22)
    mask_ring = (np.abs(np.hypot(X - 64, Y - 46) - 24) < 4.5)
    eyes = (Y >= 38) & (Y <= 50) & ((np.abs(X - 52) <= 5) | (np.abs(X - 76) <= 5))
    glyph = (np.abs(X - 64) <= 3) & (Y >= 74) & (Y <= 112)
    face = np.where((mask_ring | glyph)[..., None], stele_stone * 1.25 + 14, stele_stone)
    face = np.where(eyes[..., None], stele_stone * 0.45, face)
    save_tex64("l8_masked_stele_stone", stele_stone, 0.50 + sg * 0.15, 0.22, 0.04, 0.35)
    save_tex64("l8_masked_stele_face", face, 0.52 + sg * 0.15 + np.where(mask_ring | glyph, 0.16, 0.0), 0.24, 0.04, 0.35)
    stele_elems = [
        box([2.0, 0.0, 4.0], [14.0, 2.0, 12.0], "#stone"),
        box([3.0, 2.0, 5.5], [13.0, 15.0, 10.5], "#face"),
        box([4.5, 15.0, 6.0], [9.5, 16.0, 10.0], "#stone"),
    ]
    prop_model("l8_masked_stele", {"stone": "l8_masked_stele_stone", "face": "l8_masked_stele_face"}, stele_elems, "l8_masked_stele_stone")
    facing_states("l8_masked_stele")
    block_item("l8_masked_stele")
    self_drop("l8_masked_stele")

    # Cursed pedestal (corroded dark slate altar with faint crimson glyph trace)
    altar_base = l7.tint((54, 52, 58), (32, 30, 36), sn * 0.6) * (1.0 + sg[..., None] * 0.20)
    rune = ((np.abs(X - 64) <= 3) & (Y >= 32) & (Y <= 96)) | ((np.abs(Y - 64) <= 3) & (X >= 36) & (X <= 92))
    rune_rgb = np.where(rune[..., None], np.array((168, 44, 62), np.float32), altar_base)
    save_tex64("l8_cursed_pedestal_base", altar_base, 0.50 + sg * 0.14, 0.26, 0.05, 0.30)
    save_tex64("l8_cursed_pedestal_rune", rune_rgb, 0.50 + np.where(rune, -0.15, 0.0), 0.32, 0.05, 0.25, em=np.where(rune, 0.45, 0.0))
    ped_elems = [
        box([1.0, 0.0, 1.0], [15.0, 3.0, 15.0], "#base"),
        box([3.0, 3.0, 3.0], [13.0, 12.0, 13.0], "#rune"),
        box([1.5, 12.0, 1.5], [14.5, 15.0, 14.5], "#base"),
    ]
    prop_model("l8_cursed_pedestal", {"base": "l8_cursed_pedestal_base", "rune": "l8_cursed_pedestal_rune"}, ped_elems, "l8_cursed_pedestal_base")
    facing_states("l8_cursed_pedestal")
    block_item("l8_cursed_pedestal")
    self_drop("l8_cursed_pedestal")


def main():
    build_tar_surface()
    build_asphalt()
    build_sulfur_mat()
    build_hive_blocks()
    build_flesh_boundary()
    build_mud_and_basalt()
    build_cordon_props()
    build_instruments()
    build_woodland_props()
    build_face_relief()
    build_town_and_church()
    print("Level 8 Phase 2 assets written successfully.")


if __name__ == "__main__":
    main()
