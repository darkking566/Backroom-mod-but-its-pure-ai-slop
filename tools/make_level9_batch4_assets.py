"""Generate Level 9 Batch 4 (Transporter, Warning Kite, Predatory Door)
textures, emissive eyes, spawn eggs, loot tables, and sounds.json entries.

Run from repo root:
    python tools/make_level9_batch4_assets.py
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


def fill_cloth(sheet: np.ndarray, ux: int, uy: int, base_rgb, streak_rgb, noise_std: float, seed: int, dirty_bottom=False) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    weave = np.sin(xx * 0.5) * np.cos(yy * 0.5) * 0.5 + 0.5
    grain = rng.normal(0.0, noise_std, (64, 64))
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = base_rgb[c] * (1.0 - 0.25 * weave) + streak_rgb[c] * (0.25 * weave) + grain
    if dirty_bottom:
        dirt = np.clip((yy - 36.0) / 28.0, 0.0, 1.0)
        for c, dr in enumerate((38, 32, 28)):
            patch[:, :, c] = patch[:, :, c] * (1.0 - 0.55 * dirt) + dr * (0.55 * dirt)
    patch[:, :, 3] = 255
    sheet[uy:uy + 64, ux:ux + 64] = patch


def make_transporter_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    eyes = np.zeros((256, 256, 4), dtype=np.float32)

    # Light-absorbing matte void-black trench coat
    fill_cloth(sheet, 0, 0, (4, 4, 7), (9, 9, 13), 1.5, seed=1301)
    # Dirtied worn coat hem
    fill_cloth(sheet, 64, 0, (8, 8, 12), (16, 15, 18), 2.5, seed=1302, dirty_bottom=True)

    # Stark pale sclera ring framing pitch-black iris/pupil
    yy, xx = np.mgrid[0:64, 0:64]
    rng = np.random.default_rng(1303)
    noise = rng.normal(0.0, 3.0, (64, 64))
    for c, v in enumerate((218, 220, 224)):
        sheet[0:64, 128:192, c] = v + noise
        eyes[0:64, 128:192, c] = 190
    sheet[0:64, 128:192, 3] = 255
    eyes[0:64, 128:192, 3] = 165

    save_rgba(ASSETS / "textures/entity/transporter.png", sheet)
    save_rgba(ASSETS / "textures/entity/transporter_eyes.png", eyes)


def make_warning_kite_textures():
    sheet = np.zeros((256, 256, 4), dtype=np.float32)
    # Bright retro nylon colors + checkered micro-grid weave
    fill_cloth(sheet, 0, 0, (218, 58, 56), (186, 42, 42), 3.0, seed=2201)
    fill_cloth(sheet, 64, 0, (238, 198, 52), (206, 166, 38), 3.0, seed=2202)
    fill_cloth(sheet, 128, 0, (58, 144, 226), (42, 114, 192), 3.0, seed=2203)
    fill_cloth(sheet, 192, 0, (236, 236, 240), (208, 212, 218), 2.5, seed=2204)
    fill_cloth(sheet, 0, 64, (140, 146, 156), (98, 104, 112), 4.0, seed=2205)
    save_rgba(ASSETS / "textures/entity/warning_kite.png", sheet)


def make_predatory_door_textures():
    """Build 512x512 (8x of 64x64 logical BoxRig UVs) using real l9_front_door_top/bottom textures."""
    scale = 8
    sheet = np.zeros((64 * scale, 64 * scale, 4), dtype=np.float32)

    def paint_door_panel(ux: int, uy: int, src_path: Path):
        src = np.array(Image.open(src_path).convert("RGBA"), dtype=np.float32)
        if src.shape[0] != 128 or src.shape[1] != 128:
            src = np.array(Image.open(src_path).convert("RGBA").resize((128, 128), Image.NEAREST), dtype=np.float32)
        # Box (16 x 16 x 3) with BoxRig/Minecraft UV layout at uv=[ux, uy], unit=scale(8):
        # Front (-Z): [ux+3 .. ux+19, uy+3 .. uy+19] = 128x128
        # Back  (+Z): [ux+22 .. ux+38, uy+3 .. uy+19] = 128x128 flipped horizontally
        # Left  (+X): [ux .. ux+3, uy+3 .. uy+19] = 24x128
        # Right (-X): [ux+19 .. ux+22, uy+3 .. uy+19] = 24x128
        # Top/Bottom: [ux+3 .. ux+35, uy .. uy+3] = 256x24
        x0, y0 = ux * scale, uy * scale
        d = 3 * scale  # 24px door thickness
        w = 16 * scale  # 128px door width/height
        sheet[y0 + d:y0 + d + w, x0 + d:x0 + d + w] = src
        sheet[y0 + d:y0 + d + w, x0 + 2 * d + w:x0 + 2 * d + 2 * w] = np.fliplr(src)
        left_edge = np.repeat(src[:, 0:3, :], d // 3, axis=1)
        right_edge = np.repeat(src[:, -3:, :], d // 3, axis=1)
        sheet[y0 + d:y0 + d + w, x0:x0 + d] = left_edge
        sheet[y0 + d:y0 + d + w, x0 + d + w:x0 + 2 * d + w] = right_edge
        top_edge = np.repeat(src[0:3, :, :], d // 3, axis=0)
        sheet[y0:y0 + d, x0 + d:x0 + d + w] = top_edge
        sheet[y0:y0 + d, x0 + d + w:x0 + d + 2 * w] = top_edge

    paint_door_panel(0, 0, ASSETS / "textures/block/level9/l9_front_door_top.png")
    paint_door_panel(0, 20, ASSETS / "textures/block/level9/l9_front_door_bottom.png")

    # Dark sinewy inner flesh (uv=[40, 0] -> x=320..512, y=0..192) & splintered bone fangs (uv=[40, 24])
    yy, xx = np.mgrid[0:192, 0:192]
    rng = np.random.default_rng(905)
    flesh_noise = rng.normal(0.0, 5.5, (192, 192))
    sinew = np.sin(xx * 0.18 + np.sin(yy * 0.14) * 1.5) * 0.5 + 0.5
    flesh = np.zeros((192, 192, 4), dtype=np.float32)
    for c, b, s in ((0, 42, 22), (1, 12, 6), (2, 16, 8)):
        flesh[:, :, c] = b * (1.0 - 0.4 * sinew) + s * (0.4 * sinew) + flesh_noise
    flesh[:, :, 3] = 255
    sheet[0:192, 320:512] = flesh

    fang_noise = rng.normal(0.0, 6.0, (192, 192))
    grain = np.sin(yy * 0.25 + np.sin(xx * 0.12)) * 0.5 + 0.5
    fang = np.zeros((192, 192, 4), dtype=np.float32)
    for c, b, d in ((0, 204, 152), (1, 188, 136), (2, 166, 114)):
        fang[:, :, c] = b * (1.0 - 0.35 * grain) + d * (0.35 * grain) + fang_noise
    fang[:, :, 3] = 255
    sheet[192:384, 320:512] = fang

    save_rgba(ASSETS / "textures/entity/predatory_door.png", sheet)


def make_spawn_egg(name: str, base_rgb, accent_rgb, motif: str) -> None:
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.3 + (yy - 3) * 0.25, 5.3 - (yy - 8) * 0.35)
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    inside = dist <= 1.0
    img[inside] = [*base_rgb, 255]
    img[inside & (dist > 0.72)] = [int(base_rgb[0] * 0.65), int(base_rgb[1] * 0.65), int(base_rgb[2] * 0.65), 255]

    if motif == "transporter":
        sclera = inside & (np.hypot(xx - 7.5, yy - 7.5) <= 2.3)
        pupil = inside & (np.hypot(xx - 7.5, yy - 7.5) <= 1.1)
        img[sclera] = [*accent_rgb, 255]
        img[pupil] = [8, 8, 12, 255]
    elif motif == "kite":
        diamond = inside & ((np.abs(xx - 7.5) + np.abs(yy - 7.8)) <= 3.1)
        img[diamond] = [*accent_rgb, 255]
    elif motif == "door":
        frame = inside & (np.abs(xx - 7.5) <= 2.1) & (yy >= 4) & (yy <= 12)
        knob = inside & (np.hypot(xx - 8.7, yy - 8.5) <= 0.7)
        img[frame] = [*accent_rgb, 255]
        img[knob] = [180, 145, 70, 255]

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
        DATA / "loot_table/entities/transporter.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:worn_suit_cloth",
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
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:noclip_shard",
                            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.20}],
                        }
                    ],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/transporter",
        },
    )
    write_json(
        DATA / "loot_table/entities/warning_kite.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:synthetic_fabric"}],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:thin_wire"}],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/warning_kite",
        },
    )
    write_json(
        DATA / "loot_table/entities/predatory_door.json",
        {
            "type": "minecraft:entity",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:rotten_wood_strip",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}],
                        }
                    ],
                },
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:grasping_tendon"}],
                },
                {
                    "rolls": 1,
                    "entries": [
                        {
                            "type": "minecraft:item",
                            "name": "noclip_backrooms:rusty_nail",
                            "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}],
                        }
                    ],
                },
            ],
            "random_sequence": "noclip_backrooms:entities/predatory_door",
        },
    )


def update_sounds_json():
    path = ASSETS / "sounds.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    new_entries = {
        "entity.transporter.ambient": {
            "subtitle": "subtitles.noclip_backrooms.entity.transporter.ambient",
            "sounds": [{"name": "minecraft:block.portal.ambient", "type": "event", "pitch": 0.55, "volume": 0.65}],
        },
        "entity.transporter.lock": {
            "subtitle": "subtitles.noclip_backrooms.entity.transporter.lock",
            "sounds": [{"name": "minecraft:entity.enderman.stare", "type": "event", "pitch": 0.72, "volume": 0.8}],
        },
        "entity.transporter.clip": {
            "subtitle": "subtitles.noclip_backrooms.entity.transporter.clip",
            "sounds": [{"name": "minecraft:entity.enderman.teleport", "type": "event", "pitch": 0.45, "volume": 1.15}],
        },
        "entity.transporter.hurt": {
            "subtitle": "subtitles.noclip_backrooms.entity.transporter.hurt",
            "sounds": [{"name": "minecraft:entity.enderman.hurt", "type": "event", "pitch": 0.68, "volume": 0.9}],
        },
        "entity.warning_kite.cheer": {
            "subtitle": "subtitles.noclip_backrooms.entity.warning_kite.cheer",
            "sounds": [{"name": "minecraft:entity.allay.ambient_without_item", "type": "event", "pitch": 1.35, "volume": 0.85}],
        },
        "entity.warning_kite.flutter": {
            "subtitle": "subtitles.noclip_backrooms.entity.warning_kite.flutter",
            "sounds": [{"name": "minecraft:entity.phantom.flap", "type": "event", "pitch": 1.45, "volume": 0.45}],
        },
        "entity.warning_kite.pop": {
            "subtitle": "subtitles.noclip_backrooms.entity.warning_kite.pop",
            "sounds": [{"name": "minecraft:entity.firework_rocket.twinkle", "type": "event", "pitch": 1.15, "volume": 0.9}],
        },
        "entity.predatory_door.creak": {
            "subtitle": "subtitles.noclip_backrooms.entity.predatory_door.creak",
            "sounds": [{"name": "minecraft:block.wooden_door.open", "type": "event", "pitch": 0.52, "volume": 0.95}],
        },
        "entity.predatory_door.snap": {
            "subtitle": "subtitles.noclip_backrooms.entity.predatory_door.snap",
            "sounds": [{"name": "minecraft:entity.evoker_fangs.attack", "type": "event", "pitch": 0.72, "volume": 1.15}],
        },
        "entity.predatory_door.hurt": {
            "subtitle": "subtitles.noclip_backrooms.entity.predatory_door.hurt",
            "sounds": [{"name": "minecraft:block.wood.break", "type": "event", "pitch": 0.78, "volume": 0.95}],
        },
    }
    data.update(new_entries)
    write_json(path, data)


def main():
    make_transporter_textures()
    make_warning_kite_textures()
    make_predatory_door_textures()
    make_spawn_egg("transporter", (14, 14, 20), (222, 224, 230), "transporter")
    make_spawn_egg("warning_kite", (218, 66, 62), (238, 198, 56), "kite")
    make_spawn_egg("predatory_door", (62, 74, 64), (38, 22, 24), "door")
    make_loot_tables()
    print("Generated Batch 4 textures, spawn eggs, and loot tables (audio managed by make_level9_entities_audio.py).")


if __name__ == "__main__":
    main()
