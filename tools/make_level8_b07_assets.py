"""Level 8 B07: the 128px labPBR base materials (docs/5-樓層/015-Level8-洞穴系統.md 二.2).

Rock per height band (wet grey limestone #5B5852 above, dark brown mudstone #3A3129 in the old layers, frosted
blue-grey #8A949B by the cold pools), loose rubble, and the stone spike (a 64px prop that faces any way). Photo grain is
from the cached ambientCG CC0 sets Rock023, Rock030, Rock035 and Gravel022 (tools/make_level2_realistic.py source()
downloads them into tools/.cache/ambientcg). Reuses the Level 7 B04 texture helpers with Level 8's folders.

Run from repo root (rerunnable, deterministic, touches only l8_ files):  py -I tools/make_level8_b07_assets.py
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

ROOT = l7.ROOT
ASSETS = l7.ASSETS
MODELS = ASSETS / "models/block/level8"
l7.TEX_BASE = ASSETS / "textures/block/level8"
l7.TEX_REAL = l7.REAL / "textures/block/level8"
S = l7.S
_photo = l7.photo


def seamless_photo(asset, seed):
    """Not every ambientCG photo tiles (Rock023 does not): fade the border into the photo rolled by half, whose edges
    are the photo's own continuous middle."""
    g = _photo(asset, seed)
    w = l7.edge_weight(S, 24.0)
    return g * w + np.roll(g, (S // 2, S // 2), axis=(0, 1)) * (1.0 - w)


l7.photo = seamless_photo


def tex(name):
    return f"noclip_backrooms:block/level8/{name}"


def write_block(name, variants, weights):
    MODELS.mkdir(parents=True, exist_ok=True)
    for v in variants:
        (MODELS / f"{v}.json").write_text(json.dumps({"parent": "minecraft:block/cube_all", "textures": {"all": tex(v)}}, indent=2) + "\n", encoding="utf-8")
    state = ({"model": tex(variants[0])} if len(variants) == 1
             else [{"model": tex(v), "weight": w} for v, w in zip(variants, weights)])
    (ASSETS / "blockstates" / f"{name}.json").write_text(json.dumps({"variants": {"": state}}, indent=2) + "\n", encoding="utf-8")
    write_item_and_table(name)


def write_item_and_table(name):
    # a self-drop table only when there is none: make_level_block_drops.py turns it into materials, a rerun must not undo that
    table = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks" / f"{name}.json"
    if not table.exists():
        table.write_text(json.dumps({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{name}"}, indent=2) + "\n", encoding="utf-8")
    (ASSETS / "items" / f"{name}.json").write_text(
        json.dumps({"model": {"type": "minecraft:model", "model": tex(name)}}, indent=2) + "\n", encoding="utf-8")


def wrap(fields):
    """Fade every field's border into itself rolled by half (thin cracks from pfbm do not quite wrap)."""
    w = l7.edge_weight(S, 24.0)
    out = list(fields)
    for i in (0, 1):
        a = np.asarray(out[i], np.float32)
        ww = w[..., None] if a.ndim == 3 else w
        out[i] = a * ww + np.roll(a, (S // 2, S // 2), axis=(0, 1)) * (1.0 - ww)
    return tuple(out)


def block(name, variants, weights=None):
    variants = [(s, wrap(f)) for s, f in variants]
    fields = l7.share([f for _, f in variants]) if len(variants) > 1 else [list(variants[0][1])]
    names = [name + s for s, _ in variants]
    for n, f in zip(names, fields):
        l7.save_pbr(n, np.clip(f[0], 0, 255), *f[1:])
    write_block(name, names, weights or [6] + [2] * (len(names) - 1))
    return names


# ------------------------------------------------------------------ fields (rgb, height, smooth, f0, porosity)

def limestone(seed):  # wet, so glossy where the noise is high
    rgb, h, smooth, f0, por = l7.rock(seed, (91, 88, 82), (58, 56, 52), "Rock023", 0.028, 0.30, 0.35)
    return rgb, h, smooth, f0, 0.7


def mudstone(seed):
    return l7.rock(seed, (58, 49, 41), (34, 28, 23), "Rock030", 0.032, 0.14)


def frost_rock(seed):
    rgb, h, smooth, f0, por = l7.rock(seed, (112, 120, 126), (70, 78, 84), "Rock035", 0.03, 0.25)
    rime = np.clip((pfbm(S, seed + 9, 3, grids=(16, 32, 64)) - 0.45) * 3.0, 0, 1)
    rgb = rgb + (np.array([196.0, 208.0, 214.0]) - rgb) * (rime[..., None] * 0.55)
    return rgb, h + rime * 0.1, smooth + rime * 0.4, f0, 0.1


def rubble(seed):
    g = l7.photo("Gravel022", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((104, 100, 94), (54, 50, 46), n * 0.5 + 0.25) * (1.0 + g[..., None] * 0.8)
    return rgb, 0.45 + g * 0.9, 0.12 + np.clip(g, 0, 1) * 0.2, 0.04, 0.6


# ------------------------------------------------------------------ the spike: tapering rod pointing along its facing

SPIKE_ELEMENTS = [  # [from, to, uv width]: a stub, a middle and a point, each thinner
    ([5, 0, 5], [11, 6, 11]), ([6, 6, 6], [10, 11, 10]), ([7, 11, 7], [9, 16, 9])]
FACING_ROT = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
              "west": {"x": 90, "y": 270}, "east": {"x": 90, "y": 90}}


def spike():
    rgb, h, smooth, f0, por = limestone(871)
    l7.save_pbr("l8_spike", np.clip(rgb, 0, 255), h, smooth + 0.15, f0, por)
    for d in (l7.TEX_BASE, l7.TEX_REAL):  # a prop is 64px (風格規範); _n/_s follow via resize_realistic.py
        p = d / "l8_spike.png"
        Image.open(p).resize((64, 64), Image.Resampling.LANCZOS).save(p)
    t = "#all"
    elements = []
    for lo, hi in SPIKE_ELEMENTS:
        faces = {}
        for f in ("north", "south", "east", "west"):
            faces[f] = {"uv": [lo[0], 16 - hi[1], hi[0], 16 - lo[1]], "texture": t}
        faces["up"] = {"uv": [lo[0], lo[2], hi[0], hi[2]], "texture": t}
        faces["down"] = {"uv": [lo[0], lo[2], hi[0], hi[2]], "texture": t}
        elements.append({"from": lo, "to": hi, "faces": faces})
    MODELS.mkdir(parents=True, exist_ok=True)
    (MODELS / "l8_spike.json").write_text(json.dumps({"parent": "minecraft:block/block", "textures": {
        "all": tex("l8_spike"), "particle": tex("l8_spike")}, "elements": elements}, indent=2) + "\n", encoding="utf-8")
    (ASSETS / "blockstates" / "l8_spike.json").write_text(json.dumps({"variants": {
        f"facing={f}": {"model": tex("l8_spike"), **r} for f, r in FACING_ROT.items()}}, indent=2) + "\n", encoding="utf-8")
    write_item_and_table("l8_spike")


def main():
    v = lambda seed, k: seed + 1000 * k  # noqa: E731
    made = []
    made += block("l8_limestone", [
        ("", limestone(801)), ("_v1", limestone(v(801, 1))), ("_v2", limestone(v(801, 2))),
        ("_1", l7.with_dirt(limestone(v(801, 1)), l7.stain(802), (52, 50, 46), 0.3))], [5, 5, 5, 2])
    made += block("l8_mudstone", [
        ("", mudstone(811)), ("_v1", mudstone(v(811, 1))), ("_v2", mudstone(v(811, 2))),
        ("_9", l7.with_dirt(mudstone(v(811, 1)), l7.spots(812), (22, 18, 14), 0.2))], [5, 5, 5, 2])
    made += block("l8_frost_rock", [("", frost_rock(821)), ("_v1", frost_rock(v(821, 1))), ("_v2", frost_rock(v(821, 2)))], [1, 1, 1])
    made += block("l8_rubble", [("", rubble(831)), ("_v1", rubble(v(831, 1)))], [1, 1])
    l7.self_check(made)
    spike()
    print(f"wrote {len(made)} block textures and the spike")


if __name__ == "__main__":
    main()
