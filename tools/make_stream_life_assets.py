"""Generate textures, spawn eggs, and water-bucket capture item art for Group #6 cave stream fauna:
Eyeless Cave Fish (無眼洞魚), Blind Cave Shrimp (盲眼洞蝦), and Cave Newt (洞穴盲蠑螈).

Run from repo root:
    ~/miniconda3/python tools/make_stream_life_assets.py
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
        grain += np.sin(xx * 0.4 + yy * 0.25) * 6.0
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgba[c] + grain
    patch[:, :, 3] = base_rgba[3] if len(base_rgba) == 4 else 255
    sheet[py:py + 64, px:px + 64] = patch


def make_entity_textures() -> None:
    # 1. Eyeless Cave Fish
    fish = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(fish, 0, 0, (236, 206, 206, 255), 5.0, streak=True, seed=901)   # pale_body
    fill_patch(fish, 64, 0, (226, 144, 154, 255), 4.0, seed=902)               # rosy_gill
    fill_patch(fish, 128, 0, (246, 240, 242, 255), 3.0, seed=903)              # pearlescent_fin
    save_rgba(ASSETS / "textures/entity/eyeless_fish.png", fish)

    # 2. Blind Cave Shrimp
    shrimp = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(shrimp, 0, 0, (242, 236, 228, 255), 4.5, streak=True, seed=911)  # milky_shell
    fill_patch(shrimp, 64, 0, (222, 216, 206, 255), 4.0, seed=912)              # white_limb
    save_rgba(ASSETS / "textures/entity/cave_shrimp.png", shrimp)

    # 3. Cave Newt (Olm)
    newt = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patch(newt, 0, 0, (244, 218, 215, 255), 4.5, streak=False, seed=921)   # olm_skin
    fill_patch(newt, 64, 0, (230, 92, 118, 255), 6.0, streak=True, seed=922)    # coral_gill
    save_rgba(ASSETS / "textures/entity/cave_newt.png", newt)


def make_spawn_egg(name: str, base_rgb, rim_rgb, accent_rgb) -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0
    img[inside] = [*base_rgb, 255]
    img[inside & (dist > 0.72)] = [*rim_rgb, 255]
    specks = inside & (((xx + yy * 2) % 4 == 0) & (yy >= 4) & (yy <= 12))
    img[specks] = [*accent_rgb, 255]
    save_rgba(ASSETS / f"textures/item/monsters/{name}_spawn_egg.png", img)
    write_json(
        ASSETS / f"models/item/monsters/{name}_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": f"noclip_backrooms:item/monsters/{name}_spawn_egg"}},
    )
    write_json(
        ASSETS / f"items/{name}_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/monsters/{name}_spawn_egg"}},
    )


def make_bucket_icon(name: str, critter_kind: str) -> None:
    """Crisp 16x16 water bucket cradling each blind cave stream critter."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # Iron bucket body & rim (clean vanilla-inspired silhouette)
    d.polygon([(3, 5), (12, 5), (11, 14), (4, 14)], fill=(154, 162, 172, 255), outline=(72, 78, 86, 255))
    d.line([(4, 6), (4, 13)], fill=(196, 204, 214, 255))
    d.line([(11, 6), (10, 13)], fill=(108, 114, 124, 255))
    # Water surface inside rim
    d.rectangle([4, 5, 11, 7], fill=(64, 132, 218, 255))

    if critter_kind == "fish":
        # Pale pink eyeless cavefish peeking above water rim
        d.rectangle([5, 3, 10, 5], fill=(238, 208, 208, 255))
        d.point((11, 2), fill=(246, 240, 242, 255))
        d.point((11, 4), fill=(246, 240, 242, 255))
        d.point((6, 4), fill=(224, 142, 152, 255))
    elif critter_kind == "shrimp":
        # Milky blind shrimp with curved back & twin white antennae
        d.rectangle([6, 3, 10, 5], fill=(244, 238, 230, 255))
        d.line([(4, 2), (6, 4)], fill=(230, 224, 214, 255))
        d.line([(4, 5), (6, 4)], fill=(230, 224, 214, 255))
        d.point((11, 4), fill=(222, 216, 206, 255))
    elif critter_kind == "newt":
        # Pale olm head + rosy-pink gill plumes peeking out
        d.rectangle([6, 3, 10, 5], fill=(245, 218, 215, 255))
        d.point((5, 3), fill=(230, 92, 118, 255))
        d.point((5, 5), fill=(230, 92, 118, 255))
        d.point((11, 3), fill=(230, 92, 118, 255))
        d.point((11, 5), fill=(230, 92, 118, 255))

    out_tex = ASSETS / f"textures/item/{name}_bucket.png"
    out_tex.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_tex)
    write_json(
        ASSETS / f"models/item/{name}_bucket.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": f"noclip_backrooms:item/{name}_bucket"}},
    )
    write_json(
        ASSETS / f"items/{name}_bucket.json",
        {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}_bucket"}},
    )


if __name__ == "__main__":
    make_entity_textures()
    make_spawn_egg("eyeless_fish", (234, 204, 206), (176, 146, 150), (226, 144, 154))
    make_spawn_egg("cave_shrimp", (240, 234, 226), (174, 168, 160), (255, 255, 255))
    make_spawn_egg("cave_newt", (242, 216, 214), (178, 152, 152), (232, 94, 120))
    make_bucket_icon("eyeless_fish", "fish")
    make_bucket_icon("cave_shrimp", "shrimp")
    make_bucket_icon("cave_newt", "newt")
    print("Generated Group #6 textures, spawn eggs, and bucket items.")
