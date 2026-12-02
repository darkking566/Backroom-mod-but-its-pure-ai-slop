"""Generates Level 6 Batch B04 multi-block 3D prop models, blockstates, item JSONs, and 64px labPBR textures.

Run from repo root:
  py -I tools/make_level6_b04_props.py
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


def save_pbr64(name: str, rgb: np.ndarray, height: np.ndarray, smooth: np.ndarray, f0: np.ndarray) -> None:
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
    s_img = np.dstack([
        np.clip(smooth * 255, 0, 255).astype(np.uint8),
        np.clip(f0 * 255, 0, 255).astype(np.uint8),
        np.full((h, w), 32, dtype=np.uint8),
        np.zeros((h, w), dtype=np.uint8),
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def make_prop_textures() -> None:
    P = 64
    specs = [
        ("l6_prop_steel_dark", 801, (54, 58, 63), (88, 46, 30), 0.52, 0.80),
        ("l6_prop_valve_red", 802, (124, 34, 28), (74, 36, 26), 0.45, 0.72),
        ("l6_prop_cart_metal", 803, (96, 102, 108), (74, 52, 38), 0.58, 0.78),
        ("l6_prop_breaker_burnt", 804, (32, 34, 38), (18, 16, 16), 0.30, 0.65),
        ("l6_prop_tar_drum", 805, (28, 34, 38), (14, 15, 18), 0.72, 0.55),
    ]
    for name, seed, c1, c2, sm, f0_v in specs:
        n1 = fbm(P, seed, 3)
        rust = np.clip((fbm(P, seed + 19, 3) - 0.45) * 2.6, 0.0, 1.0)
        rgb = np.zeros((P, P, 3), dtype=np.float32)
        for c in range(3):
            rgb[..., c] = (c1[c] * (1 - rust) + c2[c] * rust) * (0.82 + 0.34 * n1)
        save_pbr64(name, rgb, 0.55 + 0.25 * n1, np.full((P, P), sm) * (1 - 0.35 * rust), np.full((P, P), f0_v))


def box(fr, to, tex, rot=None):
    elem = {
        "from": fr,
        "to": to,
        "faces": {f: {"texture": f"#{tex}"} for f in ("north", "south", "east", "west", "up", "down")},
    }
    if rot:
        elem["rotation"] = rot
    return elem


def write_big_prop(name: str, part_models: list[dict], textures: dict) -> None:
    variants = {}
    for p, elems in enumerate(part_models):
        mname = f"{name}_p{p}"
        write_json(MODELS / f"{mname}.json", {"textures": textures, "elements": elems})
        for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"noclip_backrooms:block/level6/{mname}"}
            if yrot:
                entry["y"] = yrot
            variants[f"facing={facing},part={p}"] = entry
    # Unused part indices map safely to part 0
    for p in range(len(part_models), 12):
        for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            entry = {"model": f"noclip_backrooms:block/level6/{name}_p0"}
            if yrot:
                entry["y"] = yrot
            variants[f"facing={facing},part={p}"] = entry
    write_json(STATES / f"{name}.json", {"variants": variants})
    # Base model alias for item & richness guard check
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level6/{name}_p0"})
    write_json(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}_p0"}
    })


def generate_models() -> None:
    # 1. l6_overturned_supply_cart (1x2x1 = 2 parts)
    cart_tex = {
        "metal": "noclip_backrooms:block/level6/l6_prop_cart_metal",
        "dark": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "particle": "noclip_backrooms:block/level6/l6_prop_cart_metal",
    }
    write_big_prop("l6_overturned_supply_cart", [
        # Part 0 (front): tipped tray, bent push bar, scattered wheel
        [
            box([1, 0, 0], [13, 2, 16], "metal"),
            box([1, 2, 0], [3, 13, 16], "metal"),
            box([11, 2, 0], [13, 11, 16], "dark"),
            box([13, 3, 2], [15.5, 6, 5], "dark"),
            box([4, 2, 3], [10, 6, 11], "dark", {"origin": [7, 4, 7], "axis": "y", "angle": 22.5}),
        ],
        # Part 1 (rear): overturned handle frame & rear caster wheels
        [
            box([1, 0, 0], [13, 2, 14], "metal"),
            box([1, 2, 0], [3, 13, 14], "metal"),
            box([1, 11, 13], [13, 13, 15], "metal"),
            box([13, 3, 10], [15.5, 6, 13], "dark"),
            box([4, 2, 2], [10, 5, 9], "metal"),
        ],
    ], cart_tex)

    # 2. l6_tar_valve_station (2x1x2 = 4 parts)
    valve_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "pipe": "noclip_backrooms:block/level6/l6_tar_pipe_bundle",
        "particle": "noclip_backrooms:block/level6/l6_prop_steel_dark",
    }
    write_big_prop("l6_tar_valve_station", [
        # p0 (bottom-left): heavy steel manifold base + vertical feed pipe
        [
            box([1, 0, 3], [16, 16, 14], "steel"),
            box([5, 0, 1], [9, 16, 4], "pipe"),
        ],
        # p1 (bottom-right): manifold right half + drain valve
        [
            box([0, 0, 3], [15, 16, 14], "steel"),
            box([7, 4, 1], [11, 12, 4], "pipe"),
        ],
        # p2 (top-left): red handwheel + pressure gauge housing
        [
            box([1, 0, 4], [16, 12, 14], "steel"),
            box([4, 3, 1], [12, 11, 3], "red"),
            box([7, 5, 2], [9, 9, 4], "pipe"),
        ],
        # p3 (top-right): secondary handwheel + top exhaust pipe
        [
            box([0, 0, 4], [15, 12, 14], "steel"),
            box([4, 3, 1], [12, 11, 3], "red"),
            box([9, 12, 7], [13, 16, 11], "pipe"),
        ],
    ], valve_tex)

    # 3. l6_tar_separator_tank (2x2x3 = 12 parts)
    tank_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "pipe": "noclip_backrooms:block/level6/l6_tar_pipe_bundle",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "particle": "noclip_backrooms:block/level6/l6_prop_steel_dark",
    }
    tank_parts = []
    # Layer 0 (base legs + lower drum), Layer 1 (mid drum + bands), Layer 2 (domed top + exhaust pipes)
    for y in range(3):
        for z in range(2):
            for x in range(2):
                x0, x1 = (2, 16) if x == 0 else (0, 14)
                z0, z1 = (2, 16) if z == 0 else (0, 14)
                elems = []
                if y == 0:
                    # Heavy steel legs + lower tank belly
                    lx0 = 2 if x == 0 else 10
                    lz0 = 2 if z == 0 else 10
                    elems.append(box([lx0, 0, lz0], [lx0 + 4, 7, lz0 + 4], "steel"))
                    elems.append(box([x0, 6, z0], [x1, 16, z1], "steel"))
                    if x == 0 and z == 0:
                        elems.append(box([0, 8, 5], [3, 14, 11], "red"))
                elif y == 1:
                    elems.append(box([x0, 0, z0], [x1, 16, z1], "steel"))
                    elems.append(box([max(0, x0 - 1), 6, max(0, z0 - 1)], [min(16, x1 + 1), 9, min(16, z1 + 1)], "pipe"))
                else:
                    elems.append(box([x0, 0, z0], [x1, 10, z1], "steel"))
                    elems.append(box([x0 + 2 if x == 0 else 0, 10, z0 + 2 if z == 0 else 0],
                                     [16 if x == 0 else x1 - 2, 14, 16 if z == 0 else z1 - 2], "steel"))
                    if x == 1 and z == 1:
                        elems.append(box([4, 12, 4], [9, 16, 9], "pipe"))
                tank_parts.append(elems)
    write_big_prop("l6_tar_separator_tank", tank_parts, tank_tex)

    # 4. l6_burnt_breaker_cabinet (1x2x2 = 4 parts)
    brk_tex = {
        "burnt": "noclip_backrooms:block/level6/l6_prop_breaker_burnt",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "particle": "noclip_backrooms:block/level6/l6_prop_breaker_burnt",
    }
    write_big_prop("l6_burnt_breaker_cabinet", [
        # p0 (front-bottom): cabinet lower body + ajar burnt door
        [
            box([1, 0, 3], [15, 16, 16], "burnt"),
            box([1, 1, 0], [3, 16, 8], "steel", {"origin": [2, 8, 3], "axis": "y", "angle": -22.5}),
        ],
        # p1 (back-bottom): lower rear housing
        [box([1, 0, 0], [15, 16, 14], "burnt")],
        # p2 (front-top): melted breaker switches + open upper door
        [
            box([1, 0, 3], [15, 15, 16], "burnt"),
            box([4, 4, 2], [12, 12, 4], "steel"),
            box([5, 6, 1.5], [7, 10, 2.5], "red"),
            box([1, 0, 0], [3, 14, 8], "steel", {"origin": [2, 7, 3], "axis": "y", "angle": -22.5}),
        ],
        # p3 (back-top): upper rear housing + conduit stub
        [
            box([1, 0, 0], [15, 15, 14], "burnt"),
            box([6, 15, 5], [10, 16, 9], "steel"),
        ],
    ], brk_tex)

    # 5. l6_tar_drums (2x1x1 = 2 parts)
    drum_tex = {
        "drum": "noclip_backrooms:block/level6/l6_prop_tar_drum",
        "pipe": "noclip_backrooms:block/level6/l6_tar_pipe_bundle",
        "particle": "noclip_backrooms:block/level6/l6_prop_tar_drum",
    }
    write_big_prop("l6_tar_drums", [
        # p0: upright corroded 55-gallon drum
        [
            box([2, 0, 2], [14, 16, 14], "drum"),
            box([1.5, 4, 1.5], [14.5, 5.5, 14.5], "pipe"),
            box([1.5, 11, 1.5], [14.5, 12.5, 14.5], "pipe"),
        ],
        # p1: toppled drum leaking black tar
        [
            box([1, 0, 3], [15, 11, 13], "drum", {"origin": [8, 5, 8], "axis": "y", "angle": 22.5}),
            box([0, 0, 1], [16, 1, 15], "drum"),
        ],
    ], drum_tex)

    # 6. l6_rubble_beam_pile (2x2x2 = 8 parts)
    rub_tex = {
        "conc": "noclip_backrooms:block/level6/l6_corridor_concrete",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "particle": "noclip_backrooms:block/level6/l6_corridor_concrete",
    }
    write_big_prop("l6_rubble_beam_pile", [
        # Layer 0 (4 base quadrants of collapsed concrete chunks)
        [box([1, 0, 1], [16, 12, 16], "conc"), box([3, 10, 2], [15, 16, 14], "conc")],
        [box([0, 0, 2], [15, 10, 16], "conc"), box([0, 8, 4], [12, 15, 15], "conc")],
        [box([2, 0, 0], [16, 11, 15], "conc"), box([4, 9, 0], [16, 16, 12], "conc")],
        [box([0, 0, 0], [14, 9, 14], "conc"), box([1, 7, 1], [11, 13, 11], "conc")],
        # Layer 1 (4 upper quadrants with bent steel I-beam jutting diagonally)
        [box([5, 0, 5], [16, 7, 16], "conc"),
         box([2, 0, 6], [16, 4, 10], "steel", {"origin": [8, 2, 8], "axis": "z", "angle": 22.5})],
        [box([0, 0, 6], [10, 5, 15], "conc")],
        [box([6, 0, 0], [15, 6, 10], "conc")],
        [box([0, 0, 0], [8, 4, 8], "steel", {"origin": [4, 2, 4], "axis": "x", "angle": -22.5})],
    ], rub_tex)


def main() -> None:
    make_prop_textures()
    generate_models()
    print("Generated Level 6 B04 multi-block 3D prop assets.")


if __name__ == "__main__":
    main()
