"""Generate Camo Crawler (迷彩爬行者) normal/camo textures and spawn egg.

Run from repo root:
    ~/miniconda3/python tools/make_camo_crawler_assets.py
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


def fill_patch(sheet: np.ndarray, px: int, py: int, base_rgb, noise_std: float, mottled=False, moss=False, seed=0) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, noise_std, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    if mottled:
        # Calcite + cavern stone + crimson moss camouflage mottling
        speck = np.sin(xx * 0.35 + yy * 0.22) * np.cos(xx * 0.18 - yy * 0.31)
        patch[speck > 0.32, :3] = [182, 174, 160]
        patch[speck < -0.38, :3] = [78, 76, 80]
        if moss:
            vein = np.sin(xx * 0.24 - yy * 0.42 + 1.1) > 0.72
            patch[vein, :3] = [112, 34, 38]
        patch[:, :, :3] += rng.normal(0.0, 5.0, (64, 64, 1))
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    # Base grey-brown dry hide
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(sheet, 0, 0, (92, 82, 74), 8.5, seed=501)       # dry_hide
    fill_patch(sheet, 64, 0, (70, 62, 56), 9.0, seed=502)      # hard_armor
    fill_patch(sheet, 128, 0, (84, 76, 70), 8.0, seed=503)     # limb_skin
    fill_patch(sheet, 192, 0, (238, 240, 232), 5.0, seed=504)  # blind_eyes
    fill_patch(sheet, 0, 64, (44, 38, 35), 6.0, seed=505)      # mandible_chitin
    save_rgba(ASSETS / "textures/entity/camo_crawler.png", sheet)

    # Arm Woodland camouflage texture (stone/calcite/moss blend)
    camo = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(camo, 0, 0, (124, 118, 110), 10.0, mottled=True, moss=True, seed=511)
    fill_patch(camo, 64, 0, (108, 102, 96), 11.0, mottled=True, moss=True, seed=512)
    fill_patch(camo, 128, 0, (118, 112, 104), 9.5, mottled=True, moss=False, seed=513)
    # Blind eyes dull slightly into stone tone when blended against cave rock
    fill_patch(camo, 192, 0, (170, 166, 156), 6.5, seed=514)
    fill_patch(camo, 0, 64, (74, 58, 56), 7.0, seed=515)
    save_rgba(ASSETS / "textures/entity/camo_crawler_camo.png", camo)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [90, 82, 74, 255]
    img[inside & (dist > 0.72)] = [58, 52, 48, 255]
    # Calcite + crimson moss camo speckles
    specks = inside & (((xx + yy * 2) % 5 == 0) & (yy > 8))
    img[specks] = [132, 46, 48, 255]
    # Stark blind white eyes
    eyes = inside & (yy >= 5) & (yy <= 6) & (((xx >= 5) & (xx <= 6)) | ((xx >= 9) & (xx <= 10)))
    img[eyes] = [242, 244, 236, 255]

    save_rgba(ASSETS / "textures/item/monsters/camo_crawler_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/camo_crawler_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/camo_crawler_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/camo_crawler_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/camo_crawler_spawn_egg"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    print("Generated Camo Crawler assets.")
