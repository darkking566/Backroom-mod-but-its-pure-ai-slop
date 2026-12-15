"""Generate Woodland Dunkling Subspecies (林地灌籃崽) textures and spawn egg.

Run from repo root:
    ~/miniconda3/python tools/make_dunkling_assets.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"


def save_rgba(path: Path, arr: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(path)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def fill_patch(sheet: np.ndarray, px: int, py: int, base_rgb, noise_std: float, pebbles=False, stripes=False, seed=0) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, noise_std, (64, 64))
    if pebbles:
        grain += np.sin(xx * 0.55) * np.cos(yy * 0.55) * 9.0
    if stripes:
        grain += np.sin((yy + xx * 0.5) * 0.55) * 10.0
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(sheet, 0, 0, (78, 74, 80), 7.5, pebbles=True, seed=601)      # rock_hide
    fill_patch(sheet, 64, 0, (118, 38, 44), 9.5, pebbles=True, seed=602)     # moss_crest
    fill_patch(sheet, 128, 0, (124, 114, 108), 5.5, seed=603)                # hand_trunk
    fill_patch(sheet, 192, 0, (182, 168, 148), 5.0, stripes=True, seed=604)  # twisted_horn
    fill_patch(sheet, 0, 64, (24, 24, 30), 2.5, seed=605)                    # gentle_eye
    save_rgba(ASSETS / "textures/entity/dunkling.png", sheet)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.4 + (yy - 3) * 0.25, 5.4 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [80, 76, 82, 255]
    img[inside & (dist > 0.72)] = [52, 48, 54, 255]
    # Crimson woodland moss cap + pale hand-trunk smudge + horn tips
    moss = inside & (yy <= 6)
    img[moss] = [122, 40, 46, 255]
    horns = inside & (yy >= 4) & (yy <= 6) & (((xx == 6) | (xx == 9)))
    img[horns] = [194, 180, 158, 255]
    trunk_dot = inside & (yy >= 9) & (yy <= 12) & (xx >= 6) & (xx <= 9)
    img[trunk_dot] = [140, 130, 124, 255]

    save_rgba(ASSETS / "textures/item/monsters/dunkling_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/dunkling_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/dunkling_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/dunkling_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/dunkling_spawn_egg"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    print("Generated Dunkling assets.")
