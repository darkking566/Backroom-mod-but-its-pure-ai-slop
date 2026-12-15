"""Generate gritty textures and spawn egg for Cave Arachnid Swarm (洞穴蛛蟎群).

Run from repo root:
    ~/miniconda3/python tools/make_cave_arachnid_swarm_assets.py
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


def fill_patch(sheet: np.ndarray, px: int, py: int, base_rgb, noise_std: float, streak=False, seed=0) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, noise_std, (64, 64))
    if streak:
        grain += np.sin(yy * 0.4 + xx * 0.12) * (noise_std * 0.55)
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    # (0,0) spider_body: dark charcoal cave spider carapace
    fill_patch(sheet, 0, 0, (28, 26, 28), 6.0, streak=False, seed=201)
    # (64,0) spider_leg: dusty brown-grey chitin legs
    fill_patch(sheet, 64, 0, (54, 44, 38), 7.5, streak=True, seed=202)
    # (128,0) tick_body: engorged dark blood-brown tick shell
    fill_patch(sheet, 128, 0, (92, 30, 26), 8.0, streak=False, seed=203)
    # (192,0) mite_pale: dusty pale bone cave mite
    fill_patch(sheet, 192, 0, (148, 132, 108), 9.0, streak=False, seed=204)
    # (0,64) eye_dot: faint crimson spider eyes
    fill_patch(sheet, 0, 64, (175, 42, 30), 8.0, streak=False, seed=205)
    # (64,64) belly: dark organic underbelly
    fill_patch(sheet, 64, 64, (40, 28, 28), 5.5, streak=False, seed=206)
    save_rgba(ASSETS / "textures/entity/cave_arachnid_swarm.png", sheet)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.4 + (yy - 3) * 0.25, 5.4 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [48, 40, 36, 255]
    img[inside & (dist > 0.72)] = [24, 22, 22, 255]
    # Mixed blood-tick red & pale mite cluster speckles
    for sx, sy, col in [
        (5.5, 6.2, [130, 36, 30, 255]),
        (9.2, 6.8, [160, 145, 118, 255]),
        (7.2, 8.5, [135, 38, 30, 255]),
        (6.0, 10.2, [160, 145, 118, 255]),
        (9.0, 10.6, [185, 46, 34, 255]),
    ]:
        spot = ((xx - sx) ** 2 + (yy - sy) ** 2 <= 0.8) & inside
        img[spot] = col

    save_rgba(ASSETS / "textures/item/monsters/cave_arachnid_swarm_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/cave_arachnid_swarm_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/cave_arachnid_swarm_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/cave_arachnid_swarm_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/cave_arachnid_swarm_spawn_egg"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    print("Generated Cave Arachnid Swarm assets.")
