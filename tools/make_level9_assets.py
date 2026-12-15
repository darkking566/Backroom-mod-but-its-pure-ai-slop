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


def asphalt(seed, wet=None, cracks=False):
    """Wet asphalt (濕柏油灰黑 #2B2D2F): coarse aggregate, optional hairline cracks on weathered variant, and a sheen where wet."""
    g = l7.photo("Gravel022", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    crack = (np.clip(1.0 - np.abs(pfbm(S, seed + 2, 4, grids=(4, 8, 16, 32)) - 0.5) * 55.0, 0, 1) * (n > 0.58)
             if cracks else np.zeros((S, S), np.float32))
    rgb = l7.tint((50, 52, 54), (30, 31, 33), n) * (1.0 + g[..., None] * 0.55)
    rgb = rgb * (1.0 - crack[..., None] * 0.55)
    smooth = 0.55 + np.clip(g, -0.5, 0) * 0.4
    if wet is not None:
        rgb = rgb * (1.0 - wet[..., None] * 0.3)
        smooth = smooth + wet * 0.35
    return rgb, 0.5 + g * 0.5 - crack * 0.25, np.clip(smooth, 0, 0.95), 0.04, 0.15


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


def siding(seed, dirt=None, peel=False):
    """Lap siding painted slate green (石板綠 #5E6E62): clean horizontal clapboards by default, weathered peel only on damaged variant."""
    g = l7.photo("Wood049", seed)
    grain = np.sin(X * l7.TAU / S * 2 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    yy = (Y + 8) % S
    row = (yy // 16).astype(int)
    rng = np.random.default_rng(seed)
    plank_var = rng.uniform(-0.04, 0.04, 8).astype(np.float32)[row]
    yin = yy % 16
    lap = yin >= 14
    rgb = l7.tint((98, 114, 102), (82, 96, 86), grain * 0.25) * (1.0 + g[..., None] * 0.12 + plank_var[..., None])
    peel_mask = (np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - 0.72) * 6.0, 0, 1)
                 if peel else np.zeros((S, S), np.float32))
    if peel:
        wood = l7.tint((104, 96, 84), (74, 68, 58), grain)
        rgb = rgb + (wood - rgb) * peel_mask[..., None]
    rgb = np.where(lap[..., None], rgb * 0.58, rgb * (0.93 + yin[..., None] / 16 * 0.09))
    hh = np.where(lap, 0.2, 0.45 + yin / 16 * 0.4) - peel_mask * 0.08 + g * 0.08
    if dirt is not None:
        rgb = rgb + (np.array((76, 82, 74), np.float32) - rgb) * (dirt[..., None] * 0.65)
    return rgb, hh, 0.28 - peel_mask * 0.08, 0.04, 0.25


def planks(seed, dirt=None):
    """Porch boards: grey weathered planks running along x, 4 to a block."""
    g = l7.photo("Wood051", seed)
    grain = np.sin(X * l7.TAU / S * 3 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    seam = ((Y + 16) % 32) < 1.5
    rgb = l7.tint((112, 104, 92), (78, 72, 64), grain * 0.7) * (1.0 + g[..., None] * 0.35)
    rgb = np.where(seam[..., None], rgb * 0.35, rgb)
    if dirt is not None:
        rgb = rgb + (np.array((68, 64, 58), np.float32) - rgb) * (dirt[..., None] * 0.6)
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


def foundation(seed, dirt=None):
    g = l7.photo("Concrete034", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((104, 104, 98), (76, 76, 72), n) * (1.0 + g[..., None] * 0.4)
    if dirt is not None:
        rgb = rgb + (np.array((62, 66, 58), np.float32) - rgb) * (dirt[..., None] * 0.6)
    return rgb, 0.5 + g * 0.4, 0.2, 0.04, 0.4


def base():
    v = lambda seed, k: seed + 1000 * k  # noqa: E731
    cube("l9_asphalt", [("", asphalt(921)), ("_v1", asphalt(v(921, 1))),
                        ("_1", asphalt(v(921, 2), l7.stain(925), cracks=True))])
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
    sid = cube("l9_siding", [("", siding(1001)), ("_v1", siding(v(1001, 1))), ("_v2", siding(v(1001, 2))),
                             ("_3", siding(v(1001, 3), l7.streaks(1005), peel=True)),
                             ("_1", siding(v(1001, 4), l7.stain(1007)))])
    shing = cube("l9_shingles", [("", h.shingles(1011)), ("_v1", h.shingles(v(1011, 1))),
                                 ("_8", h.shingles(v(1011, 2), l7.spots(1015)))])
    stairs("l9_shingle_stairs", shing[0])
    slab("l9_shingle_slab", shing[0])
    cube("l9_porch_planks", [("", planks(1021)), ("_v1", planks(v(1021, 1))),
                             ("_1", planks(v(1021, 2), l7.stain(1025)))])
    cube("l9_beige_carpet", [("", carpet(1031)), ("_v1", carpet(v(1031, 1))), ("_1", carpet(v(1031, 2), l7.stain(1035)))])
    cube("l9_wallpaper", [("", wallpaper(1041)), ("_v1", wallpaper(v(1041, 1))), ("_1", wallpaper(v(1041, 2), l7.stain(1045)))])
    cube("l9_foundation", [("", foundation(1051)), ("_v1", foundation(v(1051, 1))),
                           ("_1", foundation(v(1051, 2), l7.stain(1055)))])


# ------------------------------------------------------------------ B07: the houses

def boarded_window(seed):
    """A sash window boarded over from inside: grey boards across, the grimy glass showing between them."""
    rgba, hh, sm, f0, por = h.window(seed)
    g = l7.photo("Wood051", seed + 3)
    board = ((Y >= 20) & (Y < 44)) | ((Y >= 74) & (Y < 98))
    wood = l7.tint((104, 96, 84), (74, 68, 60), np.sin(X * 0.1) * 0.5 + 0.5) * (1.0 + g[..., None] * 0.3)
    nail = board & ((np.hypot(X - 14, (Y - 20) % 54 - 12) < 2.5) | (np.hypot(X - 114, (Y - 20) % 54 - 12) < 2.5))
    rgb = np.where(board[..., None], wood, rgba[..., :3])
    rgb = np.where(nail[..., None], 40.0, rgb)
    alpha = np.where(board, 255.0, rgba[..., 3])
    return np.dstack([rgb, alpha]), np.where(board, 0.7, hh), np.where(board, 0.25, sm), f0, por


def garage_door(seed):
    """A ribbed steel sectional door, white gone grey, a rust run at each seam."""
    g = l7.photo("PaintedMetal004", seed)
    rib = (Y % 32) < 3
    run = np.clip((pfbm(S, seed + 1, 4) - 0.6) * 4, 0, 1) * ((Y % 32) < 14)
    rgb = l7.tint((168, 168, 160), (132, 132, 126), g + 0.5) * (1.0 + g[..., None] * 0.2)
    rgb = np.where(rib[..., None], rgb * 0.55, rgb)
    rgb = rgb + (np.array((110, 74, 48), np.float32) - rgb) * (run[..., None] * 0.6)
    return rgb, np.where(rib, 0.2, 0.6), 0.35, 0.9, 0.05


def kitchen_tile(seed, dirt=None):
    """Off-white vinyl tiles in a checker, 32 px, scuffed."""
    g = l7.photo("Tiles107", seed)
    check = (((X // 32) + (Y // 32)) % 2).astype(np.float32)
    grout = ((X % 32) < 1.5) | ((Y % 32) < 1.5)
    rgb = l7.tint((196, 190, 172), (150, 146, 134), check * 0.6) * (1.0 + g[..., None] * 0.15)
    rgb = np.where(grout[..., None], rgb * 0.6, rgb)
    if dirt is not None:
        rgb = rgb + (np.array((120, 108, 88), np.float32) - rgb) * (dirt[..., None] * 0.6)
    return rgb, np.where(grout, 0.2, 0.55), 0.55, 0.04, 0.1


def flat(seed, base, low, photo_set="Plastic006", smooth=0.4):
    g = l7.photo(photo_set, seed)
    n = pfbm(S, seed + 1, 3)
    return l7.tint(base, low, n) * (1.0 + g[..., None] * 0.2), 0.5 + g * 0.3, smooth, 0.04, 0.2


def screen(seed):
    """A dead CRT screen: dark grey-green glass, a dusty sheen, the curve darker at the edges."""
    r = np.hypot(X - S / 2, Y - S / 2) / (S / 2)
    n = pfbm(S, seed, 3)
    rgb = l7.tint((44, 50, 46), (14, 16, 15), np.clip(r * 0.8 + n * 0.3, 0, 1))
    return rgb, np.full((S, S), 0.5, np.float32), 0.8, 0.04, 0.0


def quilt(seed):
    """A faded patchwork quilt."""
    g = l7.photo("Fabric028", seed)
    cell = (((X // 32) * 3 + (Y // 32) * 5) % 4).astype(int)
    cols = np.array([(124, 92, 82), (150, 138, 112), (92, 104, 96), (132, 120, 132)], np.float32)
    rgb = cols[cell] * (1.0 + g[..., None] * 0.3)
    seam = ((X % 32) < 1.5) | ((Y % 32) < 1.5)
    rgb = np.where(seam[..., None], rgb * 0.7, rgb)
    return rgb, 0.5 + g * 0.3, 0.1, 0.04, 0.7


def bed_frame(seed):
    g = l7.photo("Wood049", seed)
    grain = np.sin(X * 0.08 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    return l7.tint((96, 72, 52), (66, 48, 34), grain) * (1.0 + g[..., None] * 0.2), 0.5 + g * 0.2, 0.3, 0.04, 0.3


def model(name, textures_, elements, render=None):
    m = {"parent": "minecraft:block/block", "textures": textures_, "elements": elements}
    if render:
        m["render_type"] = render
    dump(MODELS / f"{name}.json", m)


def facing_states(name, models_by, extra=None):
    """Blockstate over facing (and optional extra property values -> model)."""
    variants = {}
    for facing, y in FACING_Y.items():
        for key, mdl in (models_by.items() if extra else [("", models_by)]):
            v = {"model": tex(mdl)}
            if y:
                v["y"] = y
            variants[f"facing={facing}" + (f",{extra}={key}" if extra else "")] = v
    dump(STATES / f"{name}.json", {"variants": variants})


def houses():
    v = lambda seed, k: seed + 1000 * k  # noqa: E731
    # the front door: Level 7's six-panel door halves, in Level 9's folder
    for half, top in (("_bottom", False), ("_top", True)):
        l7.save_pbr("l9_front_door" + half, *h.door_half(1101 + top, top))
    for half in ("bottom", "top"):
        for side in ("left", "right"):
            for op in ("", "_open"):
                dump(MODELS / f"l9_front_door_{half}_{side}{op}.json", {"parent": f"minecraft:block/door_{half}_{side}{op}",
                     "textures": {"bottom": tex("l9_front_door_bottom"), "top": tex("l9_front_door_top")}})
    closed = {"east": 0, "south": 90, "west": 180, "north": 270}
    open_l = {"east": 90, "south": 180, "west": 270, "north": 0}
    open_r = {"east": 270, "south": 0, "west": 90, "north": 180}
    variants = {}
    for facing in closed:
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for op in ("false", "true"):
                    for locked in ("false", "true"):
                        mv = {"model": tex(f"l9_front_door_{part}_{hinge}{'_open' if op == 'true' else ''}")}
                        rot = (open_l if hinge == "left" else open_r)[facing] if op == "true" else closed[facing]
                        if rot:
                            mv["y"] = rot
                        variants[f"facing={facing},half={half},hinge={hinge},locked={locked},open={op}"] = mv
    # vanilla door states also carry powered
    dump(STATES / "l9_front_door.json", {"variants": {k.replace(",open=", ",open=") + "": val for k, val in variants.items()}})
    dump(ITEMS / "l9_front_door.json", {"model": {"type": "minecraft:model", "model": tex("l9_front_door_bottom_left")}})
    table = LOOT / "l9_front_door.json"
    if not table.exists():
        dump(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item",
             "name": "noclip_backrooms:l9_front_door"}], "conditions": [{"condition": "minecraft:survives_explosion"},
             {"condition": "minecraft:block_state_property", "block": "noclip_backrooms:l9_front_door",
              "properties": {"half": "lower"}}]}], "random_sequence": "noclip_backrooms:blocks/l9_front_door"})

    l7.save_pbr_rgba("l9_window", *boarded_window(1111))
    dump(MODELS / "l9_window.json", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
                                     "textures": {"all": tex("l9_window")}})
    dump(STATES / "l9_window.json", {"variants": {"": {"model": tex("l9_window")}}})
    item("l9_window")
    self_drop("l9_window")
    cube("l9_garage_door", [("", garage_door(1121))])
    cube("l9_kitchen_tile", [("", kitchen_tile(1131)), ("_v1", kitchen_tile(v(1131, 1))), ("_1", kitchen_tile(v(1131, 2), l7.stain(1135)))])

    # the dead ceiling light: a frosted dish on a short stem, hanging from the ceiling
    model("l9_ceiling_light", {"metal": tex("l9_lamp_metal"), "glass": tex("l9_lamp_glass_off"), "particle": tex("l9_lamp_metal")}, [
        box([7, 13, 7], [9, 16, 9], "#metal"), box([4, 10, 4], [12, 13, 12], "#glass")])
    dump(STATES / "l9_ceiling_light.json", {"variants": {"": {"model": tex("l9_ceiling_light")}}})
    item("l9_ceiling_light")
    self_drop("l9_ceiling_light")

    # the porch light: a little lantern box on a wall plate (facing north = it sits on the south face of the block's
    # north neighbour... no: it hangs on the wall behind it, toward the block's south side)
    for suffix, glass, em in (("", "l9_lamp_glass", 12), ("_off", "l9_lamp_glass_off", 0)):
        model("l9_porch_light" + suffix, {"metal": tex("l9_lamp_metal"), "glass": tex(glass), "particle": tex("l9_lamp_metal")}, [
            box([5, 3, 15], [11, 12, 16], "#metal"),
            box([6, 4, 11], [10, 10, 15], "#glass", em),
            box([5.5, 10, 10.5], [10.5, 11.5, 15], "#metal")])
    facing_states("l9_porch_light", {"true": "l9_porch_light", "false": "l9_porch_light_off"}, extra="lit")
    item("l9_porch_light", tex("l9_porch_light_off"))
    self_drop("l9_porch_light")

    # the TV: a wood-cased CRT, screen on the north face
    l7.save_pbr("l9_tv_case", *bed_frame(1141))
    l7.save_pbr("l9_tv_screen", *screen(1143))
    small("l9_tv_case")
    small("l9_tv_screen")
    case = {"case": tex("l9_tv_case"), "screen": tex("l9_tv_screen"), "particle": tex("l9_tv_case")}
    els = [box([1, 0, 2], [15, 12, 15], "#case"), box([3, 2, 1.5], [13, 10, 2], "#screen", faces=("north",)),
           box([4, 12, 7], [12, 13, 11], "#case")]
    model("l9_tv", case, els)
    facing_states("l9_tv", "l9_tv")
    item("l9_tv")
    self_drop("l9_tv")

    # the bed, one cell long; tools/make_long_beds.py stretches it to two (head north, foot south)
    l7.save_pbr("l9_quilt", *quilt(1151))
    l7.save_pbr("l9_bed_frame", *bed_frame(1153))
    small("l9_quilt")
    small("l9_bed_frame")
    bt = {"quilt": tex("l9_quilt"), "frame": tex("l9_bed_frame"), "pillow": tex("l9_lamp_glass_off"), "particle": tex("l9_bed_frame")}
    model("l9_bed", bt, [
        box([0, 0, 0], [16, 16, 2], "#frame"),            # headboard
        box([0, 2, 2], [16, 6, 16], "#frame"),            # frame
        box([0.5, 6, 2], [15.5, 9, 16], "#quilt"),        # mattress under the quilt
        box([2, 9, 2.5], [14, 10.5, 6], "#pillow"),       # pillow
        box([0, 0, 15], [2, 2, 16], "#frame"), box([14, 0, 15], [16, 2, 16], "#frame")])
    dump(ITEMS / "l9_bed.json", {"model": {"type": "minecraft:model", "model": tex("l9_bed")}})
    self_drop("l9_bed")


# ------------------------------------------------------------------ B09: the ways out

def arrow_plate(seed, left):
    """Highway green with a white border and a fat white arrow in the lower half (leaving upper green clear for miles text)."""
    g = l7.photo("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((38, 96, 62), (26, 70, 46), n) * (1.0 + g[..., None] * 0.25)
    u = X if left else S - 1 - X
    border = (X < 6) | (X >= S - 6) | (Y < 22) | (Y >= S - 22)
    border &= ~((X < 2) | (X >= S - 2) | (Y < 18) | (Y >= S - 18))
    cy = 86.0
    head = (u >= 16) & (u < 44) & (np.abs(Y - cy) < (u - 16) * 0.55)
    shaft = (u >= 42) & (u < 110) & (np.abs(Y - cy) < 6.5)
    white = border | head | shaft
    scratch = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - 0.62) * 6, 0, 1)
    rgb = np.where(white[..., None], np.array((222, 222, 210), np.float32) * (1 - scratch[..., None] * 0.4), rgb)
    edge = (Y < 18) | (Y >= S - 18)
    rgb = np.where(edge[..., None], rgb * 0.0 + 70.0, rgb)
    return rgb, 0.5 + g * 0.2, np.where(white, 0.45, 0.35), 0.04, 0.1


def cracked_asphalt(seed):
    """Asphalt split by irregular frost-heave/root fractures (organic branching lines rather than a geometric ring)."""
    rgb, hh, sm, f0, por = asphalt(seed)
    warp_x = pfbm(S, seed + 3, 3, grids=(4, 8, 16)) * 28.0 - 14.0
    warp_y = pfbm(S, seed + 4, 3, grids=(4, 8, 16)) * 28.0 - 14.0
    f1 = np.clip(1.0 - np.abs(pfbm(S, seed + 5, 4, grids=(2, 4, 8, 16)) - 0.50) * 42.0, 0, 1)
    f2 = np.clip(1.0 - np.abs(pfbm(S, seed + 6, 4, grids=(4, 8, 16, 32)) - 0.48) * 38.0, 0, 1)
    diag = np.clip(1.0 - np.abs((X + warp_x - (Y + warp_y) * 0.85) / S) * 14.0, 0, 1)
    cross = np.clip(1.0 - np.abs(((S - 1 - X) + warp_y - Y * 0.6 - 24) / S) * 16.0, 0, 1) * 0.8
    mask = np.clip((f1 * 0.9 + f2 * 0.6 + diag * 0.5 + cross * 0.4) - 0.22, 0, 1) * 1.4
    c = np.clip(mask, 0, 1)
    rubble = pfbm(S, seed + 7, 3, grids=(8, 16, 32)) > 0.55
    crack_rgb = np.where(rubble[..., None], rgb * 0.42, rgb * 0.24)
    rgb = rgb + (crack_rgb - rgb) * c[..., None]
    return rgb, np.asarray(hh) - c * 0.55, sm * (1 - c * 0.5), f0, por


def charred_boards(seed):
    """Boards gone black and silver at the edges from an old fire."""
    g = l7.photo("Wood051", seed)
    grain = np.sin(X * 0.09 + pfbm(S, seed + 1, 3) * 6) * 0.5 + 0.5
    seam = (Y % 32) < 2
    rgb = l7.tint((58, 50, 44), (22, 20, 19), grain) * (1.0 + g[..., None] * 0.35)
    rgb = np.where(seam[..., None], rgb * 0.4, rgb)
    return rgb, np.where(seam, 0.1, 0.5 + g * 0.3), 0.15, 0.04, 0.4


def exits():
    l7.save_pbr("l9_arrow_left", *arrow_plate(1201, True))
    l7.save_pbr("l9_arrow_right", *arrow_plate(1201, False))
    small("l9_arrow_left")
    small("l9_arrow_right")
    # the plate stands along z; facing north the arrow points north: left on the west face, right on the east face
    model("l9_arrow_sign", {"left": tex("l9_arrow_left"), "right": tex("l9_arrow_right"), "edge": tex("l9_lamp_metal"),
                            "particle": tex("l9_arrow_left")}, [
        box([7.5, 2, 0], [8.5, 14, 16], "#edge", faces=("north", "south", "up", "down")),
        box([7.5, 2, 0], [8.5, 14, 16], "#left", faces=("west",)),
        box([7.5, 2, 0], [8.5, 14, 16], "#right", faces=("east",)),
        box([7, 0, 7], [9, 2, 9], "#edge")])
    facing_states("l9_arrow_sign", "l9_arrow_sign")
    item("l9_arrow_sign")
    self_drop("l9_arrow_sign")
    cracked = cube("l9_cracked_asphalt", [("", cracked_asphalt(1211)), ("_v1", cracked_asphalt(1212))])
    dump(STATES / "l9_cracked_asphalt.json", {"variants": {"": [
        {"model": tex(m), **({"y": rot} if rot else {})}
        for m in cracked for rot in (0, 90, 180, 270)
    ]}})
    l7.save_pbr("l9_cellar_door", *charred_boards(1221))
    small("l9_cellar_door")
    for part in ("bottom", "top", "open"):
        dump(MODELS / f"l9_cellar_door_{part}.json", {"parent": f"minecraft:block/template_trapdoor_{part}",
                                                      "textures": {"texture": tex("l9_cellar_door")}})
    variants = {}
    for facing, rot in FACING_Y.items():
        for half in ("bottom", "top"):
            for opened in ("false", "true"):
                v = {"model": tex(f"l9_cellar_door_{'open' if opened == 'true' else half}")}
                if rot:
                    v["y"] = rot
                variants[f"facing={facing},half={half},open={opened}"] = v
    dump(STATES / "l9_cellar_door.json", {"variants": variants})
    item("l9_cellar_door", tex("l9_cellar_door_bottom"))
    self_drop("l9_cellar_door")


# ------------------------------------------------------------------ B11: the kitchen cupboard, expired almond water

def cupboard_front(seed, searched):
    """Two painted cabinet doors over a drawer, cream paint gone grey and chipped; searched, one door hangs ajar."""
    g = l7.photo("Wood051", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((176, 168, 146), (128, 122, 106), n) * (1.0 + g[..., None] * 0.15)
    frame = (X < 6) | (X >= S - 6) | (Y < 6) | (Y >= S - 6) | ((X >= 61) & (X < 67)) | ((Y >= 34) & (Y < 40))
    rgb = np.where(frame[..., None], rgb * 0.75, rgb)
    knob = (np.hypot(X - 54, Y - 80) < 3) | (np.hypot(X - 74, Y - 80) < 3) | (np.hypot(X - 64, Y - 20) < 3)
    rgb = np.where(knob[..., None], 60.0, rgb)
    if searched:
        gap = (X >= 67) & (X < 80) & (Y >= 40) & (Y < S - 6)
        rgb = np.where(gap[..., None], 18.0, rgb)
    chip = np.clip((pfbm(S, seed + 3, 4, grids=(8, 16, 32, 64)) - 0.66) * 6, 0, 1)
    rgb = rgb + (np.array((104, 84, 62), np.float32) - rgb) * chip[..., None]
    return rgb, np.where(frame, 0.4, 0.6), 0.3, 0.04, 0.2


def kitchen():
    l7.save_pbr("l9_cupboard_front", *cupboard_front(1303, False))
    l7.save_pbr("l9_cupboard_front_open", *cupboard_front(1303, True))
    for suffix in ("", "_open"):
        dump(MODELS / f"l9_cupboard{suffix}.json", {"parent": "minecraft:block/orientable", "textures": {
            "front": tex(f"l9_cupboard_front{suffix}"), "side": tex("l9_porch_planks"), "top": tex("l9_porch_planks")}})
    variants = {}
    for facing, y in FACING_Y.items():
        for searched, suffix in (("false", ""), ("true", "_open")):
            v = {"model": tex(f"l9_cupboard{suffix}")}
            if y:
                v["y"] = y
            variants[f"facing={facing},searched={searched}"] = v
    dump(STATES / "l9_cupboard.json", {"variants": variants})
    item("l9_cupboard")
    self_drop("l9_cupboard")
    # the expired bottle looks exactly like the good one
    dump(ITEMS / "l9_expired_almond_water.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/level1/almond_water"}})


PARTS = {"lamp": lamp, "base": base, "houses": houses, "exits": exits, "kitchen": kitchen}


def main(argv):
    for name in argv or PARTS:
        PARTS[name]()
        print("made", name)


if __name__ == "__main__":
    main(sys.argv[1:])
