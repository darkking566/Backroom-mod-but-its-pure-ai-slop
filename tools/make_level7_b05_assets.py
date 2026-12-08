"""Level 7 B05: the underwater light shaft (l7_light_shaft), a faint see-through cross the generator stacks under
openings in the sea. 64px RGBA with soft vertical rays that wrap top to bottom (columns stack seamlessly), emissive in
the realistic pack's _s, flat _n. The model is minecraft:block/tinted_cross so the client can dim it under shaders.

Run from repo root (rerunnable, deterministic, touches only l7_light_shaft files):
  py -I tools/make_level7_b05_assets.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
NAME = "l7_light_shaft"
S = 64


def rays() -> np.ndarray:
    rng = np.random.default_rng(705)
    x = np.arange(S, dtype=np.float32)
    acc = np.zeros(S, np.float32)
    for _ in range(9):
        cx, w = rng.uniform(4, S - 4), rng.uniform(1.0, 3.5)
        acc += np.exp(-((x - cx) / w) ** 2) * rng.uniform(0.4, 1.0)
    acc = acc / acc.max()
    # fade to nothing at the cross's side edges so the quads never show a hard border
    edge = np.clip(np.minimum(x, S - 1 - x) / 10.0, 0, 1)
    acc = acc * edge * edge
    y = np.arange(S, dtype=np.float32)[:, None]
    shimmer = 0.85 + 0.15 * np.sin(y / S * 2 * np.pi * 2 + x[None, :] * 0.3)  # whole periods: wraps vertically
    vertical = 0.72 + 0.28 * np.cos(y / S * 2 * np.pi)
    return np.clip(acc[None, :] * shimmer * vertical, 0, 1)


def main():
    a = rays()
    rgba = np.zeros((S, S, 4), np.uint8)
    rgba[..., 0], rgba[..., 1], rgba[..., 2] = 196, 222, 226
    rgba[..., 3] = np.clip(a * 82, 0, 255).astype(np.uint8)
    for d in (ASSETS / "textures/block/level7", REAL / "textures/block/level7"):
        d.mkdir(parents=True, exist_ok=True)
        Image.fromarray(rgba, mode="RGBA").save(d / f"{NAME}.png")
    n = np.zeros((S, S, 4), np.uint8)
    n[..., 0], n[..., 1], n[..., 2], n[..., 3] = 128, 128, 255, 255
    Image.fromarray(n, mode="RGBA").save(REAL / f"textures/block/level7/{NAME}_n.png")
    s = np.zeros((S, S, 4), np.uint8)
    s[..., 3] = np.clip(a * 200, 0, 254).astype(np.uint8)  # labPBR emissive
    Image.fromarray(s, mode="RGBA").save(REAL / f"textures/block/level7/{NAME}_s.png")
    model = f"noclip_backrooms:block/level7/{NAME}"
    (ASSETS / "models/block/level7" / f"{NAME}.json").write_text(json.dumps(
        {"parent": "minecraft:block/tinted_cross", "textures": {"cross": model}}, indent=2) + "\n", encoding="utf-8")
    (ASSETS / "blockstates" / f"{NAME}.json").write_text(json.dumps({"variants": {
        "waterlogged=false": {"model": model}, "waterlogged=true": {"model": model}}}, indent=2) + "\n", encoding="utf-8")
    img = np.asarray(Image.open(ASSETS / f"textures/block/level7/{NAME}.png"))
    assert img.shape == (S, S, 4) and 0 < img[..., 3].max() < 255, "shaft must be partly see-through"
    assert np.abs(img[0].astype(int) - img[-1].astype(int)).mean() < 6, "shaft must stack without a seam"
    print("wrote", NAME)


if __name__ == "__main__":
    main()
