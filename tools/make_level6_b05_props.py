"""Generates Level 6 Batch B05 multi-block 3D prop models, blockstates, item JSONs, and 64px labPBR textures.

Props:
  - l6_wood_wire_barricade (3x1x2 = 6 parts): nailed crossed timber planks + barbed wire coils
  - l6_anechoic_recorder_desk (3x1x2 = 6 parts): analog oscilloscope + magnetic tape console table
  - l6_reel_tape_rack (1x1x2 = 2 parts): upright dual-reel tape recorder rack
  - l6_foam_bale_stack (2x1x1 = 2 parts): strapped charcoal acoustic foam bales
  - l6_expedition_pack (1x2x1 = 2 parts): abandoned expedition rucksack, ice pick & frozen canteen

Run from repo root:
  py -I tools/make_level6_b05_props.py
"""
import json
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"

TEX_BASE = ASSETS / "textures/block/level6"
TEX_REAL = REAL / "textures/block/level6"
MODELS = ASSETS / "models/block/level6"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"


def write_json(path: Path, data: dict) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fbm(size: int, seed: int, octaves: int = 3) -> np.ndarray:
    rng = np.random.default_rng(seed)
    acc = np.zeros((size, size), dtype=np.float32)
    amp = 0.5
    norm = 0.0
    for o in range(octaves):
        grid = max(4, size >> (octaves - o))
        base = rng.random((grid, grid), dtype=np.float32)
        up = np.array(Image.fromarray((base * 255).astype(np.uint8)).resize((size, size), Image.Resampling.BICUBIC),
                      dtype=np.float32) / 255.0
        acc += up * amp
        norm += amp
        amp *= 0.5
    return np.clip(acc / max(norm, 1e-6), 0.0, 1.0)


def save_pbr64(name: str, rgb: np.ndarray, height: np.ndarray, smooth: np.ndarray, f0: np.ndarray,
               emissive: np.ndarray | None = None) -> None:
    h, w, _ = rgb.shape
    img = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB")
    img.save(TEX_BASE / f"{name}.png")
    img.save(TEX_REAL / f"{name}.png")

    h_f = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * 2.4
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * 2.4
    nx, ny, nz = -dx, -dy, np.ones_like(h_f)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    n_img = np.dstack([
        np.clip((nx * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((ny * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((0.75 + 0.25 * h_f) * 255, 0, 255).astype(np.uint8),
        np.clip(h_f * 255, 1, 255).astype(np.uint8),
    ])
    Image.fromarray(n_img, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    em = np.zeros((h, w), dtype=np.uint8) if emissive is None else np.clip(emissive * 255, 0, 254).astype(np.uint8)
    s_img = np.dstack([
        np.clip(smooth * 255, 0, 255).astype(np.uint8),
        np.clip(f0 * 255, 0, 255).astype(np.uint8),
        np.full((h, w), 32, dtype=np.uint8),
        em,
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def make_textures() -> None:
    P = 64
    # 1. Splintered barricade wood
    n1 = fbm(P, 851, 3)
    yy, xx = np.mgrid[0:P, 0:P]
    grain = np.sin(yy * 0.8 + n1 * 4.0) * 0.5 + 0.5
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((88, 66, 44)):
        rgb[..., c] = bc * (0.76 + 0.36 * grain) * (0.85 + 0.22 * n1)
    save_pbr64("l6_prop_wood_plank", rgb, 0.45 + 0.35 * grain, np.full((P, P), 0.16), np.full((P, P), 0.03))

    # 2. Dead oscilloscope CRT face (dark muted phosphor glass with faint dead grid)
    n1 = fbm(P, 852, 3)
    grid = ((xx % 8) == 0) | ((yy % 8) == 0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    rgb[..., 0] = np.where(grid, 26, 16) + 6 * n1
    rgb[..., 1] = np.where(grid, 48, 28) + 8 * n1
    rgb[..., 2] = np.where(grid, 38, 22) + 6 * n1
    save_pbr64("l6_prop_scope_face", rgb, 0.70 + 0.05 * n1, np.full((P, P), 0.82), np.full((P, P), 0.08))

    # 3. Magnetic reel tape spool
    rad = np.hypot(xx - 32.0, yy - 32.0)
    ring = (rad > 8) & (rad < 26)
    hub = rad <= 8
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (bg, tape, metal) in enumerate(((32, 22, 132), (34, 20, 136), (38, 24, 142))):
        rgb[..., c] = np.where(hub, metal, np.where(ring, tape, bg))
    save_pbr64("l6_prop_tape_reel", rgb, np.where(ring, 0.78, 0.45),
               np.where(ring, 0.65, 0.35), np.where(hub, 0.85, 0.10))

    # 4. Canvas expedition pack fabric
    n1 = fbm(P, 854, 4)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((76, 62, 46)):
        rgb[..., c] = bc * (0.80 + 0.34 * n1)
    save_pbr64("l6_prop_pack_canvas", rgb, 0.48 + 0.25 * n1, np.full((P, P), 0.12), np.full((P, P), 0.03))


def box(fr, to, tex, rot=None):
    elem = {
        "from": fr,
        "to": to,
        "faces": {f: {"texture": f"#{tex}"} for f in ("north", "south", "east", "west", "up", "down")},
    }
    if rot:
        elem["rotation"] = rot
    return elem


def write_big_prop(name: str, part_models: list[list[dict]], textures: dict) -> None:
    variants = {}
    for p, elems in enumerate(part_models):
        mname = f"{name}_p{p}"
        write_json(MODELS / f"{mname}.json", {"textures": textures, "elements": elems})
        for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"noclip_backrooms:block/level6/{mname}"}
            if yrot:
                entry["y"] = yrot
            variants[f"facing={facing},part={p}"] = entry
    for p in range(len(part_models), 12):
        for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"noclip_backrooms:block/level6/{name}_p0"}
            if yrot:
                entry["y"] = yrot
            variants[f"facing={facing},part={p}"] = entry
    write_json(STATES / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level6/{name}_p0"})
    write_json(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}_p0"}
    })


def generate_models() -> None:
    # 1. l6_wood_wire_barricade (3x1x2 = 6 parts: p0..p2 bottom row, p3..p5 top row)
    bar_tex = {
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "wire": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "particle": "noclip_backrooms:block/level6/l6_prop_wood_plank",
    }
    write_big_prop("l6_wood_wire_barricade", [
        # Bottom-left (p0): vertical post + diagonal plank + lower wire
        [
            box([0, 0, 6], [3, 16, 10], "wood"),
            box([0, 2, 5], [16, 6, 7], "wood"),
            box([0, 10, 9], [16, 14, 11], "wood", {"origin": [8, 12, 10], "axis": "z", "angle": 22.5}),
            box([2, 6, 4], [14, 9, 12], "wire"),
        ],
        # Bottom-center (p1): crossed heavy planks + coil
        [
            box([0, 2, 5], [16, 6, 7], "wood"),
            box([0, 11, 5], [16, 15, 7], "wood"),
            box([6, 0, 7], [10, 16, 10], "wood"),
            box([1, 6, 3], [15, 10, 13], "wire", {"origin": [8, 8, 8], "axis": "y", "angle": 22.5}),
        ],
        # Bottom-right (p2): right post + cross board
        [
            box([13, 0, 6], [16, 16, 10], "wood"),
            box([0, 2, 5], [16, 6, 7], "wood"),
            box([0, 9, 9], [16, 13, 11], "wood", {"origin": [8, 11, 10], "axis": "z", "angle": -22.5}),
        ],
        # Top-left (p3): upper cross board + barbed wire crown
        [
            box([0, 0, 6], [3, 14, 10], "wood"),
            box([0, 4, 5], [16, 8, 7], "wood"),
            box([1, 9, 4], [15, 14, 12], "wire"),
        ],
        # Top-center (p4): slanted warning plank + barbed wire tangle
        [
            box([0, 3, 5], [16, 7, 7], "wood", {"origin": [8, 5, 6], "axis": "z", "angle": -22.5}),
            box([6, 0, 7], [10, 13, 10], "wood"),
            box([0, 9, 3], [16, 14, 13], "wire"),
        ],
        # Top-right (p5): broken right board + wire coil
        [
            box([13, 0, 6], [16, 14, 10], "wood"),
            box([0, 4, 5], [16, 8, 7], "wood"),
            box([2, 9, 4], [14, 13, 12], "wire"),
        ],
    ], bar_tex)

    # 2. l6_anechoic_recorder_desk (3x1x2 = 6 parts: p0..p2 legs & tabletop, p3..p5 oscilloscope & tape deck)
    desk_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "scope": "noclip_backrooms:block/level6/l6_prop_scope_face",
        "reel": "noclip_backrooms:block/level6/l6_prop_tape_reel",
        "particle": "noclip_backrooms:block/level6/l6_prop_steel_dark",
    }
    write_big_prop("l6_anechoic_recorder_desk", [
        # p0 bottom-left
        [box([1, 0, 2], [4, 14, 14], "steel"), box([0, 14, 1], [16, 16, 15], "steel")],
        # p1 bottom-center (kneehole + cross brace)
        [box([0, 14, 1], [16, 16, 15], "steel"), box([0, 11, 12], [16, 14, 14], "steel")],
        # p2 bottom-right (drawer pedestal)
        [box([2, 0, 2], [15, 14, 14], "steel"), box([0, 14, 1], [16, 16, 15], "steel")],
        # p3 top-left (analog oscilloscope box)
        [box([2, 0, 3], [14, 9, 13], "steel"), box([3, 1, 2.5], [13, 8, 3.2], "scope")],
        # p4 top-center (horizontal dual-reel tape console)
        [box([1, 0, 3], [15, 5, 14], "steel"), box([2, 5, 5], [7, 6.5, 10], "reel"), box([9, 5, 5], [14, 6.5, 10], "reel")],
        # p5 top-right (amplifier & stacked logbooks)
        [box([2, 0, 4], [13, 7, 13], "steel"), box([3, 7, 5], [11, 9, 11], "scope")],
    ], desk_tex)

    # 3. l6_reel_tape_rack (1x1x2 = 2 parts)
    write_big_prop("l6_reel_tape_rack", [
        [box([1, 0, 2], [15, 16, 14], "steel"), box([2, 2, 1.5], [14, 14, 2.4], "scope")],
        [box([1, 0, 2], [15, 15, 14], "steel"), box([2, 6, 1.2], [7.5, 13, 2.5], "reel"), box([8.5, 6, 1.2], [14, 13, 2.5], "reel")],
    ], desk_tex)

    # 4. l6_foam_bale_stack (2x1x1 = 2 parts)
    foam_tex = {
        "foam": "noclip_backrooms:block/level6/l6_anechoic_wedge",
        "strap": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "particle": "noclip_backrooms:block/level6/l6_anechoic_wedge",
    }
    write_big_prop("l6_foam_bale_stack", [
        [box([1, 0, 2], [16, 10, 14], "foam"), box([4, 0, 1.8], [6, 10.2, 14.2], "strap"),
         box([2, 10, 3], [14, 16, 13], "foam", {"origin": [8, 13, 8], "axis": "y", "angle": 22.5})],
        [box([0, 0, 2], [15, 10, 14], "foam"), box([10, 0, 1.8], [12, 10.2, 14.2], "strap")],
    ], foam_tex)

    # 5. l6_expedition_pack (1x2x1 = 2 parts: rucksack + ice pick & canteen)
    pack_tex = {
        "canvas": "noclip_backrooms:block/level6/l6_prop_pack_canvas",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "particle": "noclip_backrooms:block/level6/l6_prop_pack_canvas",
    }
    write_big_prop("l6_expedition_pack", [
        # p0: slumped expedition backpack
        [box([2, 0, 3], [14, 11, 14], "canvas"), box([4, 2, 1], [12, 8, 3], "canvas"),
         box([3, 11, 4], [13, 13, 12], "canvas")],
        # p1: dropped ice pick + frosted metal canteen
        [box([3, 0, 2], [5, 1.5, 14], "wood", {"origin": [4, 0.8, 8], "axis": "y", "angle": 22.5}),
         box([1, 0, 11], [8, 2, 13], "steel", {"origin": [4, 1, 12], "axis": "y", "angle": 22.5}),
         box([9, 0, 4], [14, 5, 9], "steel")],
    ], pack_tex)


def main() -> None:
    make_textures()
    generate_models()
    print("Generated Level 6 B05 multi-block 3D prop assets.")


if __name__ == "__main__":
    main()
