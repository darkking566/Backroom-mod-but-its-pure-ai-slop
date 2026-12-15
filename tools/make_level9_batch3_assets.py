"""Generate Level 9 Batch 3 (The Mangled, Lumen of Darkness, The Bystander)
textures, emissive overlays, spawn eggs, loot tables, and sounds.json entries.

Run from repo root:
    python tools/make_level9_batch3_assets.py
"""
import json
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"


def save_rgba(path: Path, arr: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(path)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fill_bark(sheet: np.ndarray, ux: int, uy: int, base_rgb, furrow_rgb, noise_std: float, seed: int) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    furrow = np.sin(xx * 0.45 + np.sin(yy * 0.14) * 1.6) * 0.5 + 0.5
    grain = rng.normal(0.0, noise_std, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] * (1.0 - 0.5 * furrow) + furrow_rgb[c] * (0.5 * furrow) + grain
    patch[:, :, 3] = 255
    sheet[uy:uy + 64, ux:ux + 64] = patch


def fill_fissure(sheet: np.ndarray, eyes: np.ndarray, ux: int, uy: int, seed: int) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    crack = np.abs(np.sin(xx * 0.28 + yy * 0.12)) < 0.35
    grain = rng.normal(0.0, 6.0, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    epatch = np.zeros((64, 64, 4), dtype=np.float32)
    base = (42, 34, 34)
    bone = (196, 190, 178)
    for c in range(3):
        patch[:, :, c] = np.where(crack, bone[c], base[c]) + grain
        epatch[:, :, c] = np.where(crack, bone[c], 0.0)
    patch[:, :, 3] = 255
    epatch[:, :, 3] = np.where(crack, 195.0, 0.0)
    sheet[uy:uy + 64, ux:ux + 64] = patch
    eyes[uy:uy + 64, ux:ux + 64] = epatch


def make_mangled_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_bark(sheet, 0, 0, (24, 22, 24), (10, 9, 10), 5.0, seed=6301)
    fill_bark(sheet, 64, 0, (46, 20, 22), (24, 10, 12), 6.0, seed=6302)
    fill_bark(sheet, 128, 0, (30, 26, 28), (14, 12, 14), 5.5, seed=6303)
    fill_fissure(sheet, eyes, 192, 0, seed=6304)
    save_rgba(ASSETS / "textures/entity/the_mangled.png", sheet)
    save_rgba(ASSETS / "textures/entity/the_mangled_eyes.png", eyes)


def make_lumen_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    rng = np.random.default_rng(7901)

    # 99%-light-absorbing ultra-dark matte obsidian-void (#040407)
    sheet[0:64, 0:64, 0] = 4 + rng.uniform(-1, 2, (64, 64))
    sheet[0:64, 0:64, 1] = 4 + rng.uniform(-1, 2, (64, 64))
    sheet[0:64, 0:64, 2] = 7 + rng.uniform(-1, 3, (64, 64))
    sheet[0:64, 0:64, 3] = 255

    # Jagged shadow mantle (#090A10)
    fill_bark(sheet, 64, 0, (9, 10, 16), (4, 4, 8), 2.0, seed=7902)

    # Multi-eye cluster emission: warm amber + pale cyan core
    yy, xx = np.mgrid[0:64, 0:64]
    dist = np.hypot(xx - 31.5, yy - 31.5)
    core = np.exp(-(dist ** 2) / 280.0)
    ring = (dist >= 16.0) & (dist <= 24.0)
    for c, (amber, cyan) in enumerate(zip((252, 212, 92), (178, 244, 232))):
        val = amber * (1.0 - 0.35 * core) + cyan * (0.35 * core)
        sheet[0:64, 128:192, c] = np.where(ring, val * 0.75, val)
        eyes[0:64, 128:192, c] = np.clip(val * 1.15, 0, 255)
    sheet[0:64, 128:192, 3] = 255
    eyes[0:64, 128:192, 3] = 240

    # Claws (#222430)
    fill_bark(sheet, 192, 0, (34, 36, 48), (18, 20, 28), 3.0, seed=7904)
    save_rgba(ASSETS / "textures/entity/lumen_of_darkness.png", sheet)
    save_rgba(ASSETS / "textures/entity/lumen_of_darkness_eyes.png", eyes)


def make_bystander_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    # Coat (#24262C)
    fill_bark(sheet, 0, 0, (36, 38, 44), (24, 26, 32), 4.0, seed=1611)
    # Shadow face/legs (#121318)
    fill_bark(sheet, 64, 0, (18, 19, 24), (10, 11, 15), 2.5, seed=1612)
    # Hazy lower hem: subtle vertical mist fade in bottom half of 64x64 tile
    yy, xx = np.mgrid[0:64, 0:64]
    rng = np.random.default_rng(1613)
    noise = rng.normal(0.0, 4.5, (64, 64))
    alpha = np.where(yy > 44, np.clip(245 - (yy - 44) * 5.0 + noise, 125, 255), 245)
    for c, base in enumerate((40, 42, 48)):
        sheet[0:64, 128:192, c] = base + noise
    sheet[0:64, 128:192, 3] = alpha
    save_rgba(ASSETS / "textures/entity/the_bystander.png", sheet)


def make_spawn_egg(name: str, base_rgb, spot_rgb, motif: str) -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0
    img[inside] = [*base_rgb, 255]
    img[inside & (dist > 0.72)] = [int(base_rgb[0] * 0.65), int(base_rgb[1] * 0.65), int(base_rgb[2] * 0.65), 255]

    if motif == "mangled":
        crack = inside & ((np.abs(xx - 7.5) <= 0.7) & (yy >= 4) & (yy <= 12) | ((np.abs(xx - yy + 0.5) < 0.7) & (yy >= 5) & (yy <= 10)))
        img[crack] = [*spot_rgb, 255]
    elif motif == "lumen":
        for px, py in ((6, 6), (9, 6), (7.5, 8.5), (5.5, 10), (9.5, 9.5)):
            dot = inside & (np.hypot(xx - px, yy - py) <= 0.85)
            img[dot] = [*spot_rgb, 255]
    elif motif == "bystander":
        band = inside & (np.abs(xx - 7.5) <= 1.2) & (yy >= 5) & (yy <= 12)
        img[band] = [*spot_rgb, 255]

    egg_id = f"{name}_spawn_egg"
    save_rgba(ASSETS / f"textures/item/monsters/{egg_id}.png", img)
    write_json(
        ASSETS / f"models/item/monsters/{egg_id}.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": f"noclip_backrooms:item/monsters/{egg_id}"}},
    )
    write_json(
        ASSETS / f"items/{egg_id}.json",
        {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/monsters/{egg_id}"}},
    )


def make_loot_tables():
    write_json(
        DATA / "loot_table/entities/the_mangled.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:black_filament",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:dread_crystal",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 1}}],
                        }
                    ],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/the_mangled",
        },
    )
    write_json(
        DATA / "loot_table/entities/lumen_of_darkness.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:shadow_mote",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:void_dust",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:silence_core",
                            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.25}],
                        }
                    ],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/lumen_of_darkness",
        },
    )
    write_json(
        DATA / "loot_table/entities/the_bystander.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:memory_sliver",
                            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.25}],
                        }
                    ],
                }
            ],
            "random_sequence": "noclip_backrooms:entities/the_bystander",
        },
    )


def update_sounds_json():
    path = ASSETS / "sounds.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    new_entries = {
        "entity.the_mangled.ambient": {
            "subtitle": "subtitles.noclip_backrooms.entity.the_mangled.ambient",
            "sounds": [{"name": "minecraft:entity.warden.ambient", "type": "event", "pitch": 0.45, "volume": 0.9}],
        },
        "entity.the_mangled.groan": {
            "subtitle": "subtitles.noclip_backrooms.entity.the_mangled.groan",
            "sounds": [{"name": "minecraft:entity.creaking.ambient", "type": "event", "pitch": 0.42, "volume": 1.15}],
        },
        "entity.the_mangled.snatch": {
            "subtitle": "subtitles.noclip_backrooms.entity.the_mangled.snatch",
            "sounds": [{"name": "minecraft:entity.warden.attack_impact", "type": "event", "pitch": 0.65, "volume": 1.1}],
        },
        "entity.the_mangled.stomp": {
            "subtitle": "subtitles.noclip_backrooms.entity.the_mangled.stomp",
            "sounds": [{"name": "minecraft:entity.ravager.step", "type": "event", "pitch": 0.48, "volume": 1.1}],
        },
        "entity.lumen_of_darkness.ambient": {
            "subtitle": "subtitles.noclip_backrooms.entity.lumen_of_darkness.ambient",
            "sounds": [{"name": "minecraft:entity.enderman.ambient", "type": "event", "pitch": 0.55, "volume": 0.7}],
        },
        "entity.lumen_of_darkness.lure": {
            "subtitle": "subtitles.noclip_backrooms.entity.lumen_of_darkness.lure",
            "sounds": [{"name": "minecraft:block.amethyst_block.chime", "type": "event", "pitch": 0.58, "volume": 0.85}],
        },
        "entity.lumen_of_darkness.pounce": {
            "subtitle": "subtitles.noclip_backrooms.entity.lumen_of_darkness.pounce",
            "sounds": [{"name": "minecraft:entity.phantom.bite", "type": "event", "pitch": 0.68, "volume": 1.0}],
        },
        "entity.lumen_of_darkness.reveal": {
            "subtitle": "subtitles.noclip_backrooms.entity.lumen_of_darkness.reveal",
            "sounds": [{"name": "minecraft:entity.enderman.scream", "type": "event", "pitch": 1.35, "volume": 0.9}],
        },
        "entity.the_bystander.whisper": {
            "subtitle": "subtitles.noclip_backrooms.entity.the_bystander.whisper",
            "sounds": [{"name": "minecraft:ambient.cave", "type": "event", "pitch": 1.2, "volume": 0.55}],
        },
        "entity.the_bystander.vanish": {
            "subtitle": "subtitles.noclip_backrooms.entity.the_bystander.vanish",
            "sounds": [{"name": "minecraft:entity.enderman.teleport", "type": "event", "pitch": 0.52, "volume": 0.5}],
        },
    }
    data.update(new_entries)
    write_json(path, data)


def main():
    make_mangled_textures()
    make_lumen_textures()
    make_bystander_textures()
    make_spawn_egg("the_mangled", (30, 26, 28), (192, 184, 170), "mangled")
    make_spawn_egg("lumen_of_darkness", (10, 10, 16), (246, 212, 92), "lumen")
    make_spawn_egg("the_bystander", (46, 48, 56), (18, 19, 24), "bystander")
    make_loot_tables()
    update_sounds_json()
    print("Generated Batch 3 textures, spawn eggs, loot tables, and sounds.json entries.")


if __name__ == "__main__":
    main()
