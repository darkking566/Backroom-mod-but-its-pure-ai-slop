"""Generate armored obsidian-chitin textures, glowing glyph layer, and spawn egg for Glyph Cave Scorpion (象形洞穴蠍).

Run from repo root:
    ~/miniconda3/python tools/make_glyph_scorpion_assets.py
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
        grain += np.sin(yy * 0.45 + xx * 0.15) * (noise_std * 0.55)
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    # (0,0) obsidian_carapace: dark slate-obsidian scorpion armor
    fill_patch(sheet, 0, 0, (32, 32, 42), 6.5, streak=False, seed=301)
    # (64,0) plated_tail: deep dark purple-slate chitin tail segments
    fill_patch(sheet, 64, 0, (44, 34, 52), 7.0, streak=True, seed=302)
    # (128,0) leg_chitin: dusty dark rock-chitin legs
    fill_patch(sheet, 128, 0, (48, 44, 48), 7.0, streak=True, seed=303)
    # (192,0) pincer_blade: glossy pitch-black pincer & stinger tip
    fill_patch(sheet, 192, 0, (20, 20, 26), 4.5, streak=True, seed=304)
    # (0,64) arcane_glyph_glow: vivid Veiled arcane violet-magenta rune light
    fill_patch(sheet, 0, 64, (190, 56, 240), 14.0, streak=False, seed=305)
    # (64,64) underside: dark organic plate
    fill_patch(sheet, 64, 64, (34, 28, 36), 5.5, streak=False, seed=306)
    save_rgba(ASSETS / "textures/entity/glyph_scorpion.png", sheet)

    # EyesLayer glow mask: ONLY (0,64) arcane_glyph_glow patch emits light in dark caves
    glow = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(glow, 0, 64, (205, 68, 250), 12.0, streak=False, seed=307)
    save_rgba(ASSETS / "textures/entity/glyph_scorpion_glow.png", glow)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.4 + (yy - 3) * 0.25, 5.4 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [34, 32, 44, 255]
    img[inside & (dist > 0.72)] = [18, 18, 24, 255]
    # Embossed arcane glyph cross sigil
    cross = inside & (((np.abs(xx - 7.5) <= 0.7) & (yy >= 4) & (yy <= 12)) | ((np.abs(yy - 7.0) <= 0.7) & (xx >= 5) & (xx <= 10)))
    img[cross] = [200, 66, 245, 255]

    save_rgba(ASSETS / "textures/item/monsters/glyph_scorpion_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/glyph_scorpion_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/glyph_scorpion_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/glyph_scorpion_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/glyph_scorpion_spawn_egg"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    print("Generated Glyph Cave Scorpion assets.")
