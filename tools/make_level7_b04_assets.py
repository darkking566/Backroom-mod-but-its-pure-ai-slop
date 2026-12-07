"""Level 7 B04: the 128px labPBR base material pack (docs/5-樓層/014-Level7-深海恐懼症（物件與材質）.md).

Writes for each block the base texture (mod + realistic pack), the realistic _n/_s maps, the blockstate (weighted
dirty variants, numbered as docs/6-畫面規範/風格規範.md: 1 water stain, 3 long streak, 8 mould, 9 spots), the block
models and the item. Every noise field wraps (tileable) and variants share the first one's border, so neighbouring
blocks meet without a seam. Photo grain comes only from the cached ambientCG CC0 sets in tools/.cache/ambientcg
(their full images tile, so resizing them whole keeps the tile); a missing set falls back to noise.

Run from repo root (rerunnable, deterministic, touches only l7_ files):
  py -I tools/make_level7_b04_assets.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_level6_seamless import edge_weight, pfbm, ridge, share_edges  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
TEX_BASE = ASSETS / "textures/block/level7"
TEX_REAL = REAL / "textures/block/level7"
MODELS = ASSETS / "models/block/level7"
CACHE = ROOT / "tools/.cache/ambientcg"
S = 128
TAU = 2.0 * np.pi
Y, X = np.mgrid[0:S, 0:S].astype(np.float32)


def photo(asset: str, seed: int) -> np.ndarray:
    """Zero-mean luminance grain (about -0.5..0.5) from a cached CC0 photo, or wrapping noise if it is absent."""
    files = sorted((CACHE / asset).rglob("*_Color.jpg")) if (CACHE / asset).exists() else []
    if not files:
        return pfbm(S, seed, 5) - 0.5
    g = np.asarray(Image.open(files[0]).convert("L").resize((S, S), Image.Resampling.LANCZOS), dtype=np.float32) / 255.0
    # each seed its own view of the (tileable) photo: rolled and maybe mirrored, both keep it tiling, so variants differ
    rng = np.random.default_rng(seed)
    g = np.roll(g, (int(rng.integers(S)), int(rng.integers(S))), axis=(0, 1))
    if rng.random() < 0.5:
        g = g[:, ::-1]
    g = g - g.mean()
    return g / max(float(np.abs(g).max()), 1e-6) * 0.5


def tint(base, low, t) -> np.ndarray:
    """Per-pixel mix of two RGB colours by t (0 = base, 1 = low)."""
    b, l = np.array(base, np.float32), np.array(low, np.float32)
    return b + (l - b) * np.clip(t, 0, 1)[..., None]


def save_pbr(name, rgb, height, smooth, f0, porosity=0.1, emissive=0.0) -> None:
    for d in (TEX_BASE, TEX_REAL):
        d.mkdir(parents=True, exist_ok=True)
    u8 = np.clip(rgb, 0, 255).astype(np.uint8)
    Image.fromarray(u8, mode="RGB").save(TEX_BASE / f"{name}.png")
    Image.fromarray(u8, mode="RGB").save(TEX_REAL / f"{name}.png")
    hf = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(hf, -1, axis=1) - np.roll(hf, 1, axis=1)) * 2.4
    dy = (np.roll(hf, -1, axis=0) - np.roll(hf, 1, axis=0)) * 2.4
    inv = 1.0 / np.sqrt(dx * dx + dy * dy + 1.0)
    full = lambda v: np.broadcast_to(np.asarray(v, np.float32), (S, S))  # noqa: E731
    n_img = np.dstack([
        np.clip((-dx * inv * 0.5 + 0.5) * 255, 0, 255), np.clip((-dy * inv * 0.5 + 0.5) * 255, 0, 255),
        np.clip((0.70 + 0.30 * hf) * 255, 0, 255), np.clip(hf * 255, 1, 255)]).astype(np.uint8)
    Image.fromarray(n_img, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    # labPBR _s: smoothness, f0 (metals use 230..254 ids), porosity in 0..64, emissive 0..254
    s_img = np.dstack([np.clip(full(smooth) * 255, 0, 255), np.clip(full(f0) * 255, 0, 255),
                       np.clip(full(porosity) * 64, 0, 64), np.clip(full(emissive) * 254, 0, 254)]).astype(np.uint8)
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def write_block(name: str, variants: list[str], weights: list[int]) -> None:
    MODELS.mkdir(parents=True, exist_ok=True)
    for v in variants:
        (MODELS / f"{v}.json").write_text(json.dumps(
            {"parent": "minecraft:block/cube_all", "textures": {"all": f"noclip_backrooms:block/level7/{v}"}},
            indent=2) + "\n", encoding="utf-8")
    model = lambda v: f"noclip_backrooms:block/level7/{v}"  # noqa: E731
    state = ({"model": model(variants[0])} if len(variants) == 1
             else [{"model": model(v), "weight": w} for v, w in zip(variants, weights)])
    (ASSETS / "blockstates" / f"{name}.json").write_text(
        json.dumps({"variants": {"": state}}, indent=2) + "\n", encoding="utf-8")
    # A self-drop table only when there is none yet: tools/make_level_block_drops.py turns it into material drops,
    # and a rerun here must not undo that.
    table = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks" / f"{name}.json"
    if not table.exists():
        table.write_text(json.dumps({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{name}"}, indent=2) + "\n", encoding="utf-8")
    (ASSETS / "items" / f"{name}.json").write_text(
        json.dumps({"model": {"type": "minecraft:model", "model": model(name)}}, indent=2) + "\n", encoding="utf-8")


# ------------------------------------------------------------------ dirt overlays (each wraps, each 0..1)

def stain(seed):  # 1 water stain: soft blotches with a darker tide ring
    n = pfbm(S, seed, 4, grids=(4, 8, 16))
    blot = np.clip((n - 0.52) * 6.0, 0, 1)
    ring = np.clip(1.0 - np.abs(n - 0.52) * 28.0, 0, 1)
    return blot * 0.55 + ring * 0.45


def streaks(seed):  # 3 long run-down streaks, wrapping vertically (stripes stay vertical)
    rng = np.random.default_rng(seed)
    acc = np.zeros((S, S), np.float32)
    for _ in range(7):
        cx, w = rng.uniform(0, S), rng.uniform(1.5, 4.0)
        dxw = np.minimum(np.abs(X - cx), S - np.abs(X - cx))
        acc += np.exp(-(dxw / w) ** 2) * rng.uniform(0.4, 1.0)
    fade = 0.55 + 0.45 * np.sin(Y / S * TAU + rng.uniform(0, TAU))
    return np.clip(acc * fade * (0.6 + 0.4 * pfbm(S, seed + 1, 4)), 0, 1)


def mould(seed):  # 8 mould: speckled green-black colonies
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    speck = pfbm(S, seed + 7, 2, grids=(64, 128))
    return np.clip((n - 0.55) * 5.0, 0, 1) * (0.5 + 0.5 * (speck > 0.5))


def spots(seed):  # 9 spots: small dark drips
    sp = pfbm(S, seed, 2, grids=(32, 64))
    return np.clip((sp - 0.68) * 8.0, 0, 1)


# ------------------------------------------------------------------ fields per block (rgb, height, smooth, f0, porosity)

def wet_carpet(seed, dirt=None):
    g = photo("Carpet016", seed)
    pile = pfbm(S, seed + 3, 2, grids=(64, 128))
    damp = pfbm(S, seed + 5, 3, grids=(8, 16, 32))  # blotches smaller than a block, so no one shape repeats per block
    rgb = tint((176, 152, 88), (104, 92, 58), damp * 0.55 + 0.3) * (1.0 + g[..., None] * 0.35 + (pile[..., None] - 0.5) * 0.18)
    smooth = 0.18 + damp * 0.28
    if dirt is not None:
        rgb = rgb * (1.0 - dirt[..., None] * np.array([0.42, 0.40, 0.30]))
        smooth = smooth + dirt * 0.3
    return rgb, 0.5 + g * 0.4 + (pile - 0.5) * 0.3, smooth, 0.04, 0.9


def wet_carpet_puddle(seed):
    rgb, h, smooth, f0, por = wet_carpet(seed)
    pool = np.clip((pfbm(S, seed + 11, 3, grids=(8, 16)) - 0.5) * 7.0, 0, 1)
    rgb = rgb * (1.0 - pool[..., None] * 0.38) + pool[..., None] * np.array([18.0, 26.0, 28.0])
    return rgb, h * (1.0 - pool) + 0.2 * pool, smooth * (1 - pool) + 0.93 * pool, 0.02 + pool * 0.0, por * (1 - pool) + 0.3 * pool


def damp_concrete(seed, base=(146, 148, 142), photo_set="Concrete034"):
    g = photo(photo_set, seed)
    n = pfbm(S, seed + 2, 4)
    pits = np.clip((pfbm(S, seed + 4, 2, grids=(64, 128)) - 0.7) * 6, 0, 1)
    rgb = tint(base, (98, 102, 98), n * 0.55) * (1.0 + g[..., None] * 0.4) * (1.0 - pits[..., None] * 0.25)
    return rgb, 0.55 + g * 0.5 - pits * 0.3, 0.12 + n * 0.12, 0.04, 0.55


def with_dirt(fields, dirt, colour, wet=0.25):
    rgb, h, smooth, f0, por = fields
    c = np.array(colour, np.float32)
    rgb = rgb + (c - rgb) * (dirt[..., None] * 0.75)
    return rgb, h - dirt * 0.08, smooth + dirt * wet, f0, por


def ceiling_beam(seed):
    rgb, h, smooth, f0, por = damp_concrete(seed, (126, 126, 120))
    band = np.minimum(np.abs(Y - 20), np.abs(Y - 107)) < 2.0
    rgb = np.where(band[..., None], rgb * 0.7, rgb)
    return rgb, np.where(band, h - 0.25, h), smooth, f0, por


def ceiling_slab(seed):
    rgb, h, smooth, f0, por = damp_concrete(seed, (138, 138, 132), "Concrete019")
    joint = np.minimum(np.minimum(X % 64, 63 - X % 64), np.minimum(Y % 64, 63 - Y % 64)) < 1  # formwork joints on a 2x2 grid, wraps at 128
    rgb = np.where(joint[..., None], rgb * 0.72, rgb)
    return rgb, np.where(joint, h - 0.3, h), smooth, f0, por


def rusted_hull(seed):
    g = photo("Rust004", seed)
    n = pfbm(S, seed + 1, 4, grids=(8, 16, 32, 64))
    rust = np.clip((n - 0.35) * 2.2, 0, 1)
    rgb = tint((92, 98, 100), (128, 66, 34), rust) * (1.0 + g[..., None] * 0.45)
    wet_edge = np.clip(1.0 - np.abs(n - 0.62) * 22.0, 0, 1)  # the doc: rough rust, but shiny water-stain rims
    return rgb, 0.55 + g * 0.4, 0.10 + wet_edge * 0.55, 230 / 255, 0.0


def riveted_iron(seed):
    g = photo("Metal049A", seed)
    n = pfbm(S, seed + 1, 4)
    rgb = tint((74, 80, 84), (110, 62, 36), np.clip((n - 0.5) * 2.5, 0, 1)) * (1.0 + g[..., None] * 0.35)
    gx, gy = (X % 32) - 16, (Y % 32) - 16  # one rivet per 32px cell, wraps at 128
    r = np.sqrt(gx * gx + gy * gy)
    rivet = np.clip(1.0 - r / 3.2, 0, 1)
    rgb = rgb * (1.0 + rivet[..., None] * 0.35)
    return rgb, 0.45 + g * 0.3 + rivet * 0.5, 0.22 + rivet * 0.3, 230 / 255, 0.0


def hull_grate(seed):
    g = photo("Metal032", seed)
    cx, cy = X % 16, Y % 16
    bar = (np.minimum(cx, 15 - cx) < 2) | (np.minimum(cy, 15 - cy) < 2)
    rust = pfbm(S, seed + 1, 4)
    metal = tint((84, 88, 88), (120, 70, 40), np.clip((rust - 0.45) * 2, 0, 1)) * (1.0 + g[..., None] * 0.3)
    hole = np.array([10.0, 14.0, 16.0]) * (0.8 + 0.4 * rust[..., None])
    rgb = np.where(bar[..., None], metal, hole)
    return rgb, np.where(bar, 0.7 + g * 0.2, 0.05), np.where(bar, 0.3, 0.6), np.where(bar, 230 / 255, 0.02), 0.0


def buoy_steel(seed):
    g = photo("PaintedMetal004", seed)
    band = ((Y + 16) % 64) < 32
    chip = np.clip((pfbm(S, seed + 3, 3, grids=(16, 32, 64)) - 0.62) * 7, 0, 1)
    paint = np.where(band[..., None], np.array([178.0, 46.0, 34.0]), np.array([196.0, 190.0, 176.0]))
    rgb = paint * (1.0 + g[..., None] * 0.3)
    rgb = rgb + (np.array([96.0, 58.0, 36.0]) - rgb) * chip[..., None]
    return rgb, 0.6 - chip * 0.25 + g * 0.2, 0.42 - chip * 0.3, np.where(chip > 0.5, 230 / 255, 0.05), 0.0


def rock(seed, base, low, photo_set, crack_w, smooth_base, gloss=0.0):
    g = photo(photo_set, seed)
    n = pfbm(S, seed + 1, 5)
    big = pfbm(S, seed + 2, 3, grids=(4, 8, 16))
    cracks = ridge(pfbm(S, seed + 3, 3, grids=(8, 16, 32)), crack_w)
    rgb = tint(base, low, big * 0.7 + n * 0.3) * (1.0 + g[..., None] * 0.35) * (1.0 - cracks[..., None] * 0.45)
    h = 0.35 + big * 0.35 + g * 0.3 - cracks * 0.35
    smooth = smooth_base + gloss * np.clip((n - 0.4) * 2, 0, 1)
    return rgb, h, smooth, 0.04, 0.2


def island_basalt(seed):  # bleak scorched black-grey basalt, no moss (Wikidot: equally desolate)
    return rock(seed, (60, 60, 62), (32, 32, 35), "Concrete019", 0.028, 0.10)


def wet_tide_rock(seed):
    rgb, h, smooth, f0, por = rock(seed, (84, 90, 92), (46, 54, 58), "Concrete034", 0.03, 0.45, 0.3)
    salt = np.clip((pfbm(S, seed + 9, 2, grids=(32, 64)) - 0.72) * 6, 0, 1)
    rgb = rgb + (np.array([168.0, 170.0, 162.0]) - rgb) * (salt[..., None] * 0.4)
    return rgb, h, smooth, f0, 0.8


def abyss_tar_rock(seed):  # the doc: oily, pure black, slick
    rgb, h, smooth, f0, por = rock(seed, (26, 26, 28), (8, 8, 10), "Concrete019", 0.035, 0.55, 0.35)
    tar = np.clip((pfbm(S, seed + 12, 3, grids=(4, 8, 16)) - 0.5) * 4, 0, 1)
    rgb = rgb * (1.0 - tar[..., None] * 0.6)
    return rgb, h * (1 - tar * 0.5) + tar * 0.4, np.maximum(smooth, tar * 0.92), f0, 0.0


def seafloor_carpet_scrap(seed):  # rotten green synthetic fibre mixed with silt
    rgb, h, smooth, f0, por = abyss_tar_rock(seed)
    fibre = photo("Carpet016", seed + 20)
    patch = np.clip((pfbm(S, seed + 21, 3, grids=(8, 16, 32)) - 0.48) * 4, 0, 1)
    carpet = tint((84, 96, 52), (58, 58, 40), pfbm(S, seed + 22, 4)) * (1.0 + fibre[..., None] * 0.5)
    silt = np.array([92.0, 88.0, 74.0])
    carpet = carpet + (silt - carpet) * (pfbm(S, seed + 23, 2, grids=(32, 64))[..., None] * 0.35)
    rgb = rgb * (1 - patch[..., None]) + carpet * patch[..., None]
    return rgb, h * (1 - patch) + (0.55 + fibre * 0.3) * patch, smooth * (1 - patch) + 0.3 * patch, f0, 0.9


def tar_furniture_wall(seed):  # furniture boards stuck together with black tar (Fortress of Submission)
    g = photo("Wood051", seed)
    board = ((Y + 16) // 32).astype(int) % 4  # rows 0 and 127 share one board
    rest = np.random.default_rng(seed).permutation([0.82, 0.95, 0.74])
    shade = np.array([1.0, *rest])[board % 4]
    wood = np.array([112.0, 80.0, 52.0]) * (shade[..., None] + g[..., None] * 0.45)
    gap = np.minimum((Y + 16) % 32, 31 - (Y + 16) % 32) < 1.5
    tar = np.clip((pfbm(S, seed + 4, 3, grids=(8, 16, 32)) - 0.52) * 4, 0, 1)
    tar = tar * edge_weight(S, 7.0)  # splats stay off the shared border, else the same one sits on every block corner
    tar = np.maximum(tar, gap.astype(np.float32))
    rgb = wood * (1 - tar[..., None]) + np.array([12.0, 11.0, 10.0]) * tar[..., None]
    return rgb, (0.55 + g * 0.3) * (1 - tar) + 0.65 * tar, 0.12 * (1 - tar) + 0.85 * tar, 0.04, 0.3


# ------------------------------------------------------------------ build

def share(fields_list):
    """Give every variant the first one's border (colour and height), so variants tile against each other."""
    out = [list(f) for f in fields_list]
    rgbs = [np.clip(f[0], 0, 255) / 255.0 for f in fields_list]
    chans = [share_edges([r[..., c] for r in rgbs], 10.0) for c in range(3)]
    heights = share_edges([np.clip(f[1], 0, 1) for f in fields_list], 10.0)
    for i in range(len(out)):
        out[i][0] = np.dstack([chans[c][i] for c in range(3)]) * 255.0
        out[i][1] = heights[i]
    return out


def block(name, variants, weights=None):
    """variants: list of (suffix, fields); suffix '' is the plain block."""
    fields = share([f for _, f in variants]) if len(variants) > 1 else [list(variants[0][1])]
    names = [name + s for s, _ in variants]
    for n, f in zip(names, fields):
        rgb = np.clip(f[0], 0, 255)
        save_pbr(n, rgb, *f[1:])
    write_block(name, names, weights or [6] + [2] * (len(names) - 1))
    return names


def main():
    # clean alternates _v1/_v2 (own big stains, own photo view) so a wall or floor does not repeat block by block;
    # numbered ones are the dirt kinds of docs/6-畫面規範/風格規範.md
    v = lambda seed, k: seed + 1000 * k  # noqa: E731
    made = []
    made += block("l7_wet_carpet", [("", wet_carpet(701)), ("_v1", wet_carpet(v(701, 1))), ("_v2", wet_carpet(v(701, 2))),
                                    ("_1", wet_carpet(v(701, 1), stain(702)))], [4, 4, 4, 2])
    made += block("l7_wet_carpet_puddle", [("", wet_carpet_puddle(711)), ("_v1", wet_carpet_puddle(v(711, 1))),
                                           ("_v2", wet_carpet_puddle(v(711, 2)))], [1, 1, 1])
    made += block("l7_damp_concrete_wall", [
        ("", damp_concrete(721)), ("_v1", damp_concrete(v(721, 1))), ("_v2", damp_concrete(v(721, 2))),
        ("_1", with_dirt(damp_concrete(v(721, 1)), stain(722), (70, 74, 70))),
        ("_3", with_dirt(damp_concrete(v(721, 2)), streaks(723), (62, 64, 58))),
        ("_8", with_dirt(damp_concrete(721), mould(724), (40, 56, 36), 0.1))], [5, 5, 5, 2, 2, 1])
    ceil = (132, 134, 128)
    made += block("l7_damp_ceiling", [
        ("", damp_concrete(731, ceil)), ("_v1", damp_concrete(v(731, 1), ceil)), ("_v2", damp_concrete(v(731, 2), ceil)),
        ("_1", with_dirt(damp_concrete(v(731, 1), ceil), stain(732), (84, 86, 78))),
        ("_8", with_dirt(damp_concrete(v(731, 2), ceil), mould(733), (40, 54, 36), 0.1))], [5, 5, 5, 3, 1])
    made += block("l7_ceiling_beam", [("", ceiling_beam(741)), ("_v1", ceiling_beam(v(741, 1)))], [1, 1])
    made += block("l7_concrete_ceiling_slab", [
        ("", ceiling_slab(751)), ("_v1", ceiling_slab(v(751, 1))),
        ("_1", with_dirt(ceiling_slab(v(751, 1)), stain(752), (78, 80, 74)))], [5, 5, 2])
    made += block("l7_rusted_hull_plate", [
        ("", rusted_hull(761)), ("_v1", rusted_hull(v(761, 1))), ("_v2", rusted_hull(v(761, 2))),
        ("_1", with_dirt(rusted_hull(v(761, 1)), stain(762), (60, 40, 28), 0.4))], [5, 5, 5, 2])
    made += block("l7_riveted_iron_wall", [("", riveted_iron(771)), ("_v1", riveted_iron(v(771, 1)))], [1, 1])
    made += block("l7_hull_grate_floor", [("", hull_grate(781))])
    made += block("l7_buoy_steel", [("", buoy_steel(791))])
    made += block("l7_island_basalt", [
        ("", island_basalt(801)), ("_v1", island_basalt(v(801, 1))), ("_v2", island_basalt(v(801, 2))),
        ("_9", with_dirt(island_basalt(v(801, 1)), spots(802), (20, 20, 22), 0.0))], [5, 5, 5, 2])
    made += block("l7_wet_tide_rock", [
        ("", wet_tide_rock(811)), ("_v1", wet_tide_rock(v(811, 1))), ("_v2", wet_tide_rock(v(811, 2))),
        ("_1", with_dirt(wet_tide_rock(v(811, 1)), stain(812), (40, 46, 48)))], [5, 5, 5, 2])
    made += block("l7_abyss_tar_rock", [
        ("", abyss_tar_rock(821)), ("_v1", abyss_tar_rock(v(821, 1))), ("_v2", abyss_tar_rock(v(821, 2))),
        ("_9", with_dirt(abyss_tar_rock(v(821, 1)), spots(822), (4, 4, 5), 0.3))], [5, 5, 5, 2])
    made += block("l7_seafloor_carpet_scrap", [("", seafloor_carpet_scrap(831)), ("_v1", seafloor_carpet_scrap(v(831, 1))),
                                               ("_v2", seafloor_carpet_scrap(v(831, 2))), ("_v3", seafloor_carpet_scrap(v(831, 3)))], [1, 1, 1, 1])
    made += block("l7_tar_furniture_wall", [("", tar_furniture_wall(841)), ("_v1", tar_furniture_wall(v(841, 1))),
                                            ("_v2", tar_furniture_wall(v(841, 2)))], [1, 1, 1])
    self_check(made)
    print(f"wrote {len(made)} textures for 15 blocks")


def self_check(names):
    for n in names:
        img = np.asarray(Image.open(TEX_BASE / f"{n}.png"), dtype=np.float32)
        assert img.shape == (S, S, 3), n
        # tileable: the wrap seam is no harsher than an ordinary row step inside the texture
        seam = np.abs(img[0] - img[-1]).mean() + np.abs(img[:, 0] - img[:, -1]).mean()
        inner = np.abs(img[1:] - img[:-1]).mean() + np.abs(img[:, 1:] - img[:, :-1]).mean()
        assert seam <= inner * 1.6 + 2.0, f"{n} seam {seam:.1f} vs inner {inner:.1f}"
        for suffix in ("_n", "_s"):
            assert (TEX_REAL / f"{n}{suffix}.png").exists(), n + suffix


if __name__ == "__main__":
    main()
