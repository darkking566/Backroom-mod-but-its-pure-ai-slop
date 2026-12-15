"""Generate Level 9 Batch 5 (Nightwood Critter, Franken-Spider, Jack-O-Lantern, Jovial)
textures, emissive eyes, spawn eggs, loot tables, and sounds.json entries.

Run from repo root:
    python tools/make_level9_batch5_assets.py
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


def fill_patterned(sheet: np.ndarray, ux: int, uy: int, base_rgb, alt_rgb, freq_x: float, freq_y: float, noise_std: float, seed: int) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    pat = np.sin(xx * freq_x + np.cos(yy * freq_y) * 1.2) * 0.5 + 0.5
    grain = rng.normal(0.0, noise_std, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] * (1.0 - 0.35 * pat) + alt_rgb[c] * (0.35 * pat) + grain
    patch[:, :, 3] = 255
    sheet[uy:uy + 64, ux:ux + 64] = patch


def fill_glow_tile(sheet: np.ndarray, eyes: np.ndarray, ux: int, uy: int, base_rgb, glow_rgb, alpha: float = 230.0) -> None:
    yy, xx = np.mgrid[0:64, 0:64]
    grad = np.clip(1.0 - np.hypot(xx - 31.5, yy - 31.5) / 48.0, 0.3, 1.0)
    for c in range(3):
        sheet[uy:uy + 64, ux:ux + 64, c] = base_rgb[c] * (0.65 + 0.35 * grad)
        eyes[uy:uy + 64, ux:ux + 64, c] = glow_rgb[c] * (0.75 + 0.25 * grad)
    sheet[uy:uy + 64, ux:ux + 64, 3] = 255
    eyes[uy:uy + 64, ux:ux + 64, 3] = alpha


def make_nightwood_critter_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patterned(sheet, 0, 0, (36, 38, 44), (22, 24, 30), 0.35, 0.25, 4.0, 501)
    fill_patterned(sheet, 64, 0, (62, 64, 68), (46, 48, 52), 0.4, 0.3, 3.5, 502)
    fill_glow_tile(sheet, eyes, 128, 0, (186, 204, 224), (210, 228, 248), 185.0)
    save_rgba(ASSETS / "textures/entity/nightwood_critter.png", sheet)
    save_rgba(ASSETS / "textures/entity/nightwood_critter_eyes.png", eyes)


def make_franken_spider_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patterned(sheet, 0, 0, (42, 36, 42), (24, 20, 24), 0.28, 0.28, 5.0, 3901)
    fill_patterned(sheet, 64, 0, (108, 62, 62), (68, 36, 36), 0.45, 0.15, 5.5, 3902)
    fill_glow_tile(sheet, eyes, 128, 0, (86, 218, 108), (112, 250, 140), 215.0)
    fill_glow_tile(sheet, eyes, 192, 0, (230, 72, 62), (255, 96, 82), 230.0)
    save_rgba(ASSETS / "textures/entity/franken_spider.png", sheet)
    save_rgba(ASSETS / "textures/entity/franken_spider_eyes.png", eyes)


def make_jack_o_lantern_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patterned(sheet, 0, 0, (36, 28, 26), (22, 17, 16), 0.32, 0.22, 4.5, 3101)
    fill_patterned(sheet, 64, 0, (212, 102, 24), (168, 72, 14), 0.50, 0.08, 4.0, 3102)
    fill_patterned(sheet, 128, 0, (46, 62, 34), (28, 40, 20), 0.38, 0.35, 4.5, 3103)
    fill_glow_tile(sheet, eyes, 192, 0, (255, 196, 46), (255, 220, 78), 245.0)
    save_rgba(ASSETS / "textures/entity/jack_o_lantern.png", sheet)
    save_rgba(ASSETS / "textures/entity/jack_o_lantern_eyes.png", eyes)


def make_jovial_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)
    fill_patterned(sheet, 0, 0, (194, 158, 46), (156, 122, 32), 0.42, 0.38, 4.0, 3501)
    fill_patterned(sheet, 64, 0, (164, 42, 56), (118, 26, 38), 0.36, 0.36, 4.5, 3502)
    fill_patterned(sheet, 128, 0, (232, 226, 216), (206, 198, 186), 0.20, 0.20, 3.0, 3503)
    fill_glow_tile(sheet, eyes, 192, 0, (38, 16, 18), (242, 72, 92), 210.0)
    save_rgba(ASSETS / "textures/entity/jovial.png", sheet)
    save_rgba(ASSETS / "textures/entity/jovial_eyes.png", eyes)


def make_spawn_egg(name: str, base_rgb, spot_rgb, motif: str) -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0
    img[inside] = [*base_rgb, 255]
    img[inside & (dist > 0.72)] = [int(base_rgb[0] * 0.65), int(base_rgb[1] * 0.65), int(base_rgb[2] * 0.65), 255]

    if motif == "critter":
        for px, py in ((6.2, 6.2), (8.8, 6.2)):
            dot = inside & (np.hypot(xx - px, yy - py) <= 0.9)
            img[dot] = [*spot_rgb, 255]
    elif motif == "spider":
        cross = inside & (((np.abs(xx - 7.5) <= 1.1) & (yy >= 4) & (yy <= 12)) | ((np.abs(yy - 8) <= 0.9) & (xx >= 5) & (xx <= 10)))
        img[cross] = [*spot_rgb, 255]
    elif motif == "jack":
        grin = inside & (((np.abs(xx - 6) <= 0.8) & (np.abs(yy - 6) <= 0.8)) | ((np.abs(xx - 9) <= 0.8) & (np.abs(yy - 6) <= 0.8)) | ((np.abs(yy - 9.5) <= 0.8) & (xx >= 5.5) & (xx <= 9.5)))
        img[grin] = [*spot_rgb, 255]
    elif motif == "jovial":
        smile = inside & ((np.abs(np.hypot(xx - 7.5, yy - 7.5) - 2.3) <= 0.65) & (yy >= 7.5) | (np.hypot(xx - 6.3, yy - 6.0) <= 0.75) | (np.hypot(xx - 8.7, yy - 6.0) <= 0.75))
        img[smile] = [*spot_rgb, 255]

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
        DATA / "loot_table/entities/nightwood_critter.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:dry_soil_herbs", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:bone_fragment", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/nightwood_critter",
        },
    )
    write_json(
        DATA / "loot_table/entities/franken_spider.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:spiral_chitin", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:morph_gland"}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:toxic_spore_sac"}],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/franken_spider",
        },
    )
    write_json(
        DATA / "loot_table/entities/jack_o_lantern.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:fire_salt", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:ash_residue", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:thermal_core", "conditions": [{"condition": "minecraft:random_chance", "chance": 0.30}]}],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/jack_o_lantern",
        },
    )
    write_json(
        DATA / "loot_table/entities/jovial.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:party_balloon_rubber", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:yellow_party_hide"}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:smiley_patch", "conditions": [{"condition": "minecraft:random_chance", "chance": 0.30}]}],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/jovial",
        },
    )


def update_sounds_json():
    path = ASSETS / "sounds.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    new_entries = {
        "entity.franken_spider.ambient": {
            "subtitle": "subtitles.noclip_backrooms.entity.franken_spider.ambient",
            "sounds": [{"name": "minecraft:entity.spider.ambient", "type": "event", "pitch": 0.62, "volume": 0.9}],
        },
        "entity.franken_spider.bite": {
            "subtitle": "subtitles.noclip_backrooms.entity.franken_spider.bite",
            "sounds": [{"name": "minecraft:entity.spider.hurt", "type": "event", "pitch": 0.55, "volume": 1.0}],
        },
        "entity.franken_spider.sizzle": {
            "subtitle": "subtitles.noclip_backrooms.entity.franken_spider.sizzle",
            "sounds": [{"name": "minecraft:block.fire.extinguish", "type": "event", "pitch": 0.85, "volume": 1.1}],
        },
        "entity.franken_spider.hurt": {
            "subtitle": "subtitles.noclip_backrooms.entity.franken_spider.hurt",
            "sounds": [{"name": "minecraft:entity.spider.hurt", "type": "event", "pitch": 0.72, "volume": 0.95}],
        },
        "entity.jack_o_lantern.ambient": {
            "subtitle": "subtitles.noclip_backrooms.entity.jack_o_lantern.ambient",
            "sounds": [{"name": "minecraft:block.campfire.crackle", "type": "event", "pitch": 0.85, "volume": 0.9}],
        },
        "entity.jack_o_lantern.charge": {
            "subtitle": "subtitles.noclip_backrooms.entity.jack_o_lantern.charge",
            "sounds": [{"name": "minecraft:entity.blaze.ambient", "type": "event", "pitch": 0.75, "volume": 1.0}],
        },
        "entity.jack_o_lantern.burst": {
            "subtitle": "subtitles.noclip_backrooms.entity.jack_o_lantern.burst",
            "sounds": [{"name": "minecraft:item.firecharge.use", "type": "event", "pitch": 0.88, "volume": 1.1}],
        },
        "entity.jack_o_lantern.hurt": {
            "subtitle": "subtitles.noclip_backrooms.entity.jack_o_lantern.hurt",
            "sounds": [{"name": "minecraft:block.wood.hit", "type": "event", "pitch": 0.75, "volume": 0.9}],
        },
        "entity.jovial.giggle": {
            "subtitle": "subtitles.noclip_backrooms.entity.jovial.giggle",
            "sounds": [{"name": "minecraft:entity.witch.celebrate", "type": "event", "pitch": 1.45, "volume": 0.85}],
        },
        "entity.jovial.skip": {
            "subtitle": "subtitles.noclip_backrooms.entity.jovial.skip",
            "sounds": [{"name": "minecraft:block.amethyst_block.chime", "type": "event", "pitch": 1.25, "volume": 0.65}],
        },
        "entity.jovial.strike": {
            "subtitle": "subtitles.noclip_backrooms.entity.jovial.strike",
            "sounds": [{"name": "minecraft:entity.player.attack.crit", "type": "event", "pitch": 1.15, "volume": 0.95}],
        },
        "entity.jovial.hurt": {
            "subtitle": "subtitles.noclip_backrooms.entity.jovial.hurt",
            "sounds": [{"name": "minecraft:entity.witch.hurt", "type": "event", "pitch": 1.25, "volume": 0.85}],
        },
    }
    data.update(new_entries)
    write_json(path, data)


def main():
    make_nightwood_critter_textures()
    make_franken_spider_textures()
    make_jack_o_lantern_textures()
    make_jovial_textures()
    make_spawn_egg("nightwood_critter", (38, 40, 48), (192, 210, 232), "critter")
    make_spawn_egg("franken_spider", (42, 36, 42), (96, 224, 118), "spider")
    make_spawn_egg("jack_o_lantern", (206, 98, 24), (255, 206, 58), "jack")
    make_spawn_egg("jovial", (196, 160, 48), (168, 42, 56), "jovial")
    make_loot_tables()
    update_sounds_json()
    print("Generated Batch 5 textures, spawn eggs, loot tables, and sounds.json entries.")


if __name__ == "__main__":
    main()
