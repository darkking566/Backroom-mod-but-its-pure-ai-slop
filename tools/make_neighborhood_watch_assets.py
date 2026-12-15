"""Generate Neighborhood Watch (Watcher, Strider, Swimmer) textures, emissive eyes,
spawn eggs, loot tables, and sounds.json entries.

Run from repo root:
    python tools/make_neighborhood_watch_assets.py
"""
import json
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"


def save_rgba(path: Path, arr: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(path)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fill_sclera(sheet: np.ndarray, ux: int, uy: int, base_rgb, vein_rgb, seed: int) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, 6.5, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] + grain
    # Capillary veins branching across eyeball sclera
    veins = (
        (np.abs(np.sin(xx * 0.22 + yy * 0.14) + 0.35 * np.cos(xx * 0.41 - yy * 0.29)) < 0.09)
        | (np.abs(np.cos(xx * 0.17 - yy * 0.31) - 0.3 * np.sin(xx * 0.5 + yy * 0.19)) < 0.06)
    )
    for c in range(3):
        patch[veins, c] = patch[veins, c] * 0.35 + vein_rgb[c] * 0.65
    patch[:, :, 3] = 255
    sheet[uy:uy + 64, ux:ux + 64] = patch


def fill_organic(sheet: np.ndarray, ux: int, uy: int, base_rgb, streak_rgb, noise_std: float, seed: int, wet=False) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    grain = rng.normal(0.0, noise_std, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    fiber = np.sin(xx * 0.32 + yy * 0.09) * 0.5 + 0.5
    for c in range(3):
        patch[:, :, c] = base_rgb[c] * (1.0 - 0.3 * fiber) + streak_rgb[c] * (0.3 * fiber) + grain
    if wet:
        sheen = (np.sin(xx * 0.24 - yy * 0.24) > 0.78)
        patch[sheen, :3] = np.clip(patch[sheen, :3] + 34, 0, 255)
    patch[:, :, 3] = 255
    sheet[uy:uy + 64, ux:ux + 64] = patch


def fill_iris(sheet: np.ndarray, eyes: np.ndarray, ux: int, uy: int, iris_rgb, glow_rgb, seed: int) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    dx, dy = xx - 31.5, yy - 31.5
    ang = np.arctan2(dy, dx)
    radial = np.sin(ang * 24.0 + np.hypot(dx, dy) * 0.2) * 0.5 + 0.5
    grain = rng.normal(0.0, 5.0, (64, 64))

    patch = np.zeros((64, 64, 4), dtype=np.float32)
    epatch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = iris_rgb[c] * (0.68 + 0.45 * radial) + grain
        epatch[:, :, c] = glow_rgb[c] * (0.55 + 0.45 * radial)
    patch[:, :, 3] = 255
    epatch[:, :, 3] = 215
    sheet[uy:uy + 64, ux:ux + 64] = patch
    eyes[uy:uy + 64, ux:ux + 64] = epatch


def make_watcher_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_sclera(sheet, 0, 0, (192, 186, 170), (124, 34, 36), seed=9601)
    fill_organic(sheet, 64, 0, (112, 30, 32), (68, 18, 20), 7.0, seed=9602)
    fill_iris(sheet, eyes, 128, 0, (186, 148, 62), (242, 205, 108), seed=9603)
    fill_organic(sheet, 192, 0, (14, 12, 16), (26, 22, 28), 3.0, seed=9604)
    fill_organic(sheet, 0, 64, (92, 38, 42), (56, 20, 22), 7.5, seed=9605)
    save_rgba(ASSETS / "textures/entity/watch_watcher.png", sheet)
    save_rgba(ASSETS / "textures/entity/watch_watcher_eyes.png", eyes)


def make_strider_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_sclera(sheet, 0, 0, (186, 180, 166), (118, 30, 32), seed=9611)
    fill_organic(sheet, 64, 0, (78, 28, 30), (46, 16, 18), 7.5, seed=9612)
    fill_organic(sheet, 128, 0, (54, 36, 38), (34, 22, 24), 6.5, seed=9613)
    fill_iris(sheet, eyes, 192, 0, (192, 72, 56), (245, 96, 72), seed=9614)
    fill_organic(sheet, 0, 64, (14, 10, 12), (26, 18, 20), 3.0, seed=9615)
    save_rgba(ASSETS / "textures/entity/watch_strider.png", sheet)
    save_rgba(ASSETS / "textures/entity/watch_strider_eyes.png", eyes)


def make_swimmer_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_sclera(sheet, 0, 0, (172, 182, 174), (66, 98, 92), seed=9621)
    fill_organic(sheet, 64, 0, (48, 60, 62), (28, 38, 40), 6.0, seed=9622, wet=True)
    fill_organic(sheet, 128, 0, (62, 46, 52), (40, 28, 34), 6.5, seed=9623, wet=True)
    fill_iris(sheet, eyes, 192, 0, (92, 186, 138), (126, 236, 178), seed=9624)
    fill_organic(sheet, 0, 64, (10, 14, 16), (20, 26, 30), 2.5, seed=9625, wet=True)
    save_rgba(ASSETS / "textures/entity/watch_swimmer.png", sheet)
    save_rgba(ASSETS / "textures/entity/watch_swimmer_eyes.png", eyes)


def make_spawn_egg(name: str, base_rgb, spot_rgb, pupil_rgb) -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0
    img[inside] = [*base_rgb, 255]
    img[inside & (dist > 0.72)] = [int(base_rgb[0] * 0.65), int(base_rgb[1] * 0.65), int(base_rgb[2] * 0.65), 255]
    # Central staring eyeball motif on the egg
    eye_ring = inside & (np.hypot(xx - 7.5, yy - 7.5) <= 2.9)
    pupil = inside & (np.hypot(xx - 7.5, yy - 7.5) <= 1.3)
    img[eye_ring] = [*spot_rgb, 255]
    img[pupil] = [*pupil_rgb, 255]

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
        DATA / "loot_table/entities/watch_strider.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:watch_ocular_lens",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 1}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:long_limb_bone",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:rebar_fragment",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}],
                        }
                    ],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/watch_strider",
        },
    )
    write_json(
        DATA / "loot_table/entities/watch_swimmer.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:watch_ocular_lens",
                            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.45}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:rebar_fragment",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}],
                        }
                    ],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/watch_swimmer",
        },
    )


def update_sounds_json():
    path = ASSETS / "sounds.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    new_entries = {
        "watch_watcher.ambient": {
            "subtitle": "subtitles.noclip_backrooms.watch_watcher.ambient",
            "sounds": [{"name": "minecraft:block.beacon.ambient", "type": "event", "pitch": 0.45, "volume": 0.55}],
        },
        "watch_watcher.charge": {
            "subtitle": "subtitles.noclip_backrooms.watch_watcher.charge",
            "sounds": [{"name": "minecraft:block.beacon.power_select", "type": "event", "pitch": 0.65, "volume": 1.15}],
        },
        "watch_watcher.beam": {
            "subtitle": "subtitles.noclip_backrooms.watch_watcher.beam",
            "sounds": [{"name": "minecraft:entity.warden.sonic_boom", "type": "event", "pitch": 1.45, "volume": 0.9}],
        },
        "watch_strider.ambient": {
            "subtitle": "subtitles.noclip_backrooms.watch_strider.ambient",
            "sounds": [{"name": "minecraft:entity.spider.step", "type": "event", "pitch": 0.55, "volume": 0.85}],
        },
        "watch_strider.grab": {
            "subtitle": "subtitles.noclip_backrooms.watch_strider.grab",
            "sounds": [{"name": "minecraft:entity.warden.attack_impact", "type": "event", "pitch": 1.15, "volume": 1.0}],
        },
        "watch_strider.stun": {
            "subtitle": "subtitles.noclip_backrooms.watch_strider.stun",
            "sounds": [{"name": "minecraft:entity.iron_golem.damage", "type": "event", "pitch": 0.65, "volume": 0.95}],
        },
        "watch_strider.hurt": {
            "subtitle": "subtitles.noclip_backrooms.watch_strider.hurt",
            "sounds": [{"name": "minecraft:entity.husk.hurt", "type": "event", "pitch": 0.65, "volume": 0.9}],
        },
        "watch_strider.death": {
            "subtitle": "subtitles.noclip_backrooms.watch_strider.death",
            "sounds": [{"name": "minecraft:entity.warden.death", "type": "event", "pitch": 1.35, "volume": 0.85}],
        },
        "watch_swimmer.ambient": {
            "subtitle": "subtitles.noclip_backrooms.watch_swimmer.ambient",
            "sounds": [{"name": "minecraft:entity.squid.ambient", "type": "event", "pitch": 0.65, "volume": 0.85}],
        },
        "watch_swimmer.drag": {
            "subtitle": "subtitles.noclip_backrooms.watch_swimmer.drag",
            "sounds": [{"name": "minecraft:entity.player.splash.high_speed", "type": "event", "pitch": 0.75, "volume": 0.95}],
        },
        "watch_swimmer.hurt": {
            "subtitle": "subtitles.noclip_backrooms.watch_swimmer.hurt",
            "sounds": [{"name": "minecraft:entity.squid.hurt", "type": "event", "pitch": 0.65, "volume": 0.9}],
        },
        "watch_swimmer.death": {
            "subtitle": "subtitles.noclip_backrooms.watch_swimmer.death",
            "sounds": [{"name": "minecraft:entity.squid.death", "type": "event", "pitch": 0.6, "volume": 0.9}],
        },
    }
    data.update(new_entries)
    write_json(path, data)


def main():
    make_watcher_textures()
    make_strider_textures()
    make_swimmer_textures()
    make_spawn_egg("watch_watcher", (175, 168, 152), (218, 178, 76), (18, 14, 20))
    make_spawn_egg("watch_strider", (132, 52, 52), (222, 86, 68), (18, 12, 14))
    make_spawn_egg("watch_swimmer", (86, 108, 108), (104, 214, 158), (12, 18, 22))
    make_loot_tables()
    update_sounds_json()
    print("Generated all Neighborhood Watch textures, eggs, loot tables, and sounds.json entries.")


if __name__ == "__main__":
    main()
