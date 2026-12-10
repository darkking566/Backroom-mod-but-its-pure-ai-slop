"""Level 9 ("Darkened Suburbs", docs/5-樓層/016-Level9-黑暗郊區.md) textures, models and blockstates.

Grows batch by batch; every part is rerunnable and deterministic and touches only l9_ files. Photo grain comes from
the cached ambientCG CC0 sets in tools/.cache/ambientcg (tools/make_level2_realistic.py source() downloads them).
Reuses the Level 7 B04 texture helpers with Level 9's folders.

Run from repo root:  py -I tools/make_level9_assets.py [part ...]   (no part = all)
then  py -I tools/resize_realistic.py  and  py -I tools/make_level_block_drops.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402
import make_level7_house_assets as h  # noqa: E402

ROOT = l7.ROOT
ASSETS = l7.ASSETS
MODELS = ASSETS / "models/block/level9"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
l7.TEX_BASE = ASSETS / "textures/block/level9"
l7.TEX_REAL = l7.REAL / "textures/block/level9"
S = l7.S
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def tex(name):
    return f"noclip_backrooms:block/level9/{name}"


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def small(name):
    """Props are 64px (風格規範), their _n/_s too (done here so resize_realistic.py need not run over other levels)."""
    for p in (l7.TEX_BASE / f"{name}.png", l7.TEX_REAL / f"{name}.png", l7.TEX_REAL / f"{name}_n.png", l7.TEX_REAL / f"{name}_s.png"):
        im = Image.open(p)
        if im.size != (64, 64):
            # labPBR maps are data, not pictures: nearest keeps the channels' meanings intact
            im.resize((64, 64), Image.Resampling.NEAREST if p.stem.endswith(("_n", "_s")) else Image.Resampling.LANCZOS).save(p)


def item(name, model=None):
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": model or tex(name)}})


def box(lo, hi, texture="#all", emission=0, faces=("north", "south", "east", "west", "up", "down")):
    f = {}
    for side in faces:
        if side in ("up", "down"):
            uv = [lo[0], lo[2], hi[0], hi[2]]
        elif side in ("north", "south"):
            uv = [lo[0], 16 - hi[1], hi[0], 16 - lo[1]]
        else:
            uv = [lo[2], 16 - hi[1], hi[2], 16 - lo[1]]
        uv = [min(16, max(0, u % 16 if u > 16 or u < 0 else u)) for u in uv]
        if uv[0] == uv[2]:
            uv[2] = min(16, uv[0] + 1)
        if uv[1] == uv[3]:
            uv[3] = min(16, uv[1] + 1)
        f[side] = {"uv": uv, "texture": texture}
    e = {"from": lo, "to": hi, "faces": f}
    if emission:
        e["light_emission"] = emission
    return e


# ------------------------------------------------------------------ B03: the sodium street lamp

def painted_metal(seed, base, low):
    g = l7.photo("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rust = np.clip((pfbm(S, seed + 2, 4, grids=(16, 32, 64)) - 0.62) * 4.0, 0, 1)
    rgb = l7.tint(base, low, n * 0.6 + 0.2) * (1.0 + g[..., None] * 0.5)
    rgb = rgb + (np.array([92.0, 58.0, 36.0]) - rgb) * (rust[..., None] * 0.7)
    return rgb, 0.5 + g * 0.6, 0.35 - rust * 0.25, 0.9, 0.05


def lamp_glass(seed, lit):
    n = pfbm(S, seed, 3, grids=(4, 8, 16))
    y = np.linspace(0, 1, S, dtype=np.float32)[:, None] * np.ones((1, S), np.float32)
    if lit:  # sodium orange, hotter in the middle
        mid = 1.0 - np.clip(np.hypot(y - 0.5, np.linspace(0, 1, S)[None, :] - 0.5) * 1.8, 0, 1)
        rgb = l7.tint((232, 160, 74), (255, 214, 140), mid + n * 0.15)
        return rgb, 0.5 + n * 0.1, 0.9, 0.04, 0.0, 1.0
    rgb = l7.tint((58, 56, 50), (30, 30, 28), n)
    return rgb, 0.5 + n * 0.1, 0.85, 0.04, 0.0, 0.0


def lamp():
    rgb, h, sm, f0, por = painted_metal(901, (70, 84, 74), (40, 48, 42))
    l7.save_pbr("l9_lamp_metal", rgb, h, sm, f0, por)
    for name, lit in (("l9_lamp_glass", True), ("l9_lamp_glass_off", False)):
        rgb, h, sm, f0, por, em = lamp_glass(911, lit)
        l7.save_pbr(name, rgb, h, sm, f0, por, em)
    for name in ("l9_lamp_metal", "l9_lamp_glass", "l9_lamp_glass_off"):
        small(name)

    m = "#metal"
    post = [box([6.5, 0, 6.5], [9.5, 16, 9.5], m)]
    dump(MODELS / "l9_lamp_post.json", {"parent": "minecraft:block/block", "textures": {
        "metal": tex("l9_lamp_metal"), "particle": tex("l9_lamp_metal")}, "elements": post})
    dump(MODELS / "l9_lamp_post_base.json", {"parent": "minecraft:block/block", "textures": {
        "metal": tex("l9_lamp_metal"), "particle": tex("l9_lamp_metal")},
        "elements": post + [box([5, 0, 5], [11, 3, 11], m)]})
    dump(STATES / "l9_lamp_post.json", {"variants": {
        "base=false": {"model": tex("l9_lamp_post")}, "base=true": {"model": tex("l9_lamp_post_base")}}})

    for suffix, glass, emission in (("", "l9_lamp_glass", 15), ("_off", "l9_lamp_glass_off", 0)):
        # Facing north: the arm reaches out over the road toward -z, the housing hangs at its end.
        elements = [
            box([6, 0, 6], [10, 3, 10], m),                       # collar on the post's top
            box([7, 2, -10], [9, 4, 8], m),                       # arm
            box([4, 1, -16], [12, 4, -8], m),                     # housing
            box([5, 0, -15], [11, 1, -9], "#glass", emission, faces=("down", "north", "south", "east", "west")),
        ]
        dump(MODELS / f"l9_sodium_lamp{suffix}.json", {"parent": "minecraft:block/block", "textures": {
            "metal": tex("l9_lamp_metal"), "glass": tex(glass), "particle": tex("l9_lamp_metal")}, "elements": elements})
    variants = {}
    for facing, y in FACING_Y.items():
        for lit in ("true", "false"):
            v = {"model": tex("l9_sodium_lamp" + ("" if lit == "true" else "_off"))}
            if y:
                v["y"] = y
            variants[f"facing={facing},lit={lit}"] = v
    dump(STATES / "l9_sodium_lamp.json", {"variants": variants})


# ------------------------------------------------------------------ B06: the base materials (128 px)

X, Y = l7.X, l7.Y
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"


def self_drop(name):
    """A self-drop table only when there is none yet: make_level_block_drops.py turns it into material drops."""
    table = LOOT / f"{name}.json"
    if not table.exists():
        dump(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{name}"})


def textures(name, variants):
    """variants: [(suffix, fields)], edges shared so they tile together; returns the texture names."""
    fields = l7.share([f for _, f in variants]) if len(variants) > 1 else [list(variants[0][1])]
    names = []
    for (suffix, _), f in zip(variants, fields):
        l7.save_pbr(name + suffix, np.clip(f[0], 0, 255), *f[1:])
        names.append(name + suffix)
    return names


def weighted(models):
    if len(models) == 1:
        return {"model": tex(models[0])}
    return [{"model": tex(m), "weight": 6 if i == 0 else 2} for i, m in enumerate(models)]


def cube(name, variants, top=None, bottom=None):
    """A full block from its texture variants (sides and top); top/bottom: other texture names for those faces."""
    names = textures(name, variants)
    for n in names:
        if top or bottom:
            model = {"parent": "minecraft:block/cube_bottom_top", "textures": {
                "side": tex(n), "top": tex(top or n), "bottom": tex(bottom or n)}}
        else:
            model = {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}}
        dump(MODELS / f"{n}.json", model)
    dump(STATES / f"{name}.json", {"variants": {"": weighted(names)}})
    item(name)
    self_drop(name)
    return names


def slab(name, texture):
    t = {"bottom": tex(texture), "top": tex(texture), "side": tex(texture)}
    dump(MODELS / f"{name}.json", {"parent": "minecraft:block/slab", "textures": t})
    dump(MODELS / f"{name}_top.json", {"parent": "minecraft:block/slab_top", "textures": t})
    dump(STATES / f"{name}.json", {"variants": {
        "type=bottom": {"model": tex(name)}, "type=top": {"model": tex(name + "_top")},
        "type=double": {"model": tex(texture)}}})
    item(name)
    self_drop(name)


def stairs(name, texture):
    """Vanilla's stair blockstate, 40 variants, with this texture."""
    t = {"bottom": tex(texture), "top": tex(texture), "side": tex(texture)}
    for kind in ("", "_inner", "_outer"):
        dump(MODELS / f"{name}{kind}.json", {"parent": f"minecraft:block/{kind[1:] + '_' if kind else ''}stairs", "textures": t})
    rot = {"east": 0, "south": 90, "west": 180, "north": 270}
    variants = {}
    for facing, y in rot.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                model = name + ("_inner" if shape.startswith("inner") else "_outer" if shape.startswith("outer") else "")
                yy = y
                if half == "bottom" and shape.endswith("left"):
                    yy -= 90
                if half == "top" and shape.endswith("right"):
                    yy += 90
                v = {"model": tex(model)}
                if half == "top":
                    v["x"] = 180
                if yy % 360:
                    v["y"] = yy % 360
                if half == "top" or yy % 360:
                    v["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})
    item(name)
    self_drop(name)


def pillar(name, side, end):
    dump(MODELS / f"{name}.json", {"parent": "minecraft:block/cube_column", "textures": {"side": tex(side), "end": tex(end)}})
    dump(MODELS / f"{name}_horizontal.json", {"parent": "minecraft:block/cube_column_horizontal",
                                              "textures": {"side": tex(side), "end": tex(end)}})
    dump(STATES / f"{name}.json", {"variants": {
        "axis=y": {"model": tex(name)}, "axis=z": {"model": tex(name + "_horizontal"), "x": 90},
        "axis=x": {"model": tex(name + "_horizontal"), "x": 90, "y": 90}}})
    item(name)
    self_drop(name)


def asphalt(seed, wet=None):
    """Wet asphalt (濕柏油灰黑 #2B2D2F): coarse aggregate, fine cracks, a sheen where it holds water."""
    g = l7.photo("Gravel022", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    crack = np.clip(1.0 - np.abs(pfbm(S, seed + 2, 4, grids=(4, 8, 16, 32)) - 0.5) * 60.0, 0, 1) * (n > 0.55)
    rgb = l7.tint((50, 52, 54), (30, 31, 33), n) * (1.0 + g[..., None] * 0.55)
    rgb = rgb * (1.0 - crack[..., None] * 0.6)
    smooth = 0.55 + np.clip(g, -0.5, 0) * 0.4
    if wet is not None:
        rgb = rgb * (1.0 - wet[..., None] * 0.3)
        smooth = smooth + wet * 0.35
    return rgb, 0.5 + g * 0.5 - crack * 0.3, np.clip(smooth, 0, 0.95), 0.04, 0.15


def road_paint(seed):
    """Worn white road paint over the asphalt: chipped where tyres ran, the grain showing through."""
    rgb, h, sm, f0, por = asphalt(seed)
    wear = np.clip((pfbm(S, seed + 5, 4, grids=(8, 16, 32, 64)) - 0.62) * 5.0, 0, 1)
    paint = np.array((196, 196, 186), np.float32) * (0.9 + l7.photo("Concrete019", seed + 6)[..., None] * 0.2)
    rgb = paint + (rgb - paint) * wear[..., None]
    return rgb, h * 0.6 + 0.3 - wear * 0.1, sm * 0.8, f0, por


def sidewalk(seed, dirt=None):
    """Concrete sidewalk: one slab a block, its expansion joint round the edge, damp and gritty."""
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4)
    joint = ((X + 32) % 64 < 2) | ((Y + 32) % 64 < 2)  # two by two slabs a block, joints kept off the shared edges
    rgb = l7.tint((128, 129, 124), (98, 100, 96), n) * (1.0 + g[..., None] * 0.35)
    rgb = np.where(joint[..., None], rgb * 0.45, rgb)
    if dirt is not None:
        rgb = rgb + (np.array((70, 72, 64), np.float32) - rgb) * (dirt[..., None] * 0.6)
    return rgb, np.where(joint, 0.15, 0.55 + g * 0.3), 0.35 + n * 0.15, 0.04, 0.3


def storm_drain(seed):
    """A cast-iron storm drain grate in its concrete frame: slots to the black below."""
    g = l7.photo("Rust004", seed)
    frame = (X < 12) | (X >= S - 12) | (Y < 12) | (Y >= S - 12)
    slot = ~frame & (((X - 12) % 16) >= 9)
    rgb = l7.tint((58, 56, 52), (44, 36, 30), np.clip(g + 0.5, 0, 1)) * (1.0 + g[..., None] * 0.3)
    concrete = sidewalk(seed + 3)[0] * 0.85
    rgb = np.where(frame[..., None], concrete, np.where(slot[..., None], 6.0, rgb))
    return rgb, np.where(slot, 0.0, np.where(frame, 0.6, 0.8)), np.where(slot, 0.0, 0.4), 0.9, 0.1


def blades(seed):
    """Wet suburban lawn from above: dark short grass, flattened and soaked."""
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    fine = pfbm(S, seed + 1, 2, grids=(64, 128))
    rgb = l7.tint((58, 74, 50), (30, 40, 28), n) * (0.8 + fine[..., None] * 0.45)
    return rgb, 0.4 + fine * 0.4, 0.45 + n * 0.2, 0.04, 0.4


def soil(seed):
    g = l7.photo("Ground054", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((72, 58, 44), (44, 36, 28), n) * (1.0 + g[..., None] * 0.45)
    return rgb, 0.5 + g * 0.5, 0.25 + n * 0.1, 0.04, 0.6


def lawn_side(seed):
    rgb, h, sm, f0, por = soil(seed)
    grass = blades(seed + 7)[0]
    fringe = (Y < 18 + (pfbm(S, seed + 8, 2, grids=(16, 32)) * 14)).astype(np.float32)
    return rgb + (grass - rgb) * fringe[..., None], h, sm, f0, por


def forest_floor(seed):
    """The nightwood floor: black-brown leaf mould, needles and twigs."""
    g = l7.photo("Ground054", seed)
    n = pfbm(S, seed + 1, 4, grids=(8, 16, 32, 64))
    twigs = np.clip(1.0 - np.abs(pfbm(S, seed + 2, 3, grids=(16, 32, 64)) - 0.5) * 40.0, 0, 1)
    rgb = l7.tint((44, 38, 30), (20, 20, 16), n) * (1.0 + g[..., None] * 0.5)
    rgb = rgb + (np.array((70, 56, 40), np.float32) - rgb) * (twigs[..., None] * 0.5)
    return rgb, 0.5 + g * 0.4 + twigs * 0.2, 0.3 + n * 0.2, 0.04, 0.6


def silt(seed):
    """Lake bottom: grey-brown silt, slick."""
    n = pfbm(S, seed, 4)
    g = l7.photo("Ground054", seed + 1)
    rgb = l7.tint((70, 66, 56), (46, 44, 38), n) * (1.0 + g[..., None] * 0.25)
    return rgb, 0.45 + g * 0.2, 0.7, 0.04, 0.2


def bark(seed, base, low):
    """Bark in deep vertical furrows (wraps: the furrows run straight down)."""
    g = l7.photo("Wood066", seed)
    furrow = np.sin(X * l7.TAU / S * 9 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    rgb = l7.tint(base, low, furrow) * (1.0 + g[..., None] * 0.35)
    return rgb, 0.8 - furrow * 0.6 + g * 0.1, 0.15, 0.04, 0.5


def rings(seed, base, low):
    r = np.hypot(X - S / 2 + 0.5, Y - S / 2 + 0.5)
    w = np.sin(r * 0.55 + pfbm(S, seed, 3) * 4.0) * 0.5 + 0.5
    rgb = l7.tint(base, low, w * 0.7)
    rim = r > S / 2 - 8
    rgb = np.where(rim[..., None], rgb * 0.45, rgb)
    return rgb, 0.5 + w * 0.2, 0.2, 0.04, 0.4


def nightwood_leaves(seed):
    """Near-black leaves (夜木深綠黑 #1B231C) in clumps with gaps you can see through."""
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    leaf = pfbm(S, seed + 1, 2, grids=(32, 64))
    hole = (n < 0.40) | ((leaf < 0.3) & (n < 0.5))
    rgb = l7.tint((34, 44, 34), (16, 22, 17), leaf)
    rgba = np.dstack([rgb, np.where(hole, 0, 255).astype(np.float32)])
    return rgba, 0.4 + leaf * 0.4, 0.35, 0.04, 0.2


def siding(seed, dirt=None):
    """Lap siding painted slate green (石板綠 #5E6E62), its paint flaking to grey wood."""
    old = h.PAINT
    h.PAINT = (94, 110, 98)
    try:
        return h.boards(seed, dirt)
    finally:
        h.PAINT = old


def planks(seed):
    """Porch boards: grey weathered planks running along x, 4 to a block."""
    g = l7.photo("Wood051", seed)
    grain = np.sin(X * l7.TAU / S * 3 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    seam = ((Y + 16) % 32) < 1.5
    rgb = l7.tint((112, 104, 92), (78, 72, 64), grain * 0.7) * (1.0 + g[..., None] * 0.35)
    rgb = np.where(seam[..., None], rgb * 0.35, rgb)
    return rgb, np.where(seam, 0.1, 0.5 + g * 0.3), 0.25, 0.04, 0.4


def carpet(seed, dirt=None):
    """Beige wall-to-wall carpet (米色地毯 #B8A78A), flattened and grubby."""
    g = l7.photo("Carpet016", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((178, 162, 134), (142, 128, 104), n) * (1.0 + g[..., None] * 0.3)
    if dirt is not None:
        rgb = rgb + (np.array((104, 92, 74), np.float32) - rgb) * (dirt[..., None] * 0.6)
    return rgb, 0.5 + g * 0.3, 0.1, 0.04, 0.7


def wallpaper(seed, dirt=None):
    """Dull wallpaper: faded sage with a thin stripe, browned at the top where damp got in."""
    g = l7.photo("Wallpaper002B", seed)
    stripe = ((X + 4) % 32) < 3
    n = pfbm(S, seed + 1, 3)
    rgb = l7.tint((150, 154, 132), (120, 124, 106), n) * (1.0 + g[..., None] * 0.25)
    rgb = np.where(stripe[..., None], rgb * 0.82, rgb)
    if dirt is not None:
        rgb = rgb + (np.array((118, 98, 70), np.float32) - rgb) * (dirt[..., None] * 0.55)
    return rgb, 0.5 + g * 0.1, 0.15, 0.04, 0.3


def foundation(seed):
    g = l7.photo("Concrete034", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((104, 104, 98), (76, 76, 72), n) * (1.0 + g[..., None] * 0.4)
    return rgb, 0.5 + g * 0.4, 0.2, 0.04, 0.4


def base():
    v = lambda seed, k: seed + 1000 * k  # noqa: E731
    cube("l9_asphalt", [("", asphalt(921)), ("_v1", asphalt(v(921, 1))), ("_1", asphalt(v(921, 2), l7.stain(925)))])
    road = cube("l9_road_paint", [("", road_paint(931))])
    slab("l9_asphalt_slab", "l9_asphalt")
    slab("l9_road_paint_slab", road[0])
    walk = cube("l9_sidewalk", [("", sidewalk(941)), ("_v1", sidewalk(v(941, 1))), ("_9", sidewalk(v(941, 2), l7.spots(945)))])
    slab("l9_curb", walk[0])
    cube("l9_storm_drain", [("", storm_drain(951))])
    textures("l9_lawn_side", [("", lawn_side(961))])
    soil_tex = textures("l9_soil", [("", soil(963))])
    cube("l9_lawn", [("", blades(961)), ("_v1", blades(v(961, 1)))], top=None)
    # the lawn's sides are soil with grass at the top: rewrite its models as bottom/top
    for n in ("l9_lawn", "l9_lawn_v1"):
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "top": tex(n), "side": tex("l9_lawn_side"), "bottom": tex(soil_tex[0])}})
    cube("l9_soil", [("", soil(963))])
    cube("l9_forest_floor", [("", forest_floor(971)), ("_v1", forest_floor(v(971, 1)))])
    cube("l9_silt", [("", silt(975))])
    textures("l9_nightwood_bark", [("", bark(981, (40, 36, 32), (14, 13, 12)))])
    textures("l9_nightwood_top", [("", rings(983, (70, 58, 46), (40, 32, 26)))])
    pillar("l9_nightwood_log", "l9_nightwood_bark", "l9_nightwood_top")
    textures("l9_dead_bark", [("", bark(985, (128, 124, 116), (82, 78, 72)))])
    textures("l9_dead_top", [("", rings(987, (120, 110, 96), (90, 82, 72)))])
    pillar("l9_dead_log", "l9_dead_bark", "l9_dead_top")
    l7.save_pbr_rgba("l9_nightwood_leaves", *nightwood_leaves(991))
    dump(MODELS / "l9_nightwood_leaves.json", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped",
                                               "textures": {"all": tex("l9_nightwood_leaves")}})
    dump(STATES / "l9_nightwood_leaves.json", {"variants": {"": {"model": tex("l9_nightwood_leaves")}}})
    item("l9_nightwood_leaves")
    self_drop("l9_nightwood_leaves")
    sid = cube("l9_siding", [("", siding(1001)), ("_v1", siding(v(1001, 1))), ("_3", siding(v(1001, 2), l7.streaks(1005)))])
    shing = cube("l9_shingles", [("", h.shingles(1011)), ("_v1", h.shingles(v(1011, 1)))])
    stairs("l9_shingle_stairs", shing[0])
    slab("l9_shingle_slab", shing[0])
    cube("l9_porch_planks", [("", planks(1021))])
    cube("l9_beige_carpet", [("", carpet(1031)), ("_v1", carpet(v(1031, 1))), ("_1", carpet(v(1031, 2), l7.stain(1035)))])
    cube("l9_wallpaper", [("", wallpaper(1041)), ("_v1", wallpaper(v(1041, 1))), ("_1", wallpaper(v(1041, 2), l7.stain(1045)))])
    cube("l9_foundation", [("", foundation(1051))])


PARTS = {"lamp": lamp, "base": base}


def main(argv):
    for name in argv or PARTS:
        PARTS[name]()
        print("made", name)


if __name__ == "__main__":
    main(sys.argv[1:])
