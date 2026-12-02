"""Generates Level 6 Batch B08 Upper Tundra terrain textures (128px labPBR), ground cover & natural 3D multi-block props.

Run from repo root:
  py -I tools/make_level6_b08_tundra.py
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


def fbm(size: int, seed: int, octaves: int = 4) -> np.ndarray:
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


def save_pbr(name: str, rgb: np.ndarray, height: np.ndarray, smooth: np.ndarray, f0: np.ndarray,
             emissive: np.ndarray | None = None) -> None:
    h, w, _ = rgb.shape
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB").save(TEX_BASE / f"{name}.png")
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB").save(TEX_REAL / f"{name}.png")

    h_f = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * 2.5
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * 2.5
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
    S, P = 128, 64

    # 1. l6_permafrost_turf (128px barren gray-brown frosted soil & gravel)
    n1 = fbm(S, 901, 5)
    frost = np.clip((fbm(S, 902, 4) - 0.54) * 3.0, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, (bc, fc) in enumerate(((48, 128), (46, 138), (44, 148))):
        rgb[..., c] = (bc * (1 - frost) + fc * frost) * (0.76 + 0.42 * n1)
    save_pbr("l6_permafrost_turf", rgb, 0.45 + 0.40 * n1, 0.14 + 0.35 * frost, np.full((S, S), 0.04))

    # 2. l6_permafrost_rock (128px dark charcoal stratified tundra bedrock)
    n1 = fbm(S, 903, 5)
    yy, xx = np.mgrid[0:S, 0:S]
    strata = np.sin(yy * 0.25 + n1 * 5.0) * 0.5 + 0.5
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((38, 43, 49)):
        rgb[..., c] = bc * (0.72 + 0.36 * strata) * (0.84 + 0.28 * n1)
    save_pbr("l6_permafrost_rock", rgb, 0.40 + 0.35 * strata + 0.20 * n1, np.full((S, S), 0.20), np.full((S, S), 0.04))

    # 3. l6_fragile_crust (128px spiderweb dark fracture lines warning of collapse!)
    n1 = fbm(S, 904, 4)
    cr1 = np.exp(-((xx - yy + np.sin(yy * 0.12) * 10) ** 2) / 10.0)
    cr2 = np.exp(-(((S - xx) - yy + np.cos(xx * 0.11) * 9) ** 2) / 10.0)
    cr3 = np.exp(-((yy - 64 + np.sin(xx * 0.16) * 8) ** 2) / 8.0)
    crack = np.clip(cr1 + cr2 + cr3, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((52, 54, 58)):
        rgb[..., c] = bc * (0.80 + 0.30 * n1) * (1 - 0.78 * crack)
    save_pbr("l6_fragile_crust", rgb, 0.60 + 0.15 * n1 - 0.55 * crack, np.full((S, S), 0.18), np.full((S, S), 0.04))

    # 4. l6_patchy_snow (64px pale gray-blue windblown frost snow)
    n1 = fbm(P, 905, 3)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((154, 168, 182)):
        rgb[..., c] = bc * (0.86 + 0.22 * n1)
    save_pbr("l6_patchy_snow", rgb, 0.60 + 0.25 * n1, np.full((P, P), 0.42), np.full((P, P), 0.05))

    # 5. l6_foul_dry_grass (64px pungent yellow-brown withered grass)
    n1 = fbm(P, 906, 3)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((98, 82, 46)):
        rgb[..., c] = bc * (0.78 + 0.36 * n1)
    save_pbr("l6_foul_dry_grass", rgb, 0.50 + 0.30 * n1, np.full((P, P), 0.12), np.full((P, P), 0.03))

    # 6. l6_withered_shrub (64px dehydrated twisted ash-black bark)
    n1 = fbm(P, 907, 4)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((46, 40, 36)):
        rgb[..., c] = bc * (0.74 + 0.42 * n1)
    save_pbr("l6_withered_shrub", rgb, 0.45 + 0.35 * n1, np.full((P, P), 0.10), np.full((P, P), 0.03))

    # 7. l6_marked_crystal_cluster (64px angular cyan-slate crystal with carved glowing runes)
    n1 = fbm(P, 908, 3)
    yy2, xx2 = np.mgrid[0:P, 0:P]
    glyph = ((np.abs(xx2 - 32) < 2) | (np.abs(yy2 - 24) < 2) | (np.abs((xx2 - 32) - (yy2 - 40)) < 2)).astype(np.float32)
    glyph *= ((xx2 > 14) & (xx2 < 50) & (yy2 > 10) & (yy2 < 54))
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (bc, gc) in enumerate(((44, 132), (76, 206), (92, 224))):
        rgb[..., c] = (bc * (1 - glyph) + gc * glyph) * (0.85 + 0.25 * n1)
    save_pbr("l6_marked_crystal_cluster", rgb, 0.70 - 0.35 * glyph + 0.15 * n1,
             np.full((P, P), 0.86), np.full((P, P), 0.12), emissive=glyph * 0.45)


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
    # Full cubes: permafrost turf, permafrost rock, fragile crust
    for name in ("l6_permafrost_turf", "l6_permafrost_rock", "l6_fragile_crust"):
        write_json(MODELS / f"{name}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"noclip_backrooms:block/level6/{name}"},
        })
        write_json(STATES / f"{name}.json", {"variants": {"": {"model": f"noclip_backrooms:block/level6/{name}"}}})
        write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}})

    # Irregular patchy snow layer (pure 3D stepped snow drift, zero alpha artifacts)
    write_json(MODELS / "l6_patchy_snow.json", {
        "textures": {"snow": "noclip_backrooms:block/level6/l6_patchy_snow",
                     "particle": "noclip_backrooms:block/level6/l6_patchy_snow"},
        "elements": [
            box([1, 0, 2], [15, 1.5, 14], "snow"),
            box([3, 0, 0.5], [13, 2.2, 15.5], "snow"),
        ],
    })
    write_json(STATES / "l6_patchy_snow.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_patchy_snow"}}})
    write_json(ITEMS / "l6_patchy_snow.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_patchy_snow"}})

    # 3D foul dry grass tuft (crossed angled blades)
    write_json(MODELS / "l6_foul_dry_grass.json", {
        "textures": {"g": "noclip_backrooms:block/level6/l6_foul_dry_grass",
                     "particle": "noclip_backrooms:block/level6/l6_foul_dry_grass"},
        "elements": [
            box([3, 0, 7], [5, 11, 9], "g", {"origin": [4, 0, 8], "axis": "z", "angle": 22.5}),
            box([10, 0, 6], [12, 10, 8], "g", {"origin": [11, 0, 7], "axis": "z", "angle": -22.5}),
            box([7, 0, 3], [9, 12, 5], "g", {"origin": [8, 0, 4], "axis": "x", "angle": -22.5}),
            box([6, 0, 10], [8, 9, 12], "g", {"origin": [7, 0, 11], "axis": "x", "angle": 22.5}),
        ],
    })
    write_json(STATES / "l6_foul_dry_grass.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_foul_dry_grass"}}})
    write_json(ITEMS / "l6_foul_dry_grass.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_foul_dry_grass"}})

    # 3D withered dehydrated shrub (twisted gnarled branches)
    write_json(MODELS / "l6_withered_shrub.json", {
        "textures": {"w": "noclip_backrooms:block/level6/l6_withered_shrub",
                     "particle": "noclip_backrooms:block/level6/l6_withered_shrub"},
        "elements": [
            box([6.5, 0, 6.5], [9.5, 8, 9.5], "w"),
            box([7, 6, 7], [9, 15, 9], "w", {"origin": [8, 6, 8], "axis": "z", "angle": 22.5}),
            box([7, 5, 7], [9, 14, 9], "w", {"origin": [8, 5, 8], "axis": "z", "angle": -22.5}),
            box([7, 4, 7], [9, 13, 9], "w", {"origin": [8, 4, 8], "axis": "x", "angle": 22.5}),
            box([7, 7, 7], [9, 15, 9], "w", {"origin": [8, 7, 8], "axis": "x", "angle": -22.5}),
        ],
    })
    write_json(STATES / "l6_withered_shrub.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_withered_shrub"}}})
    write_json(ITEMS / "l6_withered_shrub.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_withered_shrub"}})

    # Multi-block 1: l6_jagged_boulder_a (2x2x3 = 12 parts: tall sharp jagged crag)
    rock_tex = {
        "rock": "noclip_backrooms:block/level6/l6_permafrost_rock",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "particle": "noclip_backrooms:block/level6/l6_permafrost_rock",
    }
    boulder_a = []
    for y in range(3):
        for z in range(2):
            for x in range(2):
                shrink = y * 3
                x0, x1 = (shrink, 16) if x == 0 else (0, 16 - shrink)
                z0, z1 = (shrink, 16) if z == 0 else (0, 16 - shrink)
                elems = [box([x0, 0, z0], [x1, 16 if y < 2 else 14, z1], "rock")]
                if y == 2 and x == 0 and z == 0:
                    elems.append(box([6, 12, 6], [16, 16, 16], "snow"))
                boulder_a.append(elems)
    write_big_prop("l6_jagged_boulder_a", boulder_a, rock_tex)

    # Multi-block 2: l6_jagged_boulder_b (2x2x2 = 8 parts: wide angular tundra boulder)
    boulder_b = []
    for y in range(2):
        for z in range(2):
            for x in range(2):
                sh = 1 if y == 0 else 4
                x0, x1 = (sh, 16) if x == 0 else (0, 16 - sh)
                z0, z1 = (sh, 16) if z == 0 else (0, 16 - sh)
                elems = [box([x0, 0, z0], [x1, 16 if y == 0 else 12, z1], "rock")]
                if y == 1:
                    elems.append(box([x0 + 1, 11, z0 + 1], [x1 - 1, 13.5, z1 - 1], "snow"))
                boulder_b.append(elems)
    write_big_prop("l6_jagged_boulder_b", boulder_b, rock_tex)

    # Multi-block 3: l6_marked_crystal_cluster (2x2x2 = 8 parts: angular carved crystal spires)
    crys_tex = {
        "c": "noclip_backrooms:block/level6/l6_marked_crystal_cluster",
        "rock": "noclip_backrooms:block/level6/l6_permafrost_rock",
        "particle": "noclip_backrooms:block/level6/l6_marked_crystal_cluster",
    }
    write_big_prop("l6_marked_crystal_cluster", [
        [box([2, 0, 2], [16, 6, 16], "rock"), box([6, 4, 6], [15, 16, 15], "c", {"origin": [10, 4, 10], "axis": "z", "angle": 22.5})],
        [box([0, 0, 2], [14, 6, 16], "rock"), box([1, 4, 5], [10, 16, 14], "c", {"origin": [5, 4, 9], "axis": "z", "angle": -22.5})],
        [box([2, 0, 0], [16, 5, 14], "rock"), box([5, 3, 1], [13, 14, 10], "c", {"origin": [9, 3, 5], "axis": "x", "angle": 22.5})],
        [box([0, 0, 0], [13, 5, 13], "rock"), box([2, 3, 2], [9, 12, 9], "c")],
        [box([8, 0, 8], [15, 12, 15], "c", {"origin": [11, 0, 11], "axis": "z", "angle": 22.5})],
        [box([1, 0, 6], [8, 10, 13], "c", {"origin": [4, 0, 9], "axis": "z", "angle": -22.5})],
        [box([6, 0, 1], [12, 8, 8], "c")],
        [box([2, 0, 2], [7, 6, 7], "c")],
    ], crys_tex)

    # Multi-block 4: l6_withered_stump (2x2x2 = 8 parts: gnarled dead tundra tree stump)
    stump_tex = {
        "w": "noclip_backrooms:block/level6/l6_withered_shrub",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "particle": "noclip_backrooms:block/level6/l6_withered_shrub",
    }
    write_big_prop("l6_withered_stump", [
        [box([5, 0, 5], [16, 16, 16], "w"), box([1, 0, 8], [8, 5, 13], "w")],
        [box([0, 0, 5], [11, 16, 16], "w"), box([8, 0, 8], [15, 4, 13], "w")],
        [box([5, 0, 0], [16, 16, 11], "w"), box([7, 0, 1], [13, 5, 6], "w")],
        [box([0, 0, 0], [11, 16, 11], "w")],
        [box([7, 0, 7], [16, 10, 16], "w"), box([4, 4, 8], [10, 12, 12], "w", {"origin": [8, 6, 10], "axis": "z", "angle": 22.5})],
        [box([0, 0, 7], [9, 8, 16], "w"), box([6, 3, 8], [12, 11, 12], "w", {"origin": [8, 5, 10], "axis": "z", "angle": -22.5})],
        [box([7, 0, 0], [16, 7, 9], "w")],
        [box([0, 0, 0], [9, 6, 9], "w")],
    ], stump_tex)


def main() -> None:
    make_textures()
    generate_models()
    print("Generated Level 6 B08 Upper Tundra terrain & natural 3D prop assets.")


if __name__ == "__main__":
    main()
