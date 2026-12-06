"""Level 7 B07: the rope ladder (l7_rope_ladder) hanging from the entrance house's threshold to the sea.
64px RGBA (a prop): two twisted ropes and four wet wooden rungs, cut out between them; realistic _n/_s; vanilla
ladder model shape (minecraft:block/ladder) with facing variants; item uses the texture flat like vanilla's ladder.

Run from repo root (rerunnable, deterministic, touches only l7_rope_ladder files):
  py -I tools/make_level7_b07_assets.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
NAME = "l7_rope_ladder"
S = 64


def draw():
    rng = np.random.default_rng(707)
    y, x = np.mgrid[0:S, 0:S].astype(np.float32)
    rgba = np.zeros((S, S, 4), np.float32)
    height = np.zeros((S, S), np.float32)
    smooth = np.zeros((S, S), np.float32)
    # rungs: wet dark planks every 16 px (rows wrap, so stacked ladders line up)
    rung = (y % 16 >= 5) & (y % 16 < 11) & (x >= 4) & (x < 60)
    grain = 0.85 + 0.15 * np.sin(x * 0.9 + rng.uniform(0, 6)) + rng.normal(0, 0.05, (S, S))
    wood = np.dstack([92 * grain, 66 * grain, 44 * grain])
    rgba[rung, :3] = wood[rung]
    rgba[rung, 3] = 255
    height[rung] = 0.6 + 0.2 * np.sin((y[rung] % 16 - 5) / 6 * np.pi)
    smooth[rung] = 0.35
    # ropes: twisted strands at both sides, over the rungs
    for cx in (8.0, 55.0):
        rope = np.abs(x - cx) <= 3.0
        twist = 0.75 + 0.25 * np.sin((y + (x - cx) * 2.0) * (2 * np.pi / 8))  # 8 px period: wraps at 64
        col = np.dstack([176 * twist, 158 * twist, 120 * twist])
        rgba[rope, :3] = col[rope]
        rgba[rope, 3] = 255
        height[rope] = 0.5 + 0.4 * twist[rope]
        smooth[rope] = 0.22
    return rgba, height, smooth


def main():
    rgba, height, smooth = draw()
    u8 = np.clip(rgba, 0, 255).astype(np.uint8)
    for d in (ASSETS / "textures/block/level7", REAL / "textures/block/level7"):
        d.mkdir(parents=True, exist_ok=True)
        Image.fromarray(u8, mode="RGBA").save(d / f"{NAME}.png")
    dx = (np.roll(height, -1, 1) - np.roll(height, 1, 1)) * 2.4
    dy = (np.roll(height, -1, 0) - np.roll(height, 1, 0)) * 2.4
    inv = 1.0 / np.sqrt(dx * dx + dy * dy + 1.0)
    n = np.dstack([(-dx * inv * 0.5 + 0.5) * 255, (-dy * inv * 0.5 + 0.5) * 255, np.full((S, S), 230.0),
                   np.clip(height * 255, 1, 255)]).astype(np.uint8)
    Image.fromarray(n, mode="RGBA").save(REAL / f"textures/block/level7/{NAME}_n.png")
    s = np.dstack([smooth * 255, np.full((S, S), 10.0), np.where(u8[..., 3] > 0, 48.0, 0.0), np.zeros((S, S))]).astype(np.uint8)
    Image.fromarray(s, mode="RGBA").save(REAL / f"textures/block/level7/{NAME}_s.png")
    tex = f"noclip_backrooms:block/level7/{NAME}"
    (ASSETS / "models/block/level7" / f"{NAME}.json").write_text(json.dumps(
        {"parent": "minecraft:block/ladder", "textures": {"particle": tex, "texture": tex}}, indent=2) + "\n", encoding="utf-8")
    model = f"noclip_backrooms:block/level7/{NAME}"
    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for wl in ("false", "true"):
            v = {"model": model}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},waterlogged={wl}"] = v
    (ASSETS / "blockstates" / f"{NAME}.json").write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
    (ASSETS / "models/item").mkdir(parents=True, exist_ok=True)
    (ASSETS / "models/item" / f"{NAME}.json").write_text(json.dumps(
        {"parent": "minecraft:item/generated", "textures": {"layer0": tex}}, indent=2) + "\n", encoding="utf-8")
    (ASSETS / "items" / f"{NAME}.json").write_text(json.dumps(
        {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{NAME}"}}, indent=2) + "\n", encoding="utf-8")
    table = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks" / f"{NAME}.json"
    if not table.exists():  # make_level_block_drops.py turns this into material drops
        table.write_text(json.dumps({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{NAME}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{NAME}"}, indent=2) + "\n", encoding="utf-8")
    img = np.asarray(Image.open(ASSETS / f"textures/block/level7/{NAME}.png"))
    assert img[..., 3].min() == 0 and img[..., 3].max() == 255, "cutout ladder"
    assert (img[0, :, 3] == img[-1, :, 3]).mean() > 0.9, "ropes run on into the next block"
    print("wrote", NAME)


if __name__ == "__main__":
    main()
