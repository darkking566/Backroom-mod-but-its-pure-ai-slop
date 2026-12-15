"""Generate Favored Bird (受眷鳥) entity texture, lime-green EyesLayer glow mask, spawn egg,
and 64x64 Curabitur Gel (受眷膠) glass vial item art.

Run from repo root:
    ~/miniconda3/python tools/make_favored_bird_assets.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"


def save_rgba(path: Path, arr: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(path)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def fill_patch(sheet: np.ndarray, px: int, py: int, base_rgba, noise_std: float, streak=False, seed=0) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, noise_std, (64, 64))
    if streak:
        grain += np.sin(xx * 0.35 + yy * 0.25) * 8.0
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgba[c] + grain
    patch[:, :, 3] = base_rgba[3] if len(base_rgba) == 4 else 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(sheet, 0, 0, (112, 80, 56, 255), 8.5, streak=True, seed=801)    # plumage
    fill_patch(sheet, 64, 0, (78, 56, 42, 255), 6.0, seed=802)                  # limbs_beak
    fill_patch(sheet, 128, 0, (116, 146, 108, 255), 7.5, streak=True, seed=803) # float_sac membrane
    fill_patch(sheet, 192, 0, (69, 226, 50, 255), 11.0, seed=804)               # curabitur_glow
    fill_patch(sheet, 0, 64, (20, 20, 24, 255), 3.0, seed=805)                  # eye_talon
    save_rgba(ASSETS / "textures/entity/favored_bird.png", sheet)

    # EyesLayer bioluminescence: ONLY (192,0) curabitur_glow shines bright lime-green
    glow = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(glow, 192, 0, (82, 242, 62, 255), 10.0, seed=806)
    save_rgba(ASSETS / "textures/entity/favored_bird_glow.png", glow)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [110, 78, 54, 255]
    img[inside & (dist > 0.72)] = [72, 50, 36, 255]
    # Lime-green glowing dorsal gel crown + dangling lure stripe
    sac = inside & (yy <= 6)
    img[sac] = [74, 228, 54, 255]
    ribbon = inside & (yy >= 8) & (yy <= 12) & ((xx == 7) | (xx == 8))
    img[ribbon] = [96, 244, 72, 255]

    save_rgba(ASSETS / "textures/item/monsters/favored_bird_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/favored_bird_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/favored_bird_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/favored_bird_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/favored_bird_spawn_egg"}},
    )


def make_curabitur_gel_item() -> None:
    """64x64 pixel art of a corked glass vial holding buoyant lime-green glowing Curabitur Gel."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Cork stopper (top)
    draw.rectangle([26, 7, 38, 15], fill=(166, 120, 76, 255), outline=(92, 62, 38, 255), width=2)
    draw.rectangle([24, 15, 40, 19], fill=(208, 224, 232, 220), outline=(120, 146, 162, 255), width=2)

    # Glass vial neck & rounded flask body
    draw.rectangle([27, 19, 37, 25], fill=(205, 230, 242, 115), outline=(138, 174, 192, 230), width=2)
    draw.rounded_rectangle([16, 25, 48, 57], radius=10, fill=(195, 226, 238, 100), outline=(136, 174, 192, 235), width=2)

    # Lighter-than-air semi-solid lime-green Curabitur Gel floating INSIDE upper half of flask!
    draw.rounded_rectangle([20, 27, 44, 46], radius=7, fill=(69, 226, 50, 245), outline=(36, 148, 26, 255), width=2)
    draw.ellipse([23, 29, 34, 37], fill=(148, 252, 124, 255))
    draw.ellipse([36, 39, 41, 43], fill=(182, 255, 160, 255))

    # Crisp glass specular highlight on left shoulder
    draw.line([(20, 31), (20, 48)], fill=(242, 252, 255, 210), width=2)

    out_tex = ASSETS / "textures/item/curabitur_gel.png"
    out_tex.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_tex)

    write_json(
        ASSETS / "models/item/curabitur_gel.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/curabitur_gel"}},
    )
    write_json(
        ASSETS / "items/curabitur_gel.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/curabitur_gel"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    make_curabitur_gel_item()
    print("Generated Favored Bird and Curabitur Gel assets.")
