"""Generate Land Shrimp (旱蝦, Entity 20) entity texture, spawn egg, and edible 64px item art.

Run from repo root:
    ~/miniconda3/python tools/make_land_shrimp_assets.py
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


def fill_patch(sheet: np.ndarray, px: int, py: int, base_rgb, noise_std: float, banded=False, seed=0) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, noise_std, (64, 64))
    if banded:
        grain += np.sin(yy * 0.45) * 8.0
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    patch[:, :, 3] = 255
    sheet[py:py + 64, px:px + 64] = patch


def make_textures() -> None:
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(sheet, 0, 0, (172, 92, 60), 6.5, banded=True, seed=701)   # carapace
    fill_patch(sheet, 64, 0, (214, 174, 134), 5.0, banded=True, seed=702) # swimming_flaps
    fill_patch(sheet, 128, 0, (28, 40, 46), 3.0, seed=703)                # compound_eyes
    fill_patch(sheet, 192, 0, (132, 68, 46), 5.5, seed=704)               # underside
    save_rgba(ASSETS / "textures/entity/land_shrimp.png", sheet)


def make_spawn_egg() -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0

    img[inside] = [174, 94, 62, 255]
    img[inside & (dist > 0.72)] = [122, 62, 42, 255]
    flaps = inside & ((yy == 7) | (yy == 9) | (yy == 11)) & ((xx <= 5) | (xx >= 10))
    img[flaps] = [220, 182, 144, 255]
    eyes = inside & (yy == 5) & ((xx == 5) | (xx == 10))
    img[eyes] = [30, 44, 52, 255]

    save_rgba(ASSETS / "textures/item/monsters/land_shrimp_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/land_shrimp_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/land_shrimp_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/land_shrimp_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/land_shrimp_spawn_egg"}},
    )


def make_edible_item() -> None:
    """Crisp 64x64 pixel-art Cambrian Anomalocaris Land Shrimp item icon."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Diagonal orientation from bottom-left head to top-right tail fan
    # 3-lobed tail fan (top-right)
    draw.polygon([(46, 12), (57, 7), (54, 17)], fill=(214, 172, 132, 255), outline=(112, 56, 36, 255))
    draw.polygon([(48, 16), (59, 17), (51, 23)], fill=(196, 142, 102, 255), outline=(112, 56, 36, 255))
    draw.polygon([(42, 10), (48, 5), (50, 14)], fill=(196, 142, 102, 255), outline=(112, 56, 36, 255))

    # Lateral swimming flaps along both sides
    for cx, cy in [(42, 20), (36, 26), (30, 32), (25, 37)]:
        draw.ellipse([cx - 8, cy - 4, cx + 2, cy + 4], fill=(220, 180, 142, 255), outline=(138, 78, 52, 255))
        draw.ellipse([cx - 2, cy - 2, cx + 8, cy + 6], fill=(220, 180, 142, 255), outline=(138, 78, 52, 255))

    # Segmented dorsal shell body
    for i, (cx, cy, r) in enumerate([(44, 19, 4), (39, 24, 5), (34, 29, 6), (29, 34, 7), (23, 40, 8)]):
        shade = 176 - i * 4
        draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(shade, 94, 60, 255), outline=(110, 52, 34, 255))
        # Dorsal highlight
        draw.ellipse([cx - r + 2, cy - r + 2, cx, cy], fill=(204, 126, 86, 255))

    # Stalked dark compound eyes
    draw.line([(17, 36), (13, 32)], fill=(138, 70, 48, 255), width=2)
    draw.line([(26, 45), (30, 49)], fill=(138, 70, 48, 255), width=2)
    draw.ellipse([10, 29, 16, 35], fill=(32, 46, 54, 255), outline=(16, 22, 28, 255))
    draw.ellipse([27, 46, 33, 52], fill=(32, 46, 54, 255), outline=(16, 22, 28, 255))

    # Curved frontal grasping appendages reaching toward bottom-left
    draw.line([(18, 44), (11, 47), (8, 53)], fill=(154, 78, 50, 255), width=3)
    draw.line([(22, 47), (17, 53), (12, 56)], fill=(154, 78, 50, 255), width=3)

    out_tex = ASSETS / "textures/item/land_shrimp.png"
    out_tex.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_tex)

    write_json(
        ASSETS / "models/item/land_shrimp.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/land_shrimp"}},
    )
    write_json(
        ASSETS / "items/land_shrimp.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/land_shrimp"}},
    )


if __name__ == "__main__":
    make_textures()
    make_spawn_egg()
    make_edible_item()
    print("Generated Land Shrimp assets.")
