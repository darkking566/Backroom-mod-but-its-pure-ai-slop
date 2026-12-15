"""Generate realistic gritty textures and spawn egg for Troglosidae (菌蛛).

Run from repo root (rerunnable, deterministic):
    ~/miniconda3/python tools/make_troglosidae_assets.py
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
        grain += np.sin(yy * 0.45 + xx * 0.15) * (noise_std * 0.6)
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_entity_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    # (0, 0) carapace: mottled dark limestone-mudstone camouflage
    fill_patch(sheet, 0, 0, (66, 62, 57), 11.0, streak=False, seed=101)
    # subtle lichen/mineral speckles on carapace
    rng = np.random.default_rng(102)
    specks = rng.random((64, 64)) < 0.08
    sheet[0:64, 0:64, :3][specks] = [92, 86, 76]

    # (64, 0) chitin: glossy pitch-black segmented chitin (abdomen + pair-1 legs)
    fill_patch(sheet, 64, 0, (24, 24, 28), 5.0, streak=True, seed=103)
    # (128, 0) leg: dusty charcoal-brown long legs
    fill_patch(sheet, 128, 0, (48, 42, 39), 7.5, streak=True, seed=104)
    # (192, 0) whip: pale bone/chitin piercing whip mandibles & feelers
    fill_patch(sheet, 192, 0, (110, 96, 82), 8.0, streak=True, seed=105)
    # (0, 64) eyespots: dark crimson-amber minute eyespots
    fill_patch(sheet, 0, 64, (155, 38, 28), 10.0, streak=False, seed=106)
    # (64, 64) underside: dark damp organic membrane
    fill_patch(sheet, 64, 64, (36, 30, 30), 6.0, streak=False, seed=107)

    save_rgba(ASSETS / "textures/entity/troglosidae.png", sheet)

    # EyesLayer texture: ONLY the (0, 64) eyespots patch is visible and softly glowing in the dark
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(eyes, 0, 64, (185, 48, 34), 12.0, streak=False, seed=108)
    save_rgba(ASSETS / "textures/entity/troglosidae_eyes.png", eyes)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.4 + (yy - 3) * 0.25, 5.4 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [44, 42, 40, 255]
    img[inside & (dist > 0.72)] = [20, 20, 22, 255]
    # Scattered minuscule crimson eyespot flecks
    for sx, sy in [(5.2, 6.2), (7.5, 5.8), (9.8, 6.3), (6.3, 8.2), (8.9, 8.4), (7.4, 10.6)]:
        spot = ((xx - sx) ** 2 + (yy - sy) ** 2 <= 0.75) & inside
        img[spot] = [195, 46, 36, 255]

    save_rgba(ASSETS / "textures/item/monsters/troglosidae_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/troglosidae_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/troglosidae_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/troglosidae_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/troglosidae_spawn_egg"}},
    )


def main() -> None:
    make_entity_textures()
    make_spawn_egg()
    print("Generated Troglosidae textures and spawn egg.")


if __name__ == "__main__":
    main()
