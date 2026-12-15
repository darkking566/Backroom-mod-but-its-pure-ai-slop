"""Generate viscous boiling-tar textures, simmering ember glow layer, and spawn egg for Hands of Tar (焦油之手).

Run from repo root:
    ~/miniconda3/python tools/make_hands_of_tar_assets.py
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
        grain += np.sin(yy * 0.45 + xx * 0.12) * (noise_std * 0.65)
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    # (0,0) tar_skin: thick pitch-black viscous tar over forearm flesh
    fill_patch(sheet, 0, 0, (22, 21, 26), 5.0, streak=True, seed=401)
    # (64,0) glossy_drip: slick oil-sheen pitch drips
    fill_patch(sheet, 64, 0, (14, 14, 18), 3.5, streak=True, seed=402)
    # (128,0) knuckle_oil: slightly lighter smeared ash-black fingers
    fill_patch(sheet, 128, 0, (36, 34, 40), 6.0, streak=False, seed=403)
    # (192,0) pool_mound: dark bubbling pitch tar base
    fill_patch(sheet, 192, 0, (18, 17, 22), 4.5, streak=False, seed=404)
    # (0,64) heat_ember_crack: subtle simmering 95C orange-amber heat glow in fissures
    fill_patch(sheet, 0, 64, (195, 76, 22), 14.0, streak=False, seed=405)
    # (64,64) palm_dark: gritty oil-stained palm
    fill_patch(sheet, 64, 64, (28, 25, 30), 5.0, streak=False, seed=406)
    save_rgba(ASSETS / "textures/entity/hands_of_tar.png", sheet)

    # EyesLayer glow mask: subtle simmering 95C heat cracks ONLY (semi-translucent amber glow)
    heat = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(heat, 0, 64, (215, 88, 24), 12.0, streak=False, seed=407)
    heat[64:128, 0:64, 3] = 210
    save_rgba(ASSETS / "textures/entity/hands_of_tar_heat.png", heat)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.4 + (yy - 3) * 0.25, 5.4 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [24, 23, 28, 255]
    img[inside & (dist > 0.72)] = [12, 12, 15, 255]
    # Vertical clutching hand-streak silhouette + subtle heat ember flecks
    fingers = inside & (yy >= 5) & (yy <= 11) & (
        (np.abs(xx - 5.5) <= 0.55) | (np.abs(xx - 7.5) <= 0.6) | (np.abs(xx - 9.5) <= 0.55)
    )
    img[fingers] = [44, 42, 48, 255]
    embers = inside & (((xx - 6.5) ** 2 + (yy - 11.2) ** 2 <= 0.7) | ((xx - 9.0) ** 2 + (yy - 10.6) ** 2 <= 0.7))
    img[embers] = [215, 84, 24, 255]

    save_rgba(ASSETS / "textures/item/monsters/hands_of_tar_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/hands_of_tar_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/hands_of_tar_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/hands_of_tar_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/hands_of_tar_spawn_egg"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    print("Generated Hands of Tar assets.")
