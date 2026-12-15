"""Generate textures, models, and blockstates for Entity 35 (Light Guide) and Object 69 (Xenon Marble).

Run from repo root (rerunnable, deterministic):
    ~/miniconda3/python tools/make_light_guide_assets.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"


def save_rgba(path: Path, arr: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(path)


def save_rgb(path: Path, arr: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").save(path)


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def paint_quadrant(sheet: np.ndarray, qx: int, qy: int, rgb_lo, rgb_hi, alpha=235, seed=0) -> None:
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:64, 0:64]
    wave = 0.5 + 0.5 * np.sin(xx * 0.25 + yy * 0.18) * np.cos((xx - yy) * 0.15)
    grain = rng.normal(0.0, 0.08, (64, 64))
    t = np.clip(wave * 0.75 + 0.15 + grain, 0.0, 1.0)
    patch = np.zeros((64, 64, 4), dtype=np.float32)
    for c in range(3):
        patch[:, :, c] = rgb_lo[c] * (1.0 - t) + rgb_hi[c] * t
    patch[:, :, 3] = alpha
    sheet[qy:qy + 64, qx:qx + 64] = patch


def make_entity_textures() -> None:
    # Base texture (muted crystal cyan-blue)
    base = np.zeros((128, 128, 4), dtype=np.float32)
    paint_quadrant(base, 0, 0, (190, 248, 245), (245, 255, 255), alpha=250, seed=1)
    paint_quadrant(base, 64, 0, (70, 210, 200), (140, 245, 235), alpha=235, seed=2)
    paint_quadrant(base, 0, 64, (45, 165, 195), (100, 220, 235), alpha=220, seed=3)
    paint_quadrant(base, 64, 64, (95, 235, 215), (175, 255, 245), alpha=235, seed=4)
    save_rgba(ASSETS / "textures/entity/light_guide.png", base)

    # Full-bright EyesLayer sheets per emotional/guidance mode
    palettes = {
        "cyan": [
            ((210, 255, 252), (255, 255, 255), 255),
            ((75, 232, 212), (165, 255, 245), 240),
            ((40, 185, 210), (110, 240, 250), 210),
            ((110, 250, 228), (205, 255, 248), 245),
        ],
        "gold": [
            ((255, 248, 215), (255, 255, 245), 255),
            ((245, 212, 95), (255, 240, 165), 245),
            ((120, 220, 195), (235, 220, 130), 215),
            ((255, 226, 122), (255, 248, 190), 245),
        ],
        "warn": [
            ((255, 225, 195), (255, 248, 230), 255),
            ((245, 92, 48), (255, 155, 85), 245),
            ((210, 58, 36), (255, 118, 66), 225),
            ((255, 128, 64), (255, 196, 120), 245),
        ],
        "disturbed": [
            ((242, 240, 255), (255, 255, 255), 255),
            ((196, 190, 248), (235, 232, 255), 230),
            ((150, 165, 225), (205, 210, 250), 195),
            ((215, 212, 255), (248, 246, 255), 235),
        ],
    }
    for mode, quads in palettes.items():
        sheet = np.zeros((128, 128, 4), dtype=np.float32)
        coords = [(0, 0), (64, 0), (0, 64), (64, 64)]
        for i, ((qx, qy), (lo, hi, a)) in enumerate(zip(coords, quads)):
            paint_quadrant(sheet, qx, qy, lo, hi, alpha=a, seed=10 + i)
        save_rgba(ASSETS / f"textures/entity/light_guide_glow_{mode}.png", sheet)


def make_spawn_egg() -> None:
    # 16x16 spawn egg: dark slate cavern shell with glowing blue-green xenon flecks
    img = np.zeros((16, 16, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    cx, cy = 7.5, 8.2
    rx = np.where(yy < 8, 4.4 + (yy - 3) * 0.25, 5.4 - (yy - 8) * 0.35)
    inside = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2 <= 1.0
    shell = np.array([28, 52, 62, 255], dtype=np.float32)
    edge = np.array([16, 30, 38, 255], dtype=np.float32)
    glow = np.array([68, 235, 215, 255], dtype=np.float32)
    core = np.array([210, 255, 250, 255], dtype=np.float32)

    img[inside] = shell
    # Darken outer border of egg
    dist = ((xx - cx) / np.maximum(rx, 1.5)) ** 2 + ((yy - cy) / 6.2) ** 2
    img[inside & (dist > 0.72)] = edge
    # Glowing xenon spots
    for sx, sy, r, col in [(7.5, 7.5, 2.2, glow), (7.2, 7.0, 1.1, core), (5.5, 10.5, 1.2, glow), (9.8, 5.4, 1.1, glow)]:
        spot = ((xx - sx) ** 2 + (yy - sy) ** 2 <= r ** 2) & inside
        img[spot] = col

    save_rgba(ASSETS / "textures/item/monsters/light_guide_spawn_egg.png", img)
    write_json(
        ASSETS / "models/item/monsters/light_guide_spawn_egg.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/monsters/light_guide_spawn_egg"}},
    )
    write_json(
        ASSETS / "items/light_guide_spawn_egg.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/monsters/light_guide_spawn_egg"}},
    )


def paint_xenon_orb(canvas: np.ndarray, cx: float, cy: float, radius: float) -> None:
    h, w, _ = canvas.shape
    yy, xx = np.mgrid[0:h, 0:w]
    dx = xx - cx
    dy = yy - cy
    r = np.sqrt(dx * dx + dy * dy) / radius
    inside = r <= 1.0

    # Deep crystal rim -> electric xenon blue -> bright cyan-white singularity core
    t_core = np.exp(-((r * 2.1) ** 2))
    rim = np.clip((r - 0.65) / 0.35, 0.0, 1.0)
    # Specular highlight upper-left
    hx = (xx - (cx - radius * 0.34)) / (radius * 0.28)
    hy = (yy - (cy - radius * 0.34)) / (radius * 0.28)
    spec = np.exp(-(hx * hx + hy * hy))

    col = np.zeros((h, w, 4), dtype=np.float32)
    col[:, :, 0] = 28 + 150 * t_core + 215 * spec * 0.65 - 12 * rim
    col[:, :, 1] = 158 + 85 * t_core + 95 * spec * 0.65 - 65 * rim
    col[:, :, 2] = 235 + 20 * t_core + 20 * spec * 0.65 - 55 * rim
    col[:, :, 3] = 255
    # Subtle outline
    outline = (r > 0.90) & inside
    col[outline, :3] *= 0.45
    canvas[inside] = np.clip(col[inside], 0, 255)


def make_xenon_marble_items() -> None:
    # 1. Unsealed Xenon Marble (64x64)
    orb = np.zeros((64, 64, 4), dtype=np.float32)
    yy, xx = np.mgrid[0:64, 0:64]
    halo = np.exp(-(((xx - 31.5) ** 2 + (yy - 31.5) ** 2) / (25.0 ** 2)))
    orb[:, :, 0] = 35
    orb[:, :, 1] = 210
    orb[:, :, 2] = 255
    orb[:, :, 3] = halo * 75.0
    paint_xenon_orb(orb, 31.5, 31.5, 19.5)
    save_rgba(ASSETS / "textures/item/xenon_marble.png", orb)

    write_json(
        ASSETS / "models/item/xenon_marble.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/xenon_marble"}},
    )
    write_json(
        ASSETS / "items/xenon_marble.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/xenon_marble"}},
    )

    # 2. Sealed Xenon Marble in Almond Water Vial (64x64)
    vial = np.zeros((64, 64, 4), dtype=np.float32)
    # Cork & neck
    cork = (xx >= 25) & (xx <= 38) & (yy >= 6) & (yy <= 13)
    vial[cork] = [145, 108, 72, 255]
    vial[cork & ((xx == 25) | (xx == 38) | (yy == 6))] = [95, 68, 42, 255]

    neck = (xx >= 23) & (xx <= 40) & (yy >= 13) & (yy <= 21)
    vial[neck] = [185, 228, 240, 155]
    # Glass bottle body
    body = ((xx >= 15) & (xx <= 48) & (yy >= 21) & (yy <= 56)) & (
        ((xx >= 17) & (xx <= 46) & (yy >= 23) & (yy <= 54)) | (((xx - 31.5) ** 2 + (yy - 38.5) ** 2) <= 18.5 ** 2)
    )
    # Rounded flask silhouette
    flask = (((xx - 31.5) ** 2 + (yy - 39.5) ** 2) <= 19.5 ** 2) | ((xx >= 24) & (xx <= 39) & (yy >= 14) & (yy <= 26))
    # Almond water fill inside lower 75% of flask
    liquid = flask & (yy >= 27) & ((((xx - 31.5) ** 2 + (yy - 39.5) ** 2) <= 17.5 ** 2))
    vial[flask] = [175, 222, 238, 130]
    vial[liquid] = [185, 215, 200, 195]
    # Suspended glowing marble inside the liquid
    paint_xenon_orb(vial, 31.5, 41.5, 11.5)
    # Glass specular edge highlight
    glass_edge = flask & (
        ((((xx - 31.5) ** 2 + (yy - 39.5) ** 2) >= 17.8 ** 2) & (yy >= 22))
        | ((xx <= 25) & (yy >= 14) & (yy <= 26))
        | ((xx >= 38) & (yy >= 14) & (yy <= 26))
    )
    vial[glass_edge] = [215, 245, 255, 220]
    glint = (xx >= 19) & (xx <= 22) & (yy >= 32) & (yy <= 44) & flask
    vial[glint] = [245, 255, 255, 210]

    save_rgba(ASSETS / "textures/item/xenon_marble_sealed.png", vial)
    write_json(
        ASSETS / "models/item/xenon_marble_sealed.json",
        {"parent": "minecraft:item/generated", "textures": {"layer0": "noclip_backrooms:item/xenon_marble_sealed"}},
    )
    write_json(
        ASSETS / "items/xenon_marble_sealed.json",
        {"model": {"type": "minecraft:model", "model": "noclip_backrooms:item/xenon_marble_sealed"}},
    )


def make_stream_block_assets() -> None:
    # 64x64 atlas for l8_xenon_marble block:
    #   Left half (0..32, 0..64): wet dark limestone pebbles
    #   Right half (32..64, 0..64): luminous xenon crystal marble surface
    rng = np.random.default_rng(3569)
    tex = np.zeros((64, 64, 3), dtype=np.float32)
    yy, xx = np.mgrid[0:64, 0:64]

    # Pebble stone grain on left half
    noise = rng.normal(0.0, 9.0, (64, 64))
    tex[:, :32, 0] = 68 + noise[:, :32]
    tex[:, :32, 1] = 74 + noise[:, :32]
    tex[:, :32, 2] = 78 + noise[:, :32]

    # Glowing xenon crystal surface on right half (tileable crystal gradient)
    wave = 0.5 + 0.5 * np.sin((xx[:, 32:] - 48) * 0.28) * np.cos((yy[:, 32:] - 32) * 0.28)
    tex[:, 32:, 0] = 55 + 145 * wave
    tex[:, 32:, 1] = 205 + 48 * wave
    tex[:, 32:, 2] = 235 + 20 * wave

    save_rgb(ASSETS / "textures/block/level8/l8_xenon_marble.png", tex)
    save_rgb(REAL / "textures/block/level8/l8_xenon_marble.png", tex)

    # Normal map (_n.png): flat neutral normal (128, 128, 255) with subtle stone grain
    norm = np.zeros((64, 64, 3), dtype=np.float32)
    norm[:, :, 0] = 128
    norm[:, :, 1] = 128
    norm[:, :, 2] = 255
    norm[:, :32, 0] += rng.normal(0.0, 8.0, (64, 32))
    norm[:, :32, 1] += rng.normal(0.0, 8.0, (64, 32))
    save_rgb(REAL / "textures/block/level8/l8_xenon_marble_n.png", norm)

    # Specular/emissive labPBR map (_s.png): glossy emissive crystal on right half, matte wet rock on left
    spec = np.zeros((64, 64, 4), dtype=np.float32)
    spec[:, :32] = [80, 10, 0, 0]
    spec[:, 32:] = [225, 20, 40, 195]
    save_rgba(REAL / "textures/block/level8/l8_xenon_marble_s.png", spec)

    # Detailed non-full stream-bed cluster model: 2 pebbles + 3 small glowing xenon marbles
    def box_uv(u0, v0, u1, v1):
        return {
            "north": {"uv": [u0, v0, u1, v1], "texture": "#all"},
            "south": {"uv": [u0, v0, u1, v1], "texture": "#all"},
            "east": {"uv": [u0, v0, u1, v1], "texture": "#all"},
            "west": {"uv": [u0, v0, u1, v1], "texture": "#all"},
            "up": {"uv": [u0, v0, u1, v1], "texture": "#all"},
            "down": {"uv": [u0, v0, u1, v1], "texture": "#all"},
        }

    model = {
        "parent": "minecraft:block/block",
        "textures": {
            "all": "noclip_backrooms:block/level8/l8_xenon_marble",
            "particle": "noclip_backrooms:block/level8/l8_xenon_marble",
        },
        "elements": [
            {"from": [4, 0, 4], "to": [11, 1, 12], "faces": box_uv(1, 2, 7, 10)},
            {"from": [6, 1, 5], "to": [10, 1.5, 10], "faces": box_uv(2, 4, 6, 9)},
            {"from": [5.5, 1, 5.5], "to": [8.5, 4, 8.5], "shade": False, "faces": box_uv(9, 2, 15, 14)},
            {"from": [9.2, 1, 8.8], "to": [11.5, 3.3, 11.1], "shade": False, "faces": box_uv(9, 2, 15, 14)},
            {"from": [4.2, 0.5, 9.2], "to": [6.2, 2.5, 11.2], "shade": False, "faces": box_uv(9, 2, 15, 14)},
        ],
    }
    write_json(ASSETS / "models/block/level8/l8_xenon_marble.json", model)

    variants = {
        "waterlogged=true": [
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble"},
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble", "y": 90},
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble", "y": 180},
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble", "y": 270},
        ],
        "waterlogged=false": [
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble"},
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble", "y": 90},
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble", "y": 180},
            {"model": "noclip_backrooms:block/level8/l8_xenon_marble", "y": 270},
        ],
    }
    write_json(ASSETS / "blockstates/l8_xenon_marble.json", {"variants": variants})


def main() -> None:
    make_entity_textures()
    make_spawn_egg()
    make_xenon_marble_items()
    make_stream_block_assets()
    print("Generated Light Guide & Xenon Marble textures, models, and blockstates.")


if __name__ == "__main__":
    main()
