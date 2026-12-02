"""Generates Level 6 Batch B06 multi-block 3D prop models, blockstates, item JSONs, and 64px labPBR textures.

Run from repo root:
  py -I tools/make_level6_b06_props.py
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
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB").save(TEX_BASE / f"{name}.png")
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode="RGB").save(TEX_REAL / f"{name}.png")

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


def make_textures() -> None:
    P = 64
    # 1. Dirty olive/brown sleeping bag fabric with dark dried bloodstains
    n1 = fbm(P, 861, 4)
    stain = np.clip((fbm(P, 862, 3) - 0.58) * 3.5, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (bc, sc) in enumerate(((72, 68), (74, 22), (54, 20))):
        rgb[..., c] = (bc * (1 - stain) + sc * stain) * (0.82 + 0.30 * n1)
    save_pbr64("l6_prop_sleeping_bag", rgb, 0.50 + 0.25 * n1, np.full((P, P), 0.14), np.full((P, P), 0.03))

    # 2. Crumpled hand-drawn map paper
    n1 = fbm(P, 863, 4)
    yy, xx = np.mgrid[0:P, 0:P]
    lines = ((np.abs(np.sin(xx * 0.35 + n1 * 2.0)) > 0.94) | (np.abs(np.sin(yy * 0.42)) > 0.95)).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((192, 182, 158)):
        rgb[..., c] = bc * (0.86 + 0.20 * n1) - lines * 95.0
    save_pbr64("l6_prop_map_paper", rgb, 0.55 + 0.20 * n1, np.full((P, P), 0.16), np.full((P, P), 0.03))

    # 3. Black rubberized power cable + copper flecks
    n1 = fbm(P, 864, 3)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((26, 28, 32)):
        rgb[..., c] = bc * (0.78 + 0.40 * n1)
    save_pbr64("l6_prop_cable_black", rgb, 0.55 + 0.20 * n1, np.full((P, P), 0.48), np.full((P, P), 0.06))

    # 4. Bright snack wrapper foil (subtle 6.1 Snackrooms clue!)
    n1 = fbm(P, 865, 3)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((164, 58, 42)):
        rgb[..., c] = bc * (0.82 + 0.32 * n1)
    save_pbr64("l6_prop_snack_foil", rgb, 0.60 + 0.25 * n1, np.full((P, P), 0.78), np.full((P, P), 0.45))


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
    # 1. l6_tripwire_cables (single-cell 3D tangled looping power cables + junction box)
    write_json(MODELS / "l6_tripwire_cables.json", {
        "textures": {
            "cable": "noclip_backrooms:block/level6/l6_prop_cable_black",
            "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
            "foil": "noclip_backrooms:block/level6/l6_prop_snack_foil",
            "particle": "noclip_backrooms:block/level6/l6_prop_cable_black",
        },
        "elements": [
            box([0, 0.2, 3], [16, 1.6, 4.6], "cable", {"origin": [8, 1, 4], "axis": "y", "angle": 22.5}),
            box([0, 0.6, 9.5], [16, 2.2, 11.2], "cable", {"origin": [8, 1.4, 10], "axis": "y", "angle": -22.5}),
            box([3, 1.5, 1], [5, 3.2, 15], "cable", {"origin": [4, 2, 8], "axis": "x", "angle": 22.5}),
            box([10, 0, 10], [14.5, 2.8, 14.5], "steel"),
            box([6.5, 0, 6.5], [9.5, 0.9, 8.8], "foil", {"origin": [8, 0.4, 7.6], "axis": "y", "angle": 22.5}),
        ],
    })
    write_json(STATES / "l6_tripwire_cables.json", {
        "variants": {"": {"model": "noclip_backrooms:block/level6/l6_tripwire_cables"}}
    })
    write_json(ITEMS / "l6_tripwire_cables.json", {
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_tripwire_cables"}
    })

    # 2. l6_dirty_sleeping_bag (1x2 = 2 parts)
    bag_tex = {
        "bag": "noclip_backrooms:block/level6/l6_prop_sleeping_bag",
        "pack": "noclip_backrooms:block/level6/l6_prop_pack_canvas",
        "particle": "noclip_backrooms:block/level6/l6_prop_sleeping_bag",
    }
    write_big_prop("l6_dirty_sleeping_bag", [
        [box([2, 0, 0], [14, 3.5, 16], "bag"), box([3, 3.5, 2], [13, 5.5, 8], "pack")],
        [box([2, 0, 0], [14, 3.2, 14], "bag"), box([2.5, 3.2, 0], [13.5, 4.4, 6], "bag")],
    ], bag_tex)

    # 3. l6_camp_stove_kit (1x2 = 2 parts)
    stove_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "cart": "noclip_backrooms:block/level6/l6_prop_cart_metal",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "particle": "noclip_backrooms:block/level6/l6_prop_steel_dark",
    }
    write_big_prop("l6_camp_stove_kit", [
        [box([2, 0, 2], [14, 4, 14], "steel"), box([4, 4, 4], [12, 5.5, 12], "cart"), box([11, 1, 1], [14, 3, 4], "red")],
        [box([2, 0, 3], [10, 6, 11], "cart", {"origin": [6, 3, 7], "axis": "z", "angle": 45}),
         box([11, 0, 9], [14, 4, 12], "red"), box([10, 0, 3], [13, 3.5, 6], "cart")],
    ], stove_tex)

    # 4. l6_slide_rail_stop (2x2 = 4 parts: curved floor scrape rails + heavy stop bumpers)
    rail_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "conc": "noclip_backrooms:block/level6/l6_corridor_concrete",
        "particle": "noclip_backrooms:block/level6/l6_prop_steel_dark",
    }
    write_big_prop("l6_slide_rail_stop", [
        [box([0, 0, 5], [16, 1.5, 11], "steel"), box([1, 1.5, 4], [6, 6, 12], "steel")],
        [box([0, 0, 5], [16, 1.5, 11], "steel"), box([10, 1.5, 4], [15, 6, 12], "steel")],
        [box([0, 0, 5], [16, 1.5, 11], "steel"), box([4, 0.5, 2], [12, 2.5, 5], "conc")],
        [box([0, 0, 5], [16, 1.5, 11], "steel"), box([2, 0.5, 11], [11, 3, 14], "conc")],
    ], rail_tex)

    # 5. l6_mapper_stool_notes (2x1 = 2 parts: folding stool + scattered hand-drawn map clipboard)
    map_tex = {
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "paper": "noclip_backrooms:block/level6/l6_prop_map_paper",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "particle": "noclip_backrooms:block/level6/l6_prop_map_paper",
    }
    write_big_prop("l6_mapper_stool_notes", [
        [box([3, 0, 4], [5, 11, 12], "steel", {"origin": [4, 5, 8], "axis": "z", "angle": 22.5}),
         box([11, 0, 4], [13, 11, 12], "steel", {"origin": [12, 5, 8], "axis": "z", "angle": -22.5}),
         box([2, 10, 3], [14, 12, 13], "wood")],
        [box([2, 0, 2], [14, 1.4, 14], "wood", {"origin": [8, 0.7, 8], "axis": "y", "angle": 22.5}),
         box([3, 1.4, 3], [13, 1.9, 13], "paper", {"origin": [8, 1.6, 8], "axis": "y", "angle": 22.5}),
         box([1, 0, 12], [5, 2.2, 15], "paper")],
    ], map_tex)

    # 6. l6_cable_tray_collapse (2x1x3 = 6 parts: collapsed ceiling cable bridge plunging diagonally to floor)
    tray_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "cable": "noclip_backrooms:block/level6/l6_prop_cable_black",
        "particle": "noclip_backrooms:block/level6/l6_prop_steel_dark",
    }
    write_big_prop("l6_cable_tray_collapse", [
        # Bottom row (p0, p1): floor cable pile & crumpled bridge end
        [box([1, 0, 2], [16, 4, 14], "cable"), box([2, 3, 3], [16, 16, 13], "steel", {"origin": [8, 4, 8], "axis": "z", "angle": -22.5})],
        [box([0, 0, 3], [15, 5, 13], "cable"), box([0, 2, 5], [12, 7, 11], "steel")],
        # Mid row (p2, p3): diagonal plunging cable tray + hanging black bundles
        [box([1, 0, 4], [15, 16, 12], "steel", {"origin": [8, 8, 8], "axis": "z", "angle": -22.5}),
         box([5, 0, 5], [11, 16, 11], "cable")],
        [box([0, 4, 5], [10, 16, 11], "cable")],
        # Top row (p4, p5): torn ceiling mount & hanging conduits
        [box([0, 12, 2], [16, 16, 14], "steel"), box([3, 0, 5], [11, 13, 11], "cable")],
        [box([0, 12, 2], [16, 16, 14], "steel"), box([2, 6, 6], [8, 13, 10], "cable")],
    ], tray_tex)

    # 7. l6_cable_reel_box (2x2 = 4 parts: tangled industrial cable spool, cracked junction box & dropped snack bag)
    reel_tex = {
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "cable": "noclip_backrooms:block/level6/l6_prop_cable_black",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "foil": "noclip_backrooms:block/level6/l6_prop_snack_foil",
        "particle": "noclip_backrooms:block/level6/l6_prop_cable_black",
    }
    write_big_prop("l6_cable_reel_box", [
        [box([1, 0, 1], [15, 3, 15], "wood"), box([3, 3, 3], [13, 12, 13], "cable"), box([1, 12, 1], [15, 15, 15], "wood")],
        [box([2, 0, 3], [14, 13, 14], "steel"), box([1, 2, 1], [13, 5, 4], "cable")],
        [box([1, 0, 2], [14, 4, 14], "cable"), box([5, 0, 10], [11, 2, 14], "foil")],
        [box([2, 0, 2], [12, 3, 12], "cable"), box([8, 0, 4], [14, 3.5, 9], "foil", {"origin": [11, 1.5, 6], "axis": "y", "angle": 22.5})],
    ], reel_tex)


def main() -> None:
    make_textures()
    generate_models()
    print("Generated Level 6 B06 multi-block 3D prop assets.")


if __name__ == "__main__":
    main()
