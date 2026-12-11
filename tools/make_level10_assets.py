"""Level 10 ("Field of Plenty", docs/5-樓層/017-Level10-豐裕麥田.md) textures, models and blockstates.

Rerunnable and deterministic; touches only l10_ files. Photo grain comes from the cached ambientCG CC0 sets in
tools/.cache/ambientcg. Reuses the Level 9 asset helpers (cube, slab, stairs, pillar, box, model ...) pointed at
Level 10's folders. Full-block faces are 128 px, props and plants 64 px, all with labPBR _n/_s.

Run from repo root:  py -I tools/make_level10_assets.py [part ...]   (no part = all)
then  py -I tools/make_level_block_drops.py
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level9_assets as l9  # noqa: E402
import make_level7_b04_assets as l7  # noqa: E402
import make_level7_house_assets as h  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402

ASSETS = l7.ASSETS
l9.MODELS = MODELS = ASSETS / "models/block/level10"
l7.TEX_BASE = ASSETS / "textures/block/level10"
l7.TEX_REAL = l7.REAL / "textures/block/level10"
STATES, ITEMS = l9.STATES, l9.ITEMS
S, X, Y = l7.S, l7.X, l7.Y
FACING_Y = l9.FACING_Y
box, dump, item, self_drop, small, model = l9.box, l9.dump, l9.item, l9.self_drop, l9.small, l9.model
cube, slab, stairs, pillar, textures = l9.cube, l9.slab, l9.stairs, l9.pillar, l9.textures


def tex(name):
    return f"noclip_backrooms:block/level10/{name}"


l9.tex = tex


def v(seed, k):
    return seed + 1000 * k


def facing_states(name, models_by, extra=None, x=None):
    """Blockstate over facing and one more property (value -> model); x: value -> x rotation."""
    variants = {}
    for facing, y in FACING_Y.items():
        for key, mdl in (models_by.items() if extra else [("", models_by)]):
            vv = {"model": tex(mdl)}
            if x and x.get(key):
                vv["x"] = x[key]
            if y:
                vv["y"] = y
            variants[f"facing={facing}" + (f",{extra}={key}" if extra else "")] = vv
    dump(STATES / f"{name}.json", {"variants": variants})


def prop(name, fields):
    """A 64 px prop texture with its labPBR maps."""
    if fields[0].shape[-1] == 4:
        l7.save_pbr_rgba(name, *fields)
    else:
        l7.save_pbr(name, *fields)
    small(name)
    return name


# ------------------------------------------------------------------ the ground (二.1)

def soil(seed, base=(96, 74, 52), low=(60, 46, 32)):
    """Field soil: dry brown loam, clods and small stones."""
    g = l7.photo("Ground054", seed)
    n = pfbm(S, seed + 1, 4)
    pebble = np.clip((pfbm(S, seed + 2, 3, grids=(32, 64, 128)) - 0.74) * 8, 0, 1)
    rgb = l7.tint(base, low, n) * (1.0 + g[..., None] * 0.5)
    rgb = rgb + (np.array((132, 124, 112), np.float32) - rgb) * pebble[..., None] * 0.6
    return rgb, 0.5 + g * 0.5 + pebble * 0.3, 0.2 + n * 0.1, 0.04, 0.6


def worm_soil(seed):
    """A metre down: darker, wetter earth, riddled with worm burrows and pale root threads."""
    rgb, hh, sm, f0, por = soil(seed, (70, 54, 40), (40, 30, 22))
    holes = np.zeros((S, S), np.float32)
    rng = np.random.default_rng(seed)
    for _ in range(14):
        cx, cy, r = rng.integers(S), rng.integers(S), rng.uniform(2.0, 4.5)
        d = np.hypot((X - cx + S / 2) % S - S / 2, (Y - cy + S / 2) % S - S / 2)
        holes = np.maximum(holes, np.clip(1.4 - d / r, 0, 1))
    roots = np.clip(1.0 - np.abs(pfbm(S, seed + 4, 4, grids=(8, 16, 32, 64)) - 0.5) * 70.0, 0, 1)
    rgb = rgb + (np.array((150, 128, 100), np.float32) - rgb) * roots[..., None] * 0.45
    rgb = rgb * (1.0 - holes[..., None] * 0.85)
    return rgb, np.asarray(hh) - holes * 0.6, np.asarray(sm) + 0.15, f0, por


def furrows(seed):
    """Tilled ground from above: ridges and furrows along x, four to a block, the furrows darker and damp."""
    rgb, hh, sm, f0, por = soil(seed)
    wob = pfbm(S, seed + 5, 3, grids=(4, 8, 16)) * 6.0
    ridge = np.cos((Y + wob) * l7.TAU / 32.0) * 0.5 + 0.5
    rgb = rgb * (0.62 + ridge[..., None] * 0.5)
    return rgb, np.asarray(hh) * 0.4 + ridge * 0.6, np.asarray(sm) + (1 - ridge) * 0.15, f0, por


def field_grass(seed):
    """Meadow grass from above: tussocky, yellow-green going to straw."""
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    fine = pfbm(S, seed + 1, 2, grids=(64, 128))
    dry = np.clip((pfbm(S, seed + 2, 3, grids=(4, 8, 16)) - 0.5) * 3, 0, 1)
    rgb = l7.tint((112, 124, 62), (58, 70, 36), n) * (0.78 + fine[..., None] * 0.45)
    rgb = rgb + (np.array((150, 140, 92), np.float32) - rgb) * dry[..., None] * 0.5
    return rgb, 0.4 + fine * 0.4, 0.3 + n * 0.1, 0.04, 0.5


def meadow_side(seed):
    rgb, hh, sm, f0, por = soil(seed)
    grass = field_grass(seed + 7)[0]
    fringe = (Y < 16 + pfbm(S, seed + 8, 2, grids=(16, 32)) * 14).astype(np.float32)
    return rgb + (grass - rgb) * fringe[..., None], hh, sm, f0, por


def rut(seed, wet=False):
    """The cart track's packed earth: two tyre-pressed ridges, pebbles, a sheen where it holds water."""
    rgb, hh, sm, f0, por = soil(seed, (112, 92, 70), (78, 62, 46))
    tread = (np.sin(Y * l7.TAU / 12.0) * 0.5 + 0.5) * (np.abs(X - S / 2) < 40)
    rgb = rgb * (0.85 + tread[..., None] * 0.2)
    smooth = np.asarray(sm) + tread * 0.1
    if wet:
        pool = np.clip((pfbm(S, seed + 9, 3, grids=(4, 8, 16)) - 0.55) * 5, 0, 1)
        rgb = rgb * (1 - pool[..., None] * 0.35)
        smooth = smooth + pool * 0.5
    return rgb, np.asarray(hh) * 0.6 + tread * 0.3, np.clip(smooth, 0, 0.9), f0, por


def lake_mud(seed):
    """The lakes' margin: dark wet mud, slick, a few reed stubs."""
    g = l7.photo("Ground054", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = l7.tint((72, 62, 48), (38, 34, 28), n) * (1.0 + g[..., None] * 0.3)
    return rgb, 0.45 + g * 0.25, 0.7 + n * 0.15, 0.04, 0.3


def asphalt_patch(seed):
    """Where the road nears a city: old grey asphalt in patches, broken at the edges, earth between."""
    rgb, hh, sm, f0, por = l9.asphalt(seed)
    rgb = rgb * 1.55
    broke = np.clip((pfbm(S, seed + 3, 4, grids=(4, 8, 16, 32)) - 0.68) * 8, 0, 1)
    dirt = soil(seed + 4, (112, 92, 70), (78, 62, 46))[0]
    rgb = rgb + (dirt - rgb) * broke[..., None]
    return rgb, np.asarray(hh) - broke * 0.3, np.asarray(sm) * (1 - broke), f0, por


def fieldstone(seed):
    """Stones cleared off the field and piled: rounded, lichened, packed with earth."""
    g = l7.photo("Rock030", seed)
    rng = np.random.default_rng(seed)
    pts = rng.uniform(0, S, (18, 2))
    d1 = np.full((S, S), 1e9, np.float32)
    d2 = np.full((S, S), 1e9, np.float32)
    shade = np.zeros((S, S), np.float32)
    for i, (px, py) in enumerate(pts):
        dx = (X - px + S / 2) % S - S / 2
        dy = (Y - py + S / 2) % S - S / 2
        d = np.hypot(dx, dy)
        closer = d < d1
        d2 = np.where(closer, d1, np.minimum(d2, d))
        shade = np.where(closer, (i * 37 % 11) / 11.0, shade)
        d1 = np.where(closer, d, d1)
    edge = np.clip((d2 - d1) / 6.0, 0, 1)
    rgb = l7.tint((150, 146, 136), (96, 92, 86), shade) * (1.0 + g[..., None] * 0.4)
    lichen = np.clip((pfbm(S, seed + 2, 4) - 0.64) * 6, 0, 1) * edge
    rgb = rgb + (np.array((150, 150, 96), np.float32) - rgb) * lichen[..., None] * 0.5
    rgb = rgb * (0.35 + edge[..., None] * 0.65)
    return rgb, edge * 0.8 + g * 0.2, 0.3, 0.04, 0.3


def ground():
    cube("l10_soil", [("", soil(2001)), ("_v1", soil(v(2001, 1)))])
    cube("l10_worm_soil", [("", worm_soil(2011)), ("_v1", worm_soil(v(2011, 1)))])
    soil_side = "l10_soil"
    cube("l10_field_soil", [("", furrows(2021)), ("_v1", furrows(v(2021, 1)))])
    for n in ("l10_field_soil", "l10_field_soil_v1"):
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "top": tex(n), "side": tex(soil_side), "bottom": tex(soil_side)}})
    textures("l10_meadow_side", [("", meadow_side(2031))])
    cube("l10_meadow", [("", field_grass(2031)), ("_v1", field_grass(v(2031, 1)))])
    for n in ("l10_meadow", "l10_meadow_v1"):
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "top": tex(n), "side": tex("l10_meadow_side"), "bottom": tex(soil_side)}})
    cube("l10_rut", [("", rut(2041)), ("_v1", rut(v(2041, 1))), ("_1", rut(v(2041, 2), True))])
    cube("l10_lake_mud", [("", lake_mud(2051)), ("_v1", lake_mud(v(2051, 1)))])
    cube("l10_asphalt_patch", [("", asphalt_patch(2061)), ("_v1", asphalt_patch(v(2061, 1)))])
    cube("l10_fieldstone", [("", fieldstone(2071)), ("_v1", fieldstone(v(2071, 1)))])


# ------------------------------------------------------------------ what grows (二.1): 64 px cutouts

def stalks(seed, count, height, lean, head, colour, low, head_colour=None, head_len=22, head_w=5.0, bend=0.0):
    """Stalks rising from the bottom edge (128 px, cut out); head: draw a grain head at the top of each."""
    rng = np.random.default_rng(seed)
    rgba = np.zeros((S, S, 4), np.float32)
    hgt = np.zeros((S, S), np.float32)
    for k in range(count):
        x0 = rng.uniform(6, S - 6)
        top = S - height * rng.uniform(0.82, 1.0)
        tilt = rng.uniform(-lean, lean)
        t = np.clip((S - Y) / max(S - top, 1), 0, 1)  # 0 at the bottom, 1 at the top
        cx = x0 + tilt * t + bend * t * t
        width = 1.6 - t * 0.6
        stem = (np.abs(X - cx) < width) & (Y >= top) & (Y < S)
        shade = 0.75 + rng.uniform(0, 0.35)
        col = l7.tint(colour, low, 1 - t) * shade
        rgba[..., :3] = np.where(stem[..., None], col, rgba[..., :3])
        rgba[..., 3] = np.where(stem, 255, rgba[..., 3])
        hgt = np.where(stem, 0.5 + t * 0.3, hgt)
        if head:
            hc = head_colour or colour
            yy = (Y - top) / head_len
            hx = x0 + tilt + bend
            grain = (np.abs(X - hx) < head_w * np.maximum(np.sin(np.clip(yy, 0, 1) * np.pi), 0) ** 0.5 + 0.5) & (yy > -0.05) & (yy < 1.0)
            kernel = (np.sin((Y - top) * 1.3) * 0.5 + 0.5)
            col = np.array(hc, np.float32) * (0.78 + kernel[..., None] * 0.3) * shade
            rgba[..., :3] = np.where(grain[..., None], col, rgba[..., :3])
            rgba[..., 3] = np.where(grain, 255, rgba[..., 3])
            hgt = np.where(grain, 0.7 + kernel * 0.3, hgt)
            awn = (np.abs(X - hx - (Y - top + 8) * 0.25 * np.sign(tilt + 1e-6)) < 0.6) & (Y > top - 10) & (Y < top + 4)
            rgba[..., :3] = np.where(awn[..., None], np.array(hc, np.float32) * 0.9, rgba[..., :3])
            rgba[..., 3] = np.where(awn, 255, rgba[..., 3])
    return rgba, hgt, 0.25, 0.04, 0.4


def flowers(seed, count):
    """Canola: green stems topped with loose clusters of four-petalled yellow flowers."""
    rgba, hgt, sm, f0, por = stalks(seed, count, 116, 6, False, (84, 120, 52), (50, 80, 34))
    rng = np.random.default_rng(seed + 1)
    for _ in range(count * 4):
        cx, cy = rng.uniform(4, S - 4), rng.uniform(6, 52)
        d = np.hypot(X - cx, Y - cy)
        petal = d < rng.uniform(3.0, 5.0)
        col = np.array((236, 206, 36), np.float32) * rng.uniform(0.85, 1.05)
        rgba[..., :3] = np.where(petal[..., None], col * (1.0 - (d / 6.0)[..., None] * 0.25), rgba[..., :3])
        rgba[..., 3] = np.where(petal, 255, rgba[..., 3])
        hgt = np.where(petal, 0.8, hgt)
    return rgba, hgt, sm, f0, por


def plant(name, fields, parent="crop"):
    prop(name, fields)
    key = "crop" if parent == "crop" else "cross"
    dump(MODELS / f"{name}.json", {"parent": f"minecraft:block/{parent}", "render_type": "minecraft:cutout",
                                   "textures": {key: tex(name), "particle": tex(name)}})


def plant_block(name, models_):
    dump(STATES / f"{name}.json", {"variants": {"": l9.weighted(models_)}})
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": tex(models_[0])}})
    self_drop(name)


def plants():
    gold, straw, head = (212, 178, 92), (150, 128, 70), (226, 190, 102)
    plant("l10_wheat", stalks(2101, 26, 126, 7, True, gold, straw, head, head_w=6.0))
    plant("l10_wheat_v1", stalks(2102, 24, 120, 9, True, gold, straw, head, head_w=6.0))
    plant_block("l10_wheat", ["l10_wheat", "l10_wheat_v1"])
    # lodged: flattened by wind and rain, the heads bent down toward the soil
    plant("l10_lodged_wheat", stalks(2111, 18, 70, 4, True, gold, straw, head, bend=34, head_w=6.0))
    plant_block("l10_lodged_wheat", ["l10_lodged_wheat"])
    plant("l10_stubble", stalks(2121, 26, 34, 3, False, (186, 170, 120), (130, 112, 72)))
    plant_block("l10_stubble", ["l10_stubble"])
    plant("l10_canola", flowers(2131, 10), "cross")
    plant_block("l10_canola", ["l10_canola"])
    plant("l10_meadow_grass", stalks(2141, 30, 80, 14, False, (120, 140, 70), (70, 90, 44)), "cross")
    plant("l10_meadow_grass_v1", stalks(2142, 22, 60, 18, False, (150, 146, 90), (90, 96, 54)), "cross")
    plant_block("l10_meadow_grass", ["l10_meadow_grass", "l10_meadow_grass_v1"])


# ------------------------------------------------------------------ the hedgerows (二.2) and the field's posts

def hedge_leaves(seed):
    """Hedge foliage: dense mid-green hawthorn leaves in clumps, a few gaps of shadow, cut out where they open."""
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    leaf = pfbm(S, seed + 1, 2, grids=(32, 64))
    hole = (n < 0.32) | ((leaf < 0.25) & (n < 0.45))
    rgb = l7.tint((86, 110, 58), (38, 54, 30), leaf) * (0.8 + n[..., None] * 0.35)
    return np.dstack([rgb, np.where(hole, 0, 255).astype(np.float32)]), 0.4 + leaf * 0.4, 0.35, 0.04, 0.2


def weathered_wood(seed, base=(130, 122, 108), low=(86, 80, 70), across=False):
    """Silvered, split wood: grain along y (or x), dark cracks."""
    g = l7.photo("Wood051", seed)
    a, b = (Y, X) if across else (X, Y)
    grain = np.sin(a * l7.TAU / S * 5 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    crack = np.clip(1.0 - np.abs(pfbm(S, seed + 2, 4, grids=(4, 8, 16, 32)) - 0.5) * 50, 0, 1) * (grain > 0.6)
    rgb = l7.tint(base, low, grain * 0.7) * (1.0 + g[..., None] * 0.35)
    rgb = rgb * (1 - crack[..., None] * 0.6)
    return rgb, 0.5 + g * 0.3 - crack * 0.3, 0.2, 0.04, 0.4


def fence(name, texture):
    t = {"texture": tex(texture)}
    for part in ("post", "side", "inventory"):
        dump(MODELS / f"{name}_{part}.json", {"parent": f"minecraft:block/fence_{part}", "textures": t})
    mp = [{"apply": {"model": tex(name + "_post")}}]
    for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        a = {"model": tex(name + "_side"), "uvlock": True}
        if y:
            a["y"] = y
        mp.append({"when": {side: "true"}, "apply": a})
    dump(STATES / f"{name}.json", {"multipart": mp})
    item(name, tex(name + "_inventory"))
    self_drop(name)


def gate(name, texture):
    t = {"texture": tex(texture)}
    for part in ("", "_open", "_wall", "_wall_open"):
        dump(MODELS / f"{name}{part}.json", {"parent": f"minecraft:block/template_fence_gate{part}", "textures": t})
    rot = {"south": 0, "west": 90, "north": 180, "east": 270}
    variants = {}
    for facing, y in rot.items():
        for wall in ("false", "true"):
            for op in ("false", "true"):
                mv = {"model": tex(name + ("_wall" if wall == "true" else "") + ("_open" if op == "true" else "")), "uvlock": True}
                if y:
                    mv["y"] = y
                variants[f"facing={facing},in_wall={wall},open={op}"] = mv
    dump(STATES / f"{name}.json", {"variants": variants})
    item(name, tex(name))
    self_drop(name)


def burlap(seed):
    g = l7.photo("Fabric030", seed)
    weave = (np.sin(X * 1.6) * np.sin(Y * 1.6)) * 0.5 + 0.5
    rgb = l7.tint((168, 146, 104), (120, 100, 70), weave * 0.5) * (1.0 + g[..., None] * 0.3)
    return rgb, 0.4 + weave * 0.3, 0.1, 0.04, 0.7


def scarecrow_face(seed):
    """The sack head's front: stitched eyes and a stitched mouth, rain-stained."""
    rgb, hh, sm, f0, por = burlap(seed)
    eye = (np.hypot(X - 40, Y - 52) < 9) | (np.hypot(X - 88, Y - 52) < 9)
    cross = ((np.abs((X - 40) - (Y - 52)) < 2.5) | (np.abs((X - 40) + (Y - 52)) < 2.5)) & (np.hypot(X - 40, Y - 52) < 10)
    cross |= ((np.abs((X - 88) - (Y - 52)) < 2.5) | (np.abs((X - 88) + (Y - 52)) < 2.5)) & (np.hypot(X - 88, Y - 52) < 10)
    mouth = (np.abs(Y - 92 - np.sin(X * 0.2) * 2) < 2.5) & (X > 34) & (X < 94)
    stitch = mouth & ((X % 10) < 3) | ((np.abs(Y - 92) < 7) & ((X % 10) < 2) & (X > 34) & (X < 94))
    dark = cross | stitch
    rgb = np.where(eye[..., None] & ~cross[..., None], rgb * 0.8, rgb)
    rgb = np.where(dark[..., None], 34.0, rgb)
    run = np.clip((pfbm(S, seed + 3, 3) - 0.5) * 2, 0, 1) * (Y / S)
    rgb = rgb * (1 - run[..., None] * 0.3)
    return rgb, np.asarray(hh) - dark * 0.3, sm, f0, por


def plaid(seed):
    g = l7.photo("Fabric028", seed)
    a = ((X // 16) % 2 == 0).astype(np.float32)
    b = ((Y // 16) % 2 == 0).astype(np.float32)
    rgb = l7.tint((128, 62, 52), (74, 52, 46), (a + b) * 0.5) * (1.0 + g[..., None] * 0.3) * 0.85
    return rgb, 0.4 + g * 0.3, 0.1, 0.04, 0.7


def straw(seed, alpha=False):
    """Loose straw: bright and pale stalks every which way."""
    n = pfbm(S, seed, 3)
    rng = np.random.default_rng(seed)
    rgb = l7.tint((196, 168, 96), (140, 116, 62), n)
    hgt = np.full((S, S), 0.3, np.float32)
    cover = np.zeros((S, S), bool)
    for _ in range(220):
        x0, y0, ang, ln = rng.uniform(0, S), rng.uniform(0, S), rng.uniform(0, np.pi), rng.uniform(14, 40)
        dx, dy = np.cos(ang), np.sin(ang)
        px, py = (X - x0 + S / 2) % S - S / 2, (Y - y0 + S / 2) % S - S / 2
        along = px * dx + py * dy
        side = np.abs(-px * dy + py * dx)
        st = (side < 1.1) & (np.abs(along) < ln / 2)
        rgb = np.where(st[..., None], np.array((220, 196, 120), np.float32) * rng.uniform(0.75, 1.05), rgb)
        hgt = np.where(st, 0.6 + rng.uniform(0, 0.4), hgt)
        cover |= st
    if alpha:
        return np.dstack([rgb, np.where(cover | (n > 0.62), 255, 0).astype(np.float32)]), hgt, 0.15, 0.04, 0.5
    return rgb, hgt, 0.15, 0.04, 0.5


def paw_prints(seed):
    """A dog's prints in a line, pressed into wet earth; transparent around them."""
    rgba = np.zeros((S, S, 4), np.float32)
    hgt = np.zeros((S, S), np.float32)
    for cx, cy in ((44, 40), (84, 100)):
        pad = np.hypot((X - cx) / 11.0, (Y - cy) / 9.0) < 1
        toes = np.zeros((S, S), bool)
        for tx, ty in ((-11, -14), (-4, -19), (4, -19), (11, -14)):
            toes |= np.hypot(X - cx - tx, Y - cy - ty) < 4.2
        mark = pad | toes
        rgba[..., :3] = np.where(mark[..., None], np.array((58, 44, 32), np.float32), rgba[..., :3])
        rgba[..., 3] = np.where(mark, 235, rgba[..., 3])
        hgt = np.where(mark, 0.1, hgt)
    return rgba, hgt, 0.6, 0.04, 0.3


def hedges():
    l7.save_pbr("l10_hedge_bark", *l9.bark(2201, (104, 96, 84), (52, 48, 42)))
    l7.save_pbr("l10_hedge_top", *l9.rings(2203, (150, 126, 92), (104, 84, 60)))
    pillar("l10_hedge_log", "l10_hedge_bark", "l10_hedge_top")
    l7.save_pbr_rgba("l10_hedge_leaves", *hedge_leaves(2211))
    dump(MODELS / "l10_hedge_leaves.json", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped",
                                            "textures": {"all": tex("l10_hedge_leaves")}})
    dump(STATES / "l10_hedge_leaves.json", {"variants": {"": {"model": tex("l10_hedge_leaves")}}})
    item("l10_hedge_leaves")
    self_drop("l10_hedge_leaves")

    prop("l10_post_wood", weathered_wood(2221))
    fence("l10_field_post", "l10_post_wood")
    fence("l10_rail_fence", "l10_post_wood")
    gate("l10_rail_gate", "l10_post_wood")
    # the waymark: a grey post with a white band and a number stencilled in black at the top
    rgb, hh, sm, f0, por = weathered_wood(2231)
    band = (Y < 40)
    rgb = np.where(band[..., None], np.array((206, 204, 196), np.float32) * (0.9 + l7.photo("PaintedMetal004", 2232)[..., None] * 0.2), rgb)
    digits = band & (((np.abs(X - 54) < 3) & (Y > 10) & (Y < 32)) | ((np.abs(X - 74) < 3) & (Y > 10) & (Y < 32))
                     | ((np.abs(Y - 11) < 2.5) & (np.abs(X - 74) < 8)) | ((np.abs(Y - 31) < 2.5) & (np.abs(X - 74) < 8)))
    rgb = np.where(digits[..., None], 30.0, rgb)
    prop("l10_waymark_wood", (rgb, hh, sm, f0, por))
    fence("l10_waymark_post", "l10_waymark_wood")
    # utility poles: creosoted wood, a crossarm of the same
    prop("l10_pole_wood", weathered_wood(2241, (88, 70, 52), (52, 40, 30)))
    l7.save_pbr("l10_pole_side", *weathered_wood(2243, (88, 70, 52), (52, 40, 30)))
    l7.save_pbr("l10_pole_end", *l9.rings(2245, (110, 86, 60), (70, 52, 36)))
    pillar("l10_pole", "l10_pole_side", "l10_pole_end")
    fence("l10_pole_top", "l10_pole_wood")

    prop("l10_burlap", burlap(2251))
    prop("l10_scarecrow_face", scarecrow_face(2253))
    prop("l10_plaid", plaid(2255))
    prop("l10_straw", straw(2257))
    t = {"burlap": tex("l10_burlap"), "face": tex("l10_scarecrow_face"), "shirt": tex("l10_plaid"), "straw": tex("l10_straw"),
         "post": tex("l10_post_wood"), "particle": tex("l10_burlap")}
    model("l10_scarecrow", t, [
        box([6, 0, 6], [10, 3, 10], "#post"),                             # the post's top, into the shirt
        box([4, 2, 6], [12, 9, 10], "#shirt"),                            # body
        box([0, 7, 6.5], [16, 9, 9.5], "#shirt"),                         # arms out along the crossbar
        box([0, 5.5, 7], [1.5, 7, 9], "#straw"), box([14.5, 5.5, 7], [16, 7, 9], "#straw"),  # straw at the cuffs
        box([5, 9, 5], [11, 15, 11], "#burlap", faces=("south", "east", "west", "up", "down")),
        box([5, 9, 5], [11, 15, 11], "#face", faces=("north",)),
        box([3.5, 14.5, 3.5], [12.5, 15.5, 12.5], "#straw"),              # hat brim
        box([5.5, 15.5, 5.5], [10.5, 18, 10.5], "#straw")])               # crown
    facing_states("l10_scarecrow", "l10_scarecrow")
    item("l10_scarecrow")
    self_drop("l10_scarecrow")

    l7.save_pbr_rgba("l10_paw_prints", *paw_prints(2261))
    small("l10_paw_prints")
    dump(MODELS / "l10_paw_prints.json", {"parent": "minecraft:block/carpet", "render_type": "minecraft:cutout",
                                          "textures": {"wool": tex("l10_paw_prints"), "particle": tex("l10_soil")}})
    dump(STATES / "l10_paw_prints.json", {"variants": {"": [{"model": tex("l10_paw_prints"), "y": y} for y in (0, 90, 180, 270)]}})


# ------------------------------------------------------------------ the barns' walls and roofs (三.1)

def vertical_boards(seed, paint, low, flake=0.62, dirt=None):
    """Board-and-batten barn siding: boards running up, a batten every 32 px, paint flaking to grey wood."""
    g = l7.photo("Wood051", seed)
    n = pfbm(S, seed + 1, 4)
    grain = np.sin(X * l7.TAU / S * 11 + pfbm(S, seed + 2, 3) * 5.0) * 0.5 + 0.5
    batten = ((X + 4) % 32) < 5
    seam = ((X + 4) % 32 >= 5) & ((X + 4) % 32 < 6.5)
    rgb = l7.tint(paint, low, n * 0.8) * (1.0 + g[..., None] * 0.3)
    bare = np.clip((pfbm(S, seed + 3, 4, grids=(8, 16, 32, 64)) - flake) * 6, 0, 1)
    wood = l7.tint((128, 120, 106), (84, 78, 68), grain)
    rgb = rgb + (wood - rgb) * bare[..., None]
    rgb = np.where(batten[..., None], rgb * 1.08, rgb)
    rgb = np.where(seam[..., None], rgb * 0.3, rgb)
    if dirt is not None:
        rgb = rgb + (np.array((70, 58, 44), np.float32) - rgb) * (dirt[..., None] * 0.6)
    hh = np.where(batten, 0.85, np.where(seam, 0.05, 0.5 + g * 0.2 - bare * 0.1))
    return rgb, hh, 0.25 + (1 - bare) * 0.1, 0.04, 0.4


def floorboards(seed, stain=None):
    g = l7.photo("Wood049", seed)
    grain = np.sin(X * l7.TAU / S * 2 + pfbm(S, seed + 1, 3) * 7.0) * 0.5 + 0.5
    seam = ((Y + 10) % 32) < 1.5
    rgb = l7.tint((128, 98, 70), (90, 66, 46), grain * 0.7) * (1.0 + g[..., None] * 0.3)
    wear = np.clip(pfbm(S, seed + 2, 3, grids=(4, 8, 16)) - 0.5, 0, 1) * 0.6
    rgb = rgb * (1 + wear[..., None] * 0.3)
    rgb = np.where(seam[..., None], rgb * 0.3, rgb)
    if stain is not None:
        rgb = rgb + (np.array((50, 30, 22), np.float32) - rgb) * (stain[..., None] * 0.75)
    return rgb, np.where(seam, 0.1, 0.5 + g * 0.3), 0.35, 0.04, 0.3


def big_stain(seed):
    """A wide dark stain soaked into the boards, darkest in the middle (四.7)."""
    r = np.hypot(X - S / 2, Y - S / 2) / (S / 2)
    n = pfbm(S, seed, 4, grids=(4, 8, 16, 32))
    return np.clip(1.2 - r * 1.3 + (n - 0.5) * 0.9, 0, 1)


def floral_paper(seed, dirt=None):
    """Farmhouse wallpaper: cream with a small faded sprig, yellowed and peeling at the seams."""
    rgb, hh, sm, f0, por = l9.wallpaper(seed, dirt)
    rgb = rgb * np.array((1.12, 1.06, 0.92), np.float32)
    cx, cy = (X % 32) - 16, ((Y + (X // 32) % 2 * 16) % 32) - 16
    sprig = (np.hypot(cx, cy) < 3.2) | ((np.abs(cx - cy * 0.3) < 0.9) & (cy > 0) & (cy < 9))
    rgb = np.where(sprig[..., None], rgb * np.array((0.78, 0.72, 0.7), np.float32), rgb)
    return rgb, hh, sm, f0, por


def hewn(seed):
    """A hewn beam's side: adze-scalloped, dark with age."""
    g = l7.photo("Wood066", seed)
    scallop = (np.cos(Y * l7.TAU / 21.0 + np.sin(X * 0.05) * 2) * 0.5 + 0.5)
    rgb = l7.tint((106, 84, 60), (64, 50, 36), scallop * 0.6) * (1.0 + g[..., None] * 0.35)
    return rgb, 0.4 + scallop * 0.4, 0.25, 0.04, 0.4


def corrugated(seed, dirt=None):
    """Galvanised corrugated tin: ribs along y, dull zinc spangle, rust bleeding from the nail lines."""
    g = l7.photo("Metal032", seed)
    rib = np.cos(X * l7.TAU / 16.0) * 0.5 + 0.5
    rgb = l7.tint((150, 154, 156), (104, 108, 110), rib * 0.6) * (1.0 + g[..., None] * 0.3)
    nails = ((Y % 64) < 3)
    rust = np.clip((pfbm(S, seed + 1, 4) - 0.55) * 3, 0, 1) * np.clip(1 - ((Y % 64) / 40.0), 0, 1)
    rgb = rgb + (np.array((128, 76, 40), np.float32) - rgb) * (rust[..., None] * 0.7 + nails[..., None] * 0.4)
    if dirt is not None:
        rgb = rgb + (np.array((84, 64, 46), np.float32) - rgb) * (dirt[..., None] * 0.55)
    return rgb, 0.3 + rib * 0.6, 0.45 - rust * 0.3, 0.92, 0.05


def window_pane(seed):
    """A four-light barn window: grey wooden sash, the glass grimy and cobwebbed in a corner."""
    g = l7.photo("Wood051", seed)
    frame = (X < 8) | (X >= S - 8) | (Y < 8) | (Y >= S - 8) | (np.abs(X - S / 2) < 4) | (np.abs(Y - S / 2) < 4)
    wood = l7.tint((122, 116, 104), (84, 80, 72), np.sin(X * 0.1) * 0.5 + 0.5) * (1.0 + g[..., None] * 0.3)
    grime = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    glass = l7.tint((140, 150, 146), (98, 100, 90), grime)
    web = np.clip(1 - np.hypot(X - 12, Y - 12) / 34, 0, 1) * (np.sin(np.arctan2(Y - 12, X - 12) * 18) > 0.6)
    glass = glass + (255 - glass) * web[..., None] * 0.4
    rgb = np.where(frame[..., None], wood, glass)
    alpha = np.where(frame, 255, 120 + grime * 90 + web * 80)
    return np.dstack([rgb, alpha]), np.where(frame, 0.7, 0.4), np.where(frame, 0.25, 0.75), 0.04, 0.1


def pane(name, texture):
    t = {"pane": tex(texture), "edge": tex(texture)}
    for part in ("post", "side", "side_alt", "noside", "noside_alt"):
        dump(MODELS / f"{name}_{part}.json", {"parent": f"minecraft:block/template_glass_pane_{part}",
                                             "render_type": "minecraft:translucent", "textures": t})
    mp = [{"apply": {"model": tex(name + "_post")}},
          {"when": {"north": "true"}, "apply": {"model": tex(name + "_side")}},
          {"when": {"east": "true"}, "apply": {"model": tex(name + "_side"), "y": 90}},
          {"when": {"south": "true"}, "apply": {"model": tex(name + "_side_alt")}},
          {"when": {"west": "true"}, "apply": {"model": tex(name + "_side_alt"), "y": 90}},
          {"when": {"north": "false"}, "apply": {"model": tex(name + "_noside")}},
          {"when": {"east": "false"}, "apply": {"model": tex(name + "_noside_alt")}},
          {"when": {"south": "false"}, "apply": {"model": tex(name + "_noside_alt"), "y": 90}},
          {"when": {"west": "false"}, "apply": {"model": tex(name + "_noside"), "y": 270}}]
    dump(STATES / f"{name}.json", {"multipart": mp})
    dump(MODELS / f"{name}_item.json", {"parent": "minecraft:item/generated", "textures": {"layer0": tex(texture)}})
    item(name, tex(name + "_item"))
    self_drop(name)


def door_face(seed, kind, top):
    """Door halves (128 px): a plank shed door with a Z brace, a white farmhouse panel door, or the quiet one."""
    if kind == "shed":
        rgb, hh, sm, f0, por = weathered_wood(seed, (124, 108, 86), (84, 72, 56))
        seam = (X % 32) < 1.5
        rgb = np.where(seam[..., None], rgb * 0.35, rgb)
        rail = (np.abs(Y - (104 if not top else 24)) < 8)
        diag = (np.abs((X - 8) - ((S - 16 - (Y - 0)) if not top else (S - 16 - Y))) < 7) & (X > 8) & (X < S - 8)
        brace = rail | (diag if not top else diag)
        rgb = np.where(brace[..., None], rgb * 1.12, rgb)
        if not top:
            latch = (np.abs(X - 112) < 5) & (np.abs(Y - 20) < 10)
            rgb = np.where(latch[..., None], 46.0, rgb)
        return rgb, np.where(brace, 0.8, np.asarray(hh)), sm, f0, por
    if kind == "house":
        old = h.PAINT
        h.PAINT = (214, 208, 194)
        try:
            return h.door_half(seed, top)
        finally:
            h.PAINT = old
    # the quiet door: dark varnished panels, polished bright where hands have been (none have)
    g = l7.photo("Wood049", seed)
    rgb = l7.tint((66, 44, 30), (38, 24, 16), np.sin(Y * 0.07 + pfbm(S, seed + 1, 3) * 5) * 0.5 + 0.5) * (1 + g[..., None] * 0.25)
    panel = ((X > 18) & (X < 58) | (X > 70) & (X < 110)) & ((Y > 16) & (Y < 112))
    rgb = np.where(panel[..., None], rgb * 0.8, rgb)
    if not top:
        knob = np.hypot(X - 108, Y - 10) < 6
        rgb = np.where(knob[..., None], np.array((176, 150, 96), np.float32), rgb)
    return rgb, np.where(panel, 0.35, 0.6), 0.65, 0.04, 0.05


def door(name, kind, seed):
    for half, top in (("_bottom", False), ("_top", True)):
        l7.save_pbr(name + half, *door_face(seed + top, kind, top))
    for half in ("bottom", "top"):
        for side in ("left", "right"):
            for op in ("", "_open"):
                dump(MODELS / f"{name}_{half}_{side}{op}.json", {"parent": f"minecraft:block/door_{half}_{side}{op}",
                     "textures": {"bottom": tex(name + "_bottom"), "top": tex(name + "_top")}})
    closed = {"east": 0, "south": 90, "west": 180, "north": 270}
    open_l = {"east": 90, "south": 180, "west": 270, "north": 0}
    open_r = {"east": 270, "south": 0, "west": 90, "north": 180}
    variants = {}
    for facing in closed:
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for op in ("false", "true"):
                    mv = {"model": tex(f"{name}_{part}_{hinge}{'_open' if op == 'true' else ''}")}
                    rot = (open_l if hinge == "left" else open_r)[facing] if op == "true" else closed[facing]
                    if rot:
                        mv["y"] = rot
                    variants[f"facing={facing},half={half},hinge={hinge},open={op}"] = mv
    dump(STATES / f"{name}.json", {"variants": variants})
    dump(MODELS / f"{name}_item.json", {"parent": "minecraft:item/generated", "textures": {"layer0": tex(name + "_bottom")}})
    item(name, tex(name + "_item"))
    table = l9.LOOT / f"{name}.json"
    if not table.exists():
        dump(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item",
             "name": f"noclip_backrooms:{name}"}], "conditions": [{"condition": "minecraft:survives_explosion"},
             {"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}",
              "properties": {"half": "lower"}}]}], "random_sequence": f"noclip_backrooms:blocks/{name}"})


def barns():
    cube("l10_barn_planks", [("", vertical_boards(2301, (148, 52, 40), (104, 36, 28))),
                             ("_v1", vertical_boards(v(2301, 1), (148, 52, 40), (104, 36, 28))),
                             ("_3", vertical_boards(v(2301, 2), (148, 52, 40), (104, 36, 28), dirt=l7.streaks(2305)))])
    cube("l10_sooty_planks", [("", l9.charred_boards(2311)), ("_v1", l9.charred_boards(v(2311, 1)))])
    old = cube("l10_old_planks", [("", vertical_boards(2321, (120, 112, 98), (82, 76, 66), flake=-1)),
                                  ("_v1", vertical_boards(v(2321, 1), (120, 112, 98), (82, 76, 66), flake=-1))])
    slab("l10_old_plank_slab", old[0])
    fb = cube("l10_floorboards", [("", floorboards(2331)), ("_v1", floorboards(v(2331, 1)))])
    stairs("l10_floorboard_stairs", fb[0])
    cube("l10_stained_step", [("", floorboards(2341, big_stain(2343)))])
    old_paint = h.PAINT
    h.PAINT = (206, 202, 190)
    try:
        cube("l10_siding", [("", h.boards(2351)), ("_v1", h.boards(v(2351, 1))), ("_3", h.boards(v(2351, 2), l7.streaks(2355)))])
    finally:
        h.PAINT = old_paint
    cube("l10_wallpaper", [("", floral_paper(2361)), ("_v1", floral_paper(v(2361, 1))), ("_1", floral_paper(v(2361, 2), l7.stain(2365)))])
    l7.save_pbr("l10_timber_side", *hewn(2371))
    l7.save_pbr("l10_timber_end", *l9.rings(2373, (120, 92, 62), (80, 60, 40)))
    pillar("l10_timber", "l10_timber_side", "l10_timber_end")
    sh = cube("l10_barn_shingles", [("", h.shingles(2381)), ("_v1", h.shingles(v(2381, 1)))])
    stairs("l10_barn_shingle_stairs", sh[0])
    slab("l10_barn_shingle_slab", sh[0])
    tin = cube("l10_tin_roof", [("", corrugated(2391)), ("_v1", corrugated(v(2391, 1))), ("_3", corrugated(v(2391, 2), l7.streaks(2395)))])
    stairs("l10_tin_roof_stairs", tin[0])
    slab("l10_tin_roof_slab", tin[0])
    l7.save_pbr_rgba("l10_window", *window_pane(2401))
    small("l10_window")
    pane("l10_window", "l10_window")
    door("l10_shed_door", "shed", 2411)
    door("l10_farmhouse_door", "house", 2421)
    door("l10_quiet_door", "quiet", 2431)


# ------------------------------------------------------------------ what is kept in them (三.2–三.4)

def hay_side(seed):
    """A bale's side: packed straw with two twine bands."""
    rgb, hh, sm, f0, por = straw(seed)
    band = (np.abs(X - 36) < 2.5) | (np.abs(X - 92) < 2.5)
    rgb = np.where(band[..., None], np.array((110, 92, 60), np.float32), rgb * 0.95)
    return rgb, np.where(band, 0.4, np.asarray(hh)), sm, f0, por


def sheaf_side(seed):
    """A wheat sheaf's side: straight stalks bound at the waist."""
    g = pfbm(S, seed, 3)
    stem = np.sin(X * 1.9 + pfbm(S, seed + 1, 2) * 3) * 0.5 + 0.5
    rgb = l7.tint((208, 176, 96), (150, 122, 64), stem * 0.6 + g * 0.3)
    band = np.abs(Y - 72) < 6
    rgb = np.where(band[..., None], np.array((120, 100, 64), np.float32), rgb)
    return rgb, 0.4 + stem * 0.4, 0.2, 0.04, 0.5


def sheaf_top(seed):
    """From above: a crowd of wheat heads."""
    rng = np.random.default_rng(seed)
    rgb = l7.tint((160, 130, 70), (120, 96, 52), pfbm(S, seed, 3))
    hh = np.full((S, S), 0.3, np.float32)
    for _ in range(90):
        cx, cy, a = rng.uniform(0, S), rng.uniform(0, S), rng.uniform(0, np.pi)
        px, py = (X - cx + S / 2) % S - S / 2, (Y - cy + S / 2) % S - S / 2
        u, w = px * np.cos(a) + py * np.sin(a), -px * np.sin(a) + py * np.cos(a)
        grain = (u / 9.0) ** 2 + (w / 3.2) ** 2 < 1
        rgb = np.where(grain[..., None], np.array((226, 192, 104), np.float32) * rng.uniform(0.8, 1.05), rgb)
        hh = np.where(grain, 0.8, hh)
    return rgb, hh, 0.2, 0.04, 0.5


def lumber_end(seed):
    """Stacked board ends: a grid of sawn ends with dark gaps."""
    cell = ((X % 32) < 30) & ((Y % 16) < 14)
    rings = np.sin(np.hypot((X % 32) - 15, (Y % 16) - 30) * 0.9) * 0.5 + 0.5
    rgb = np.where(cell[..., None], l7.tint((178, 150, 108), (138, 110, 76), rings), 26.0)
    return rgb, np.where(cell, 0.7, 0.0), 0.2, 0.04, 0.4


def tin_paint(seed, base, low, rust_at=0.6):
    """Painted sheet metal for the props (crate fittings, milk can, stove), chipped and rusting."""
    g = l7.photo("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 3)
    rust = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - rust_at) * 4.0, 0, 1)
    rgb = l7.tint(base, low, n * 0.7) * (1.0 + g[..., None] * 0.4)
    rgb = rgb + (np.array((110, 66, 38), np.float32) - rgb) * rust[..., None] * 0.8
    return rgb, 0.5 + g * 0.5, 0.45 - rust * 0.3, 0.9, 0.05


def meg_crate(seed, side=True):
    """An olive M.E.G. supply crate: slatted, a stencilled triangle-and-bar mark, the date chalked out."""
    rgb, hh, sm, f0, por = vertical_boards(seed, (92, 100, 64), (64, 72, 46), flake=0.72)
    if side:
        tri = (Y > 40) & (Y < 88) & (np.abs(X - 64) < (Y - 40) * 0.55) & ~((Y > 50) & (Y < 82) & (np.abs(X - 64) < (Y - 50) * 0.4))
        bar = (Y > 96) & (Y < 104) & (np.abs(X - 64) < 30)
        mark = tri | bar
        rgb = np.where(mark[..., None], np.array((222, 218, 196), np.float32) * (0.85 + pfbm(S, seed + 5, 3)[..., None] * 0.2), rgb)
    return rgb, hh, sm, f0, por


def notice(seed):
    """M.E.G.'s notice: a sheet of paper pinned to a board, a printed heading, lines of type, a drawn barn."""
    rgb, hh, sm, f0, por = weathered_wood(seed, (118, 96, 70), (80, 64, 46), across=True)
    paper = (X > 18) & (X < 110) & (Y > 10) & (Y < 118)
    sheet = l7.tint((222, 214, 190), (188, 178, 152), pfbm(S, seed + 1, 3))
    rgb = np.where(paper[..., None], sheet, rgb)
    head = paper & (Y > 18) & (Y < 30) & (X > 28) & (X < 100) & ((X % 6) < 4)
    lines = paper & (Y > 40) & (Y < 104) & ((Y % 8) < 2) & (X > 26) & (X < 102 - (Y % 24))
    pin = (np.hypot(X - 64, Y - 14) < 3)
    rgb = np.where(head[..., None], 40.0, rgb)
    rgb = np.where(lines[..., None], 90.0, rgb)
    rgb = np.where(pin[..., None], np.array((170, 40, 36), np.float32), rgb)
    return rgb, np.where(paper, 0.6, np.asarray(hh)), np.where(paper, 0.1, sm), f0, por


def tool_board(seed):
    """A tool rack: pegboard planks with a hay fork, a scythe and a rake hung on it (as painted outlines)."""
    rgb, hh, sm, f0, por = weathered_wood(seed, (126, 104, 78), (90, 72, 52), across=True)
    handle = ((np.abs(X - 30) < 2) & (Y > 18) & (Y < 120)) | ((np.abs(X - 98) < 2) & (Y > 26) & (Y < 120))
    fork = (Y > 10) & (Y < 34) & ((np.abs(X - 22) < 1.5) | (np.abs(X - 30) < 1.5) | (np.abs(X - 38) < 1.5)) | ((np.abs(Y - 34) < 2) & (np.abs(X - 30) < 10))
    blade = (np.abs(np.hypot(X - 84, Y - 52) - 22) < 3) & (Y < 52) & (X < 100)
    rake = (np.abs(Y - 26) < 2) & (np.abs(X - 98) < 12) | ((Y > 26) & (Y < 34) & ((X - 86) % 6 < 1.5) & (np.abs(X - 98) < 12))
    metal = fork | blade | rake
    rgb = np.where(handle[..., None], np.array((150, 120, 84), np.float32), rgb)
    rgb = np.where(metal[..., None], np.array((86, 80, 76), np.float32), rgb)
    return rgb, np.where(handle | metal, 0.9, np.asarray(hh)), np.where(metal, 0.5, sm), np.where(metal, 0.9, f0), por


def glass(seed, lit):
    n = pfbm(S, seed, 3)
    if lit:
        rgb = l7.tint((255, 214, 140), (236, 168, 80), n)
        return rgb, n * 0.2 + 0.4, 0.9, 0.04, 0.0, 1.0
    return l7.tint((92, 88, 74), (56, 52, 44), n), n * 0.2 + 0.4, 0.85, 0.04, 0.0, 0.0


def search_states(name, closed, opened):
    facing_states(name, {"false": closed, "true": opened}, extra="searched")
    item(name, tex(closed))
    self_drop(name)


def stock():
    textures("l10_hay_side", [("", hay_side(2501))])
    textures("l10_hay_end", [("", straw(2503))])
    pillar("l10_hay_bale", "l10_hay_side", "l10_hay_end")
    l7.save_pbr_rgba("l10_loose_hay", *straw(2505, True))
    dump(MODELS / "l10_loose_hay.json", {"parent": "minecraft:block/carpet", "render_type": "minecraft:cutout",
                                         "textures": {"wool": tex("l10_loose_hay"), "particle": tex("l10_hay_end")}})
    dump(STATES / "l10_loose_hay.json", {"variants": {"": [{"model": tex("l10_loose_hay"), "y": y} for y in (0, 90, 180, 270)]}})
    item("l10_loose_hay")
    self_drop("l10_loose_hay")
    textures("l10_sheaf_side", [("", sheaf_side(2511))])
    textures("l10_sheaf_top", [("", sheaf_top(2513))])
    dump(MODELS / "l10_wheat_sheaf.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "side": tex("l10_sheaf_side"), "top": tex("l10_sheaf_top"), "bottom": tex("l10_sheaf_top")}})
    dump(STATES / "l10_wheat_sheaf.json", {"variants": {"": {"model": tex("l10_wheat_sheaf")}}})
    item("l10_wheat_sheaf")
    self_drop("l10_wheat_sheaf")
    textures("l10_lumber_side", [("", weathered_wood(2521, (168, 140, 100), (128, 102, 70), across=True))])
    textures("l10_lumber_end", [("", lumber_end(2523))])
    pillar("l10_lumber_pile", "l10_lumber_side", "l10_lumber_end")

    # 64 px prop materials
    prop("l10_stave", weathered_wood(2531, (124, 96, 64), (84, 62, 40)))
    prop("l10_hoop", tin_paint(2533, (70, 66, 62), (46, 42, 40), 0.45))
    nails = l7.tint((60, 52, 44), (30, 26, 22), pfbm(S, 2535, 3))
    rng = np.random.default_rng(2535)
    for _ in range(60):
        cx, cy, a = rng.uniform(0, S), rng.uniform(0, S), rng.uniform(0, np.pi)
        u = (X - cx) * np.cos(a) + (Y - cy) * np.sin(a)
        w = -(X - cx) * np.sin(a) + (Y - cy) * np.cos(a)
        nail = (np.abs(w) < 1.3) & (np.abs(u) < 12)
        nails = np.where(nail[..., None], np.array((120, 72, 44), np.float32) * rng.uniform(0.7, 1.1), nails)
    prop("l10_nails", (nails, np.full((S, S), 0.5, np.float32), 0.4, 0.6, 0.1))
    t = {"stave": tex("l10_stave"), "hoop": tex("l10_hoop"), "nails": tex("l10_nails"), "particle": tex("l10_stave")}
    keg = [box([2, 0, 2], [14, 14, 14], "#stave", faces=("north", "south", "east", "west", "down")),
           box([1.8, 2, 1.8], [14.2, 3, 14.2], "#hoop", faces=("north", "south", "east", "west")),
           box([1.8, 11, 1.8], [14.2, 12, 14.2], "#hoop", faces=("north", "south", "east", "west"))]
    model("l10_nail_keg", t, keg + [box([2, 13.5, 2], [14, 14, 14], "#stave", faces=("up",))])
    model("l10_nail_keg_open", t, keg + [box([2.5, 12, 2.5], [13.5, 12.5, 13.5], "#nails", faces=("up",)),
                                        box([10, 0, -1], [17, 1, 7], "#stave")])
    search_states("l10_nail_keg", "l10_nail_keg", "l10_nail_keg_open")

    prop("l10_crate_side", meg_crate(2541))
    prop("l10_crate_plain", meg_crate(2543, False))
    t = {"side": tex("l10_crate_side"), "plain": tex("l10_crate_plain"), "particle": tex("l10_crate_side")}
    crate = [box([1, 0, 2], [15, 11, 14], "#side", faces=("north", "south")),
             box([1, 0, 2], [15, 11, 14], "#plain", faces=("east", "west", "down"))]
    model("l10_meg_crate", t, crate + [box([0.5, 11, 1.5], [15.5, 12, 14.5], "#plain")])
    model("l10_meg_crate_open", t, crate + [box([1.5, 10.5, 2.5], [14.5, 11, 13.5], "#plain", faces=("up",)),
                                           box([0.5, 11, 12], [15.5, 18, 13], "#plain")])
    search_states("l10_meg_crate", "l10_meg_crate", "l10_meg_crate_open")

    for suffix, opened in (("", False), ("_open", True)):
        fields = list(l9.cupboard_front(2551, opened))
        fields[0] = fields[0] * np.array((0.92, 0.88, 0.8), np.float32)
        prop("l10_cupboard_front" + suffix, tuple(fields))
    t0 = {"side": tex("l10_stave"), "particle": tex("l10_stave")}
    for suffix in ("", "_open"):
        model("l10_cupboard" + suffix, dict(t0, front=tex("l10_cupboard_front" + suffix)), [
            box([0, 0, 3], [16, 16, 16], "#side", faces=("south", "east", "west", "up", "down")),
            box([0, 0, 3], [16, 16, 16], "#front", faces=("north",))])
    search_states("l10_cupboard", "l10_cupboard", "l10_cupboard_open")

    # the hand cart: a plank bed on two spoked wheels, handles out the front
    t = {"wood": tex("l10_stave"), "iron": tex("l10_hoop"), "particle": tex("l10_stave")}
    model("l10_cart", t, [
        box([2, 5, 2], [14, 6, 15], "#wood"),
        box([2, 6, 2], [3, 11, 15], "#wood"), box([13, 6, 2], [14, 11, 15], "#wood"), box([2, 6, 14], [14, 11, 15], "#wood"),
        box([0.5, 0, 6], [2, 9, 11], "#iron"), box([14, 0, 6], [15.5, 9, 11], "#iron"),
        box([2, 3, 8], [14, 4, 9], "#iron"),
        box([3, 6, -1], [4, 7, 2], "#wood"), box([12, 6, -1], [13, 7, 2], "#wood")])
    facing_states("l10_cart", "l10_cart")
    item("l10_cart")
    self_drop("l10_cart")

    prop("l10_can", tin_paint(2561, (176, 178, 174), (130, 132, 128), 0.7))
    t = {"can": tex("l10_can"), "particle": tex("l10_can")}
    model("l10_milk_can", t, [box([3.5, 0, 3.5], [12.5, 9, 12.5], "#can"), box([5, 9, 5], [11, 12, 11], "#can"),
                              box([4.5, 12, 4.5], [11.5, 14, 11.5], "#can"), box([3, 7, 7], [3.5, 9, 9], "#can"),
                              box([12.5, 7, 7], [13, 9, 9], "#can")])
    facing_states("l10_milk_can", "l10_milk_can")
    item("l10_milk_can")
    self_drop("l10_milk_can")

    prop("l10_sack", burlap(2571))
    t = {"sack": tex("l10_sack"), "particle": tex("l10_sack")}
    model("l10_feed_sack", t, [box([2, 0, 3], [14, 7, 13], "#sack"), box([3, 7, 4], [13, 9, 12], "#sack"),
                               box([6, 9, 6], [10, 10, 10], "#sack")])
    facing_states("l10_feed_sack", "l10_feed_sack")
    item("l10_feed_sack")
    self_drop("l10_feed_sack")

    prop("l10_tool_board", tool_board(2581))
    model("l10_tool_rack", {"board": tex("l10_tool_board"), "edge": tex("l10_stave"), "particle": tex("l10_tool_board")}, [
        box([0, 0, 14], [16, 16, 16], "#board", faces=("north",)),
        box([0, 0, 14], [16, 16, 16], "#edge", faces=("south", "east", "west", "up", "down"))])
    facing_states("l10_tool_rack", "l10_tool_rack")
    item("l10_tool_rack")
    self_drop("l10_tool_rack")

    t = {"wood": tex("l10_stave"), "particle": tex("l10_stave")}
    model("l10_trough", t, [box([0, 0, 3], [16, 1, 13], "#wood"), box([0, 1, 3], [16, 8, 4], "#wood"),
                            box([0, 1, 12], [16, 8, 13], "#wood"), box([0, 1, 4], [1, 8, 12], "#wood"),
                            box([15, 1, 4], [16, 8, 12], "#wood")])
    facing_states("l10_trough", "l10_trough")
    item("l10_trough")
    self_drop("l10_trough")

    prop("l10_tabletop", floorboards(2591))
    t = {"top": tex("l10_tabletop"), "leg": tex("l10_stave"), "particle": tex("l10_tabletop")}
    model("l10_table", t, [box([0, 12, 0], [16, 14, 16], "#top")] + [
        box([x, 0, z], [x + 2, 12, z + 2], "#leg") for x in (1, 13) for z in (1, 13)])
    facing_states("l10_table", "l10_table")
    item("l10_table")
    self_drop("l10_table")

    canvas = list(burlap(2601))
    canvas[0] = canvas[0] * np.array((0.55, 0.66, 0.46), np.float32)  # olive army canvas
    prop("l10_canvas", tuple(canvas))
    dump(MODELS / "l10_bedroll.json", {"parent": "minecraft:block/carpet", "textures": {"wool": tex("l10_canvas"),
                                                                                         "particle": tex("l10_canvas")}})
    dump(STATES / "l10_bedroll.json", {"variants": {"": {"model": tex("l10_bedroll")}}})
    item("l10_bedroll")
    self_drop("l10_bedroll")

    prop("l10_notice", notice(2611))
    model("l10_notice_board", {"board": tex("l10_notice"), "edge": tex("l10_stave"), "particle": tex("l10_notice")}, [
        box([0, 2, 14], [16, 14, 16], "#board", faces=("north",)),
        box([0, 2, 14], [16, 14, 16], "#edge", faces=("south", "east", "west", "up", "down"))])
    facing_states("l10_notice_board", "l10_notice_board")
    item("l10_notice_board")
    self_drop("l10_notice_board")

    prop("l10_soot_iron", tin_paint(2621, (44, 42, 40), (22, 21, 20), 0.55))
    t = {"iron": tex("l10_soot_iron"), "particle": tex("l10_soot_iron")}
    model("l10_burnt_pot", t, [box([3, 0, 3], [13, 6, 13], "#iron"), box([2.5, 6, 2.5], [13.5, 7, 13.5], "#iron"),
                               box([13, 5, 7], [16, 6, 9], "#iron")])
    facing_states("l10_burnt_pot", "l10_burnt_pot")
    item("l10_burnt_pot")
    self_drop("l10_burnt_pot")
    t = {"tin": tex("l10_hoop"), "particle": tex("l10_hoop")}
    model("l10_dog_bowl", t, [box([4, 0, 4], [12, 1, 12], "#tin"), box([4, 1, 4], [12, 3, 5], "#tin"), box([4, 1, 11], [12, 3, 12], "#tin"),
                              box([4, 1, 5], [5, 3, 11], "#tin"), box([11, 1, 5], [12, 3, 11], "#tin")])
    facing_states("l10_dog_bowl", "l10_dog_bowl")
    item("l10_dog_bowl")
    self_drop("l10_dog_bowl")

    # the cook stove, standing or knocked over on its back (tipped: x 90)
    t = {"iron": tex("l10_soot_iron"), "particle": tex("l10_soot_iron")}
    model("l10_stove", t, [box([1, 3, 2], [15, 13, 14], "#iron"), box([0.5, 13, 1.5], [15.5, 14, 14.5], "#iron"),
                           box([2, 0, 3], [3, 3, 4], "#iron"), box([13, 0, 3], [14, 3, 4], "#iron"),
                           box([2, 0, 12], [3, 3, 13], "#iron"), box([13, 0, 12], [14, 3, 13], "#iron"),
                           box([10, 14, 10], [13, 16, 13], "#iron"), box([4, 5, 1.5], [12, 10, 2], "#iron")])
    facing_states("l10_stove", {"false": "l10_stove", "true": "l10_stove"}, extra="tipped", x={"true": 90})
    item("l10_stove")
    self_drop("l10_stove")

    # the oil lamp: lit, dead, or fallen on the boards
    l7.save_pbr("l10_lamp_glass", *glass(2631, True))
    l7.save_pbr("l10_lamp_glass_off", *glass(2633, False))
    small("l10_lamp_glass")
    small("l10_lamp_glass_off")
    for suffix, g, em in (("", "l10_lamp_glass", 12), ("_dead", "l10_lamp_glass_off", 0)):
        t = {"iron": tex("l10_hoop"), "glass": tex(g), "particle": tex("l10_hoop")}
        model("l10_oil_lamp" + suffix, t, [
            box([7.5, 13, 7.5], [8.5, 16, 8.5], "#iron"),                 # hook
            box([5.5, 11, 5.5], [10.5, 13, 10.5], "#iron"),               # cap
            box([6, 5, 6], [10, 11, 10], "#glass", em),                   # chimney
            box([5, 2, 5], [11, 5, 11], "#iron")])                        # fount
    t = {"iron": tex("l10_hoop"), "glass": tex("l10_lamp_glass_off"), "particle": tex("l10_hoop")}
    model("l10_oil_lamp_fallen", t, [box([2, 0, 5], [8, 6, 11], "#iron"), box([8, 0.5, 6], [14, 4.5, 10], "#glass"),
                                     box([12, 0, 3], [15, 0.5, 13], "#glass")])
    dump(STATES / "l10_oil_lamp.json", {"variants": {"mode=lit": {"model": tex("l10_oil_lamp")},
                                                     "mode=dead": {"model": tex("l10_oil_lamp_dead")},
                                                     "mode=fallen": {"model": tex("l10_oil_lamp_fallen")}}})
    item("l10_oil_lamp", tex("l10_oil_lamp_dead"))
    self_drop("l10_oil_lamp")

    prop("l10_lamp_case", tin_paint(2641, (196, 160, 40), (150, 120, 30), 0.8))
    t = {"case": tex("l10_lamp_case"), "glass": tex("l10_lamp_glass"), "particle": tex("l10_lamp_case")}
    model("l10_work_lamp", t, [box([4, 0, 4], [12, 6, 12], "#case"), box([5, 6, 4.5], [11, 10, 5.5], "#case"),
                               box([5.5, 6.5, 4], [10.5, 9.5, 4.5], "#glass", 15, faces=("north",)),
                               box([7, 6, 9], [9, 10, 10], "#case"), box([7, 10, 5], [9, 11, 10], "#case")])
    facing_states("l10_work_lamp", "l10_work_lamp")
    item("l10_work_lamp")
    self_drop("l10_work_lamp")


# ------------------------------------------------------------------ items

def items():
    """The wheat bundle (四.4): a hand's worth of ears tied with twine."""
    rgba, hh, sm, f0, por = stalks(2701, 14, 120, 10, True, (212, 178, 92), (150, 128, 70), (226, 190, 102))
    band = (np.abs(Y - 84) < 5) & (rgba[..., 3] > 0)
    rgba[..., :3] = np.where(band[..., None], np.array((120, 96, 60), np.float32), rgba[..., :3])
    l7.save_pbr_rgba("l10_wheat_bundle_item", rgba, hh, sm, f0, por)
    small("l10_wheat_bundle_item")
    dump(MODELS / "l10_wheat_bundle_item.json", {"parent": "minecraft:item/generated",
                                                 "textures": {"layer0": tex("l10_wheat_bundle_item")}})
    item("l10_wheat_bundle", tex("l10_wheat_bundle_item"))


def worm():
    """The field worm's 32x32 entity skin (FieldWormModel: ring i at v = 4i, the mouth at u 16): pale flesh, creased rings."""
    rng = np.random.default_rng(10)
    img = np.zeros((32, 32, 4), np.uint8)
    base = np.array([196, 160, 150], float)
    for y in range(32):
        for x in range(32):
            c = base * (0.9 + 0.12 * rng.random())
            if y < 5:
                c = c * 0.72 + np.array([30, 10, 10])  # the darker head ring
            if x % 3 == 0:
                c = c * 0.85  # ring creases
            if (x + y) % 7 == 0:
                c = c * 0.92
            img[y, x, :3] = np.clip(c, 0, 255)
            img[y, x, 3] = 255
    for y in range(4):
        for x in range(16, 24):
            img[y, x, :3] = [60, 30, 32] if (x + y) % 2 else [210, 200, 180]  # mouth, tiny teeth
    from PIL import Image
    Image.fromarray(img).save(ASSETS / "textures/entity/field_worm.png")


def rag():
    """The canola patch's post: weathered wood with a yellow rag knotted round its top, two tails blowing off it
    (docs 七.2; Wikidot: the yellow there is not wheat). Tails point north in the model; the blockstate turns them."""
    rgb, hh, sm, f0, por = burlap(2701)
    yellow = rgb * np.array((1.25, 1.05, 0.30), np.float32)
    fade = (np.sin(X * 0.05 + 1.3) * np.sin(Y * 0.07)) * 0.5 + 0.5  # sun-bleached patches
    yellow = yellow * (0.85 + fade[..., None] * 0.25)
    prop("l10_yellow_rag", (yellow, hh, sm, f0, por))
    t = {"post": tex("l10_post_wood"), "rag": tex("l10_yellow_rag"), "particle": tex("l10_yellow_rag")}
    model("l10_rag_post", t, [
        box([6, 0, 6], [10, 16, 10], "#post"),
        box([5.5, 11, 5.5], [10.5, 14, 10.5], "#rag"),
        box([6.6, 8, 2.2], [7.4, 13.5, 5.5], "#rag"),
        box([8.6, 6.5, 3.2], [9.4, 12.5, 5.5], "#rag")])
    facing_states("l10_rag_post", "l10_rag_post")


def flat_cutouts():
    """See-through textures get a flat labPBR height: shader parallax (POM) on a cutout plant or carpet carves it into
    dark slats (seen with Complementary, 2026-12-12). Leaves keep a shallow relief (alpha >= 102), like Level 9's."""
    from PIL import Image
    real = l7.TEX_REAL
    for base in sorted(real.glob("l10_*.png")):
        if base.stem.endswith(("_n", "_s")):
            continue
        n = base.with_name(base.stem + "_n.png")
        if not n.exists() or "leaves" in base.stem:
            continue
        if np.asarray(Image.open(base).convert("RGBA"))[..., 3].min() == 255:
            continue
        img = np.array(Image.open(n).convert("RGBA"))
        img[..., 3] = 255
        img[..., :2] = 128  # and a flat normal: the plant's own shape is its relief
        img[..., 2] = 255
        Image.fromarray(img, "RGBA").save(n)
        print("flat", n.name)


PARTS = {"ground": ground, "plants": plants, "hedges": hedges, "barns": barns, "stock": stock, "items": items, "worm": worm,
         "flat": flat_cutouts, "rag": rag}


# Registered without an item (road furniture, the quiet door, tracks in the mud): no item model, nothing dropped.
NO_ITEM = ("l10_rag_post", "l10_waymark_post", "l10_pole", "l10_pole_top", "l10_quiet_door", "l10_paw_prints")


def main(argv):
    for name in argv or PARTS:
        PARTS[name]()
        print("made", name)
    if argv and "flat" not in argv:
        flat_cutouts()  # remade textures would lose it
    for name in NO_ITEM:
        for p in (ITEMS / f"{name}.json", l9.LOOT / f"{name}.json"):
            p.unlink(missing_ok=True)


if __name__ == "__main__":
    main(sys.argv[1:])
