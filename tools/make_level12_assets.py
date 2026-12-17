"""Level 12 ("Matrix", docs/5-樓層/019-Level12-矩陣.md 二.3) textures, models and blockstates.

Rerunnable and deterministic; touches only l12_ files. Photo grain comes from the cached ambientCG CC0 sets in
tools/.cache/ambientcg. Full-block faces are 128 px, furniture materials 64 px, all with labPBR _n/_s.

Everything in Level 12 is unbreakable and has no item (no drops, nothing for make_level_block_drops.py to sort).
Furniture is drawn facing north (its front toward -z); each piece has a worn twin (worn materials, a part missing)
and three poses: upright, fallen (blockstate x=90) and sunk (the model pushed 7 px into the floor).

Run from repo root:  py -I tools/make_level12_assets.py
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
l9.MODELS = MODELS = ASSETS / "models/block/level12"
l7.TEX_BASE = ASSETS / "textures/block/level12"
l7.TEX_REAL = l7.REAL / "textures/block/level12"
STATES = l9.STATES
S, X, Y = l7.S, l7.X, l7.Y
FACING_Y = l9.FACING_Y
box, dump, small, model, textures = l9.box, l9.dump, l9.small, l9.model, l9.textures


def tex(name):
    return f"noclip_backrooms:block/level12/{name}"


l9.tex = tex


# ------------------------------------------------------------------ the room and the white (二.3)

# labPBR emission of the room's white and the white beyond (二.2: bright, with no lamp to see). Shaders light nothing
# here (no sky, no lamps): without it the room is black and the white goes the shader's sand colour (B06, -Pshaders).
GLOW = 0.4


def paint(seed, base, grain_set="PaintedPlaster017", amp=0.06, scuffs=0, glow=GLOW):
    """Flat white paint: faint brush marks along y, the plaster's grain barely there, a few grey scuffs."""
    g = l7.photo(grain_set, seed)
    brush = pfbm(S, seed + 1, 3, grids=(2, 4, 8)) * 0.6 + pfbm(S, seed + 2, 2, grids=(32, 64)) * 0.4
    streak = np.sin(X * 0.9 + brush * 9.0) * 0.5 + 0.5
    rgb = np.array(base, np.float32) * (1.0 + g[..., None] * amp + (streak[..., None] - 0.5) * amp * 0.35)
    rng = np.random.default_rng(seed)
    for _ in range(scuffs):
        cx, cy, r = rng.uniform(0, S), rng.uniform(0, S), rng.uniform(3, 9)
        d = np.hypot((X - cx + S / 2) % S - S / 2, ((Y - cy + S / 2) % S - S / 2) * 2.2)
        rgb = rgb * (1.0 - np.clip(1.0 - d / r, 0, 1)[..., None] * 0.04)
    return rgb, 0.5 + g * 0.08, 0.32, 0.04, 0.05, glow


def worn_floor(seed):
    """Painted floor, worn duller where feet go: soft grey patches and fine scratches."""
    rgb, hh, sm, f0, por, glow = paint(seed, (236, 235, 230), "Concrete034", 0.07)
    wear = np.clip((pfbm(S, seed + 5, 4, grids=(4, 8, 16, 32)) - 0.52) * 3, 0, 1)
    scratch = np.clip(1.0 - np.abs(pfbm(S, seed + 6, 3, grids=(16, 32, 64)) - 0.5) * 90, 0, 1)
    rgb = rgb * (1.0 - wear[..., None] * 0.06 - scratch[..., None] * 0.05)
    return rgb, hh - wear * 0.05, 0.28 - wear * 0.08, f0, por, glow


def hole(seed):
    """The hole under the desk: a black that light does not seem to reach."""
    n = pfbm(S, seed, 3)
    return np.array((6, 6, 7), np.float32) * (0.8 + n[..., None] * 0.4), np.full((S, S), 0.02), 0.0, 0.02, 0.0


def door_half(seed, top):
    rgb, hh, sm, f0, por = h.door_half(seed, top)
    # repaint the green door white, keep its panels' shading and the knob
    lum = rgb.mean(axis=2, keepdims=True) / 100.0
    brass = (rgb[..., 0] > rgb[..., 2] * 1.6)[..., None]
    rgb = np.where(brass, rgb, np.array((238, 237, 232), np.float32) * np.clip(0.55 + lum * 0.45, 0, 1.05))
    return rgb, hh, 0.35, f0, por, GLOW


def door(name, seed):
    for half, top in (("_bottom", False), ("_top", True)):
        l7.save_pbr(name + half, *door_half(seed + top, top))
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


def plain(name, variants):
    """A full block from its texture variants, no item, no drop."""
    names = textures(name, variants)
    for n in names:
        # no ambient occlusion: the room's corners do not darken, white meets white with only the face shading between
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_all", "ambientocclusion": False, "textures": {"all": tex(n)}})
    dump(STATES / f"{name}.json", {"variants": {"": l9.weighted(names)}})


def room():
    plain("l12_wall", [("", paint(1201, (244, 244, 241), scuffs=2)), ("_2", paint(1203, (243, 243, 240), scuffs=6))])
    plain("l12_floor", [("", worn_floor(1211)), ("_2", worn_floor(1213))])
    # the white beyond the corner: flatter and plainer than the room, so the eye has nothing to hold on to
    plain("l12_ground", [("", paint(1221, (245, 245, 243), "Concrete034", 0.02))])
    plain("l12_hole", [("", hole(1231))])
    door("l12_door", 1241)


# ------------------------------------------------------------------ furniture materials (64 px)

def wood(seed, base, low, worn=False):
    g = l7.photo("Wood051", seed)
    grain = np.sin(Y * 0.11 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    rgb = l7.tint(base, low, grain * 0.7) * (1.0 + g[..., None] * 0.3)
    sm = np.full((S, S), 0.55, np.float32)
    if worn:
        scuff = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - 0.5) * 4, 0, 1)
        scratch = np.clip(1.0 - np.abs(pfbm(S, seed + 3, 3, grids=(16, 32, 64)) - 0.5) * 60, 0, 1)
        rgb = rgb + (np.array((150, 132, 108), np.float32) - rgb) * (scuff * 0.45 + scratch * 0.5)[..., None]
        rgb = rgb * 0.86 + 16  # dust
        sm = sm - scuff * 0.35
    return rgb, 0.5 + g * 0.3, sm, 0.04, 0.2


def painted(seed, base, worn=False):
    rgb, hh, sm, f0, por = wood(seed, (150, 120, 86), (110, 84, 58))
    chips = np.clip((pfbm(S, seed + 4, 4, grids=(16, 32, 64, 128)) - (0.68 if worn else 0.78)) * 10, 0, 1)
    g = l7.photo("PaintedPlaster017", seed + 5)
    coat = np.array(base, np.float32) * (1.0 + g[..., None] * 0.1)
    if worn:
        coat = coat * 0.88 + np.array((10, 8, 0), np.float32)
    rgb = coat + (rgb - coat) * chips[..., None]
    return rgb, 0.6 - chips * 0.2, 0.4 - chips * 0.2, 0.04, 0.15


def shade(seed, worn=False):
    g = l7.photo("Fabric028", seed)
    weave = (np.sin(X * 1.6) * np.sin(Y * 1.6)) * 0.04
    rgb = np.array((226, 210, 172), np.float32) * (1.0 + g[..., None] * 0.15 + weave[..., None])
    stain = np.clip((pfbm(S, seed + 1, 3) - 0.6) * 3, 0, 1)
    rgb = rgb * (1.0 - stain[..., None] * (0.25 if worn else 0.08))
    if worn:
        rip = np.clip(1.0 - np.abs(pfbm(S, seed + 2, 3, grids=(4, 8, 16)) - 0.5) * 40, 0, 1) > 0.5
        rgb = np.where(rip[..., None], np.array((40, 34, 26), np.float32), rgb)
    return rgb, 0.5 + g * 0.2, 0.15, 0.04, 0.4


def brass(seed, worn=False):
    g = l7.photo("Metal032", seed)
    tarnish = np.clip(pfbm(S, seed + 1, 4) * (1.6 if worn else 1.0) - 0.3, 0, 1)
    rgb = l7.tint((176, 144, 82), (82, 84, 60), tarnish) * (1.0 + g[..., None] * 0.2)
    return rgb, 0.5 + g * 0.2, 0.6 - tarnish * 0.4, 0.92, 0.0


def glass(seed, base, worn=False, sheen=0.9):
    """The mirror's milky glass (it shows nothing) or the dead TV screen; worn: a crack star."""
    n = pfbm(S, seed, 4)
    rgb = np.array(base, np.float32) * (0.92 + n[..., None] * 0.16)
    spot = np.clip((pfbm(S, seed + 1, 4, grids=(8, 16, 32, 64)) - 0.62) * 6, 0, 1)
    rgb = rgb * (1.0 - spot[..., None] * 0.25)
    if worn:
        ang = np.arctan2(Y - 44, X - 80)
        rays = np.abs(np.sin(ang * 5 + pfbm(S, seed + 2, 2) * 2)) < 0.05
        ring = np.abs(np.hypot(X - 80, Y - 44) - 18) < 1.0
        crack = rays | ring
        rgb = np.where(crack[..., None], rgb * 0.45 + 120, rgb)
    return rgb, np.full((S, S), 0.5), sheen, 0.04, 0.0


def fabric(seed, worn=False):
    g = l7.photo("Fabric030", seed)
    rgb = l7.tint((112, 122, 98), (82, 90, 72), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.2)
    if worn:
        rgb = rgb * 0.82 + 22
        tear = np.clip(1.0 - np.abs(pfbm(S, seed + 2, 3, grids=(4, 8, 16)) - 0.5) * 30, 0, 1) > 0.5
        rgb = np.where(tear[..., None], np.array((196, 178, 140), np.float32), rgb)
    return rgb, 0.5 + g * 0.3, 0.1, 0.04, 0.5


MATERIALS = {
    "wood": lambda w: wood(1301, (92, 62, 40), (56, 36, 22), w),
    "paint": lambda w: painted(1311, (214, 204, 182), w),
    "shade": lambda w: shade(1321, w),
    "brass": lambda w: brass(1331, w),
    "mirror": lambda w: glass(1341, (172, 178, 180), w),
    "case": lambda w: wood(1351, (86, 66, 48), (60, 44, 30), w),
    "screen": lambda w: glass(1361, (38, 42, 40), w, 0.8),
    "fabric": lambda w: fabric(1371, w),
    "desk": lambda w: wood(1381, (160, 128, 90), (124, 96, 64), w),
}


def materials():
    for name, make in MATERIALS.items():
        for worn in (False, True):
            n = f"l12_{name}" + ("_worn" if worn else "")
            l7.save_pbr(n, *make(worn))
            small(n)


# ------------------------------------------------------------------ furniture (二.3); boxes in px, front toward -z
# Each part: (from, to, material, kept_when_worn). The Java side (Level12Blocks.Kind) lists the same ids in order.

def legs(x0, z0, x1, z1, top, t, mat="wood", keep=(True, True, True, True)):
    return [([x, 0, z], [x + t, top, z + t], mat, k) for (x, z), k in zip(((x0, z0), (x1 - t, z0), (x0, z1 - t), (x1 - t, z1 - t)), keep)]


def chair(mat, back_top, seat=None):
    parts = legs(2, 2, 14, 14, 7, 2, mat, keep=(False, True, True, True))
    parts += [([2, 7, 2], [14, 9, 14], mat, True),
              ([2, 9, 12.5], [4, back_top, 14.5], mat, True), ([12, 9, 12.5], [14, back_top, 14.5], mat, True)]
    if seat:
        parts += [([2.5, 9, 2.5], [13.5, 10, 12.5], seat, True), ([4, 12, 13], [12, back_top - 1, 14], seat, False)]
    else:
        parts += [([4, back_top - 6, 13], [12, back_top - 1, 14], mat, False), ([4, back_top - 11, 13], [12, back_top - 9, 14], mat, True)]
    return parts


def drawers(x0, x1, z, rows, mat, knob="brass", missing=1):
    """Drawer fronts with a knob each, from the bottom up: rows = [(y0, y1)]. Worn: drawer `missing` pulled half out."""
    out = []
    for i, (y0, y1) in enumerate(rows):
        mid = (x0 + x1) / 2
        out.append(([x0 + 0.5, y0, z - 0.5], [x1 - 0.5, y1, z], mat, i != missing))
        out.append(([mid - 0.5, (y0 + y1) / 2 - 0.5, z - 1], [mid + 0.5, (y0 + y1) / 2 + 0.5, z - 0.5], knob, i != missing))
        if i == missing:
            out.append(([x0 + 0.5, y0, z - 6], [x1 - 0.5, y1, z - 0.5], mat, None))  # only on the worn piece
    return out


FURNITURE = {
    "desk": [([0, 13, 0], [16, 16, 16], "desk", True)] + legs(1, 1, 15, 15, 13, 2, "desk")
            + [([1, 10, 1], [15, 13, 2], "desk", True), ([1, 10, 14], [15, 13, 15], "desk", True)],
    "room_chair": chair("desk", 21),
    "wood_chair": chair("wood", 21),
    "dining_chair": chair("wood", 25, seat="fabric"),
    "square_table": [([0, 13, 0], [16, 15, 16], "wood", True)] + legs(1, 1, 15, 15, 13, 1.5, keep=(True, False, True, True)),
    "side_table": [([3, 11, 3], [13, 12, 13], "wood", True), ([7, 1, 7], [9, 11, 9], "wood", True), ([4, 0, 4], [12, 1, 12], "wood", True)],
    "chest_of_drawers": [([1, 0, 3], [15, 14, 16], "paint", True), ([0.5, 14, 2.5], [15.5, 15, 16], "paint", True)]
                        + drawers(1, 15, 3, [(1, 4.5), (5, 8.5), (9, 12.5)], "paint"),
    "tall_drawers": [([2, 0, 3], [14, 26, 15], "wood", True), ([1.5, 26, 2.5], [14.5, 27, 15.5], "wood", True)]
                    + drawers(2, 14, 3, [(1, 5.5), (6, 10.5), (11, 15.5), (16, 20.5), (21, 25.5)], "wood", missing=2),
    "nightstand": [([3, 2, 4], [13, 10, 14], "paint", True)] + legs(3, 4, 13, 14, 2, 1.5, "paint")
                  + drawers(3, 13, 4, [(6, 9.5)], "paint", missing=0) + [([3, 2.5, 3.6], [13, 5.5, 4], "paint", True)],
    "floor_lamp": [([5, 0, 5], [11, 1, 11], "brass", True), ([7.5, 1, 7.5], [8.5, 22, 8.5], "brass", True),
                   ([4, 22, 4], [12, 28, 12], "shade", True)],
    "table_lamp": [([6, 0, 6], [10, 1, 10], "brass", True), ([7, 1, 7], [9, 7, 9], "brass", True),
                   ([5, 7, 5], [11, 12, 11], "shade", False), ([2, 0, 9], [8, 5, 15], "shade", None)],
    "coat_rack": [([7, 0, 7], [9, 28, 9], "wood", True), ([3, 0, 7.5], [13, 1, 8.5], "wood", True),
                  ([7.5, 0, 3], [8.5, 1, 13], "wood", True), ([5, 25, 7.5], [11, 26, 8.5], "wood", True),
                  ([7.5, 25, 5], [8.5, 26, 11], "wood", False)],
    "old_tv": [([1, 0, 3], [15, 12, 15], "case", True), ([3, 2, 2.5], [13, 10, 3], "screen", True),
               ([3, 1, 15], [13, 10, 16], "case", True), ([12.5, 10.5, 2.5], [13.5, 11.5, 3], "brass", False)],
    "mirror": [([2, 0, 6], [14, 1, 10], "wood", True), ([2, 1, 7.5], [3, 26, 8.5], "wood", True),
               ([13, 1, 7.5], [14, 26, 8.5], "wood", True), ([3, 4, 7.8], [13, 26, 8.2], "mirror", True),
               ([3, 25, 7.5], [13, 26, 8.5], "wood", True)],
}

SINK = 7


def elements(parts, worn, sunk):
    out = []
    for lo, hi, mat, keep in parts:
        if keep is None and not worn or keep is False and worn:
            continue
        lo, hi = list(lo), list(hi)
        if sunk:
            lo[1] -= SINK
            hi[1] -= SINK
            if hi[1] <= 0:
                continue
        out.append(box(lo, hi, f"#{mat}"))
    return out


def furniture():
    for name, parts in FURNITURE.items():
        mats = sorted({p[2] for p in parts})
        for worn in (False, True):
            t = {m: tex(f"l12_{m}" + ("_worn" if worn else "")) for m in mats}
            t["particle"] = t[mats[0]]
            for sunk in (False, True):
                model(f"l12_{name}" + ("_worn" if worn else "") + ("_sunk" if sunk else ""), t, elements(parts, worn, sunk))
        variants = {}
        for facing, y in FACING_Y.items():
            for worn in ("false", "true"):
                for pose in ("upright", "fallen", "sunk"):
                    mv = {"model": tex(f"l12_{name}" + ("_worn" if worn == "true" else "") + ("_sunk" if pose == "sunk" else ""))}
                    if pose == "fallen":
                        mv["x"] = 90
                    if y:
                        mv["y"] = y
                    variants[f"facing={facing},pose={pose},worn={worn}"] = mv
        dump(STATES / f"l12_{name}.json", {"variants": variants})


PARTS = {"room": room, "materials": materials, "furniture": furniture}


def main(argv):
    for name in argv or PARTS:
        PARTS[name]()
        print("made", name)


if __name__ == "__main__":
    main(sys.argv[1:])
