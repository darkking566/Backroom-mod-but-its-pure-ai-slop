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


PARTS = {"lamp": lamp}


def main(argv):
    for name in argv or PARTS:
        PARTS[name]()
        print("made", name)


if __name__ == "__main__":
    main(sys.argv[1:])
