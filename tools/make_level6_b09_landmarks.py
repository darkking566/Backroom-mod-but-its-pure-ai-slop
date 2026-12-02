"""Generates Level 6 Batch B09 Upper Tundra Landmark (#13 Frozen Almond Lake & #14 Snow Picnic Outpost) assets.

Run from repo root:
  py -I tools/make_level6_b09_landmarks.py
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


def save_pbr(name: str, rgb: np.ndarray, height: np.ndarray, smooth: np.ndarray, f0: np.ndarray) -> None:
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
    S, P = 128, 64
    yy, xx = np.mgrid[0:S, 0:S]

    # 1. l6_almond_ice_thick (128px pale almond-cream tinted glassy lake ice)
    n1 = fbm(S, 921, 4)
    vein = np.exp(-((np.sin(xx * 0.08 + yy * 0.06 + n1 * 4.0)) ** 2) * 24.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((142, 152, 154)):
        rgb[..., c] = bc * (0.86 + 0.20 * n1) + vein * (36 - c * 4)
    save_pbr("l6_almond_ice_thick", rgb, 0.75 + 0.15 * n1 - 0.10 * vein, np.full((S, S), 0.90), np.full((S, S), 0.08))

    # 2. l6_almond_ice_thin (128px thin cracked chisel-able ice with dark amber water beneath)
    n1 = fbm(S, 922, 4)
    rad = np.hypot(xx - 64.0, yy - 64.0)
    crack = ((np.abs(np.sin(np.arctan2(yy - 64.0, xx - 64.0) * 6.0)) > 0.94) & (rad < 54)).astype(np.float32)
    center = np.clip(1.0 - rad / 48.0, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, (ic, wc) in enumerate(((134, 118), (144, 106), (146, 86))):
        rgb[..., c] = (ic * (1 - 0.5 * center) + wc * (0.5 * center)) * (0.88 + 0.18 * n1) - crack * 45.0
    save_pbr("l6_almond_ice_thin", rgb, 0.70 - 0.40 * crack, np.full((S, S), 0.92), np.full((S, S), 0.08))

    # 3. l6_almond_ice_hole (128px open circular dark-amber chilled almond water surrounded by ragged ice rim)
    n1 = fbm(S, 923, 3)
    in_hole = (rad < (40 + (n1 - 0.5) * 10)).astype(np.float32)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, (ic, wc) in enumerate(((144, 96), (156, 82), (160, 58))):
        rgb[..., c] = (ic * (1 - in_hole) + wc * in_hole) * (0.88 + 0.18 * n1)
    save_pbr("l6_almond_ice_hole", rgb, 0.80 * (1 - in_hole) + 0.25 * in_hole,
             np.full((S, S), 0.95), np.full((S, S), 0.10))

    # 4. l6_prop_tarp_gray (64px frosted weathered windbreak tarp)
    n1 = fbm(P, 924, 4)
    frost = np.clip((fbm(P, 925, 3) - 0.55) * 3.0, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (tc, fc) in enumerate(((72, 166), (82, 178), (88, 192))):
        rgb[..., c] = (tc * (1 - frost) + fc * frost) * (0.82 + 0.30 * n1)
    save_pbr("l6_prop_tarp_gray", rgb, 0.50 + 0.25 * n1, 0.16 + 0.45 * frost, np.full((P, P), 0.04))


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
    # Full cubes: almond ice thick, thin, hole
    for name in ("l6_almond_ice_thick", "l6_almond_ice_thin", "l6_almond_ice_hole"):
        write_json(MODELS / f"{name}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"noclip_backrooms:block/level6/{name}"},
        })
        write_json(STATES / f"{name}.json", {"variants": {"": {"model": f"noclip_backrooms:block/level6/{name}"}}})
        write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}})

    # l6_fallen_branch_pile (3D scattered dead branches — trip hazard -> 6.1)
    write_json(MODELS / "l6_fallen_branch_pile.json", {
        "textures": {"w": "noclip_backrooms:block/level6/l6_withered_shrub",
                     "s": "noclip_backrooms:block/level6/l6_patchy_snow",
                     "particle": "noclip_backrooms:block/level6/l6_withered_shrub"},
        "elements": [
            box([1, 0, 3], [15, 1.8, 5], "w", {"origin": [8, 1, 4], "axis": "y", "angle": 22.5}),
            box([2, 0.8, 9], [14, 2.5, 11], "w", {"origin": [8, 1.6, 10], "axis": "y", "angle": -22.5}),
            box([5, 0, 1], [7, 2.2, 15], "w", {"origin": [6, 1, 8], "axis": "x", "angle": 22.5}),
            box([9, 1.5, 6], [13, 2.6, 10], "s"),
        ],
    })
    write_json(STATES / "l6_fallen_branch_pile.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_fallen_branch_pile"}}})
    write_json(ITEMS / "l6_fallen_branch_pile.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_fallen_branch_pile"}})

    # 1. l6_ice_chisel_rig (2x2 = 4 parts: frozen wood bucket, iron chisel planted upright, coiled rope)
    rig_tex = {
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "particle": "noclip_backrooms:block/level6/l6_prop_wood_plank",
    }
    write_big_prop("l6_ice_chisel_rig", [
        [box([3, 0, 3], [13, 11, 13], "wood"), box([4, 9, 4], [12, 11.5, 12], "snow")],
        [box([6, 0, 6], [8.5, 16, 8.5], "steel", {"origin": [7, 4, 7], "axis": "z", "angle": 22.5}),
         box([2, 0, 2], [12, 3, 12], "snow")],
        [box([2, 0, 2], [14, 4, 14], "wood"), box([5, 4, 5], [11, 7, 11], "steel")],
        [box([3, 0, 3], [12, 6, 12], "wood")],
    ], rig_tex)

    # 2. l6_snow_picnic_table (3x2 = 6 parts: snow-dusted crooked picnic table + benches + frozen almond bowl & tin)
    pic_tex = {
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "steel": "noclip_backrooms:block/level6/l6_prop_cart_metal",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "particle": "noclip_backrooms:block/level6/l6_prop_wood_plank",
    }
    pic_parts = []
    for z in range(2):
        for x in range(3):
            elems = [
                # Tabletop half (z=0 is front half, z=1 is back half)
                box([0, 11, 6 if z == 0 else 0], [16, 13, 16 if z == 0 else 10], "wood"),
                box([1, 13, 7 if z == 0 else 1], [15, 14.5, 15 if z == 0 else 9], "snow"),
                # Bench plank
                box([0, 6, 0 if z == 0 else 12], [16, 8, 4 if z == 0 else 16], "wood"),
            ]
            if x == 0 or x == 2:
                lx = 3 if x == 0 else 10
                elems.append(box([lx, 0, 1 if z == 0 else 4], [lx + 3, 11, 15 if z == 0 else 14], "wood"))
            if x == 1 and z == 0:
                # Frozen metal bowl of almond water & tipped tin can on the table!
                elems.append(box([4, 14.5, 9], [10, 16, 14], "steel"))
                elems.append(box([11, 14.5, 10], [14, 16, 13], "red"))
            pic_parts.append(elems)
    write_big_prop("l6_snow_picnic_table", pic_parts, pic_tex)

    # 3. l6_collapsed_tarp_tent (3x2x2 = 12 parts: half-collapsed windbreak canvas shelter)
    tent_tex = {
        "tarp": "noclip_backrooms:block/level6/l6_prop_tarp_gray",
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "particle": "noclip_backrooms:block/level6/l6_prop_tarp_gray",
    }
    tent_parts = []
    for y in range(2):
        for z in range(2):
            for x in range(3):
                elems = []
                if y == 0:
                    if z == 1:
                        elems.append(box([0, 0, 13], [16, 16, 16], "tarp"))
                    if x == 0:
                        elems.append(box([0, 0, 0], [3, 16, 16], "tarp"))
                    elif x == 2:
                        elems.append(box([13, 0, 0], [16, 10, 16], "tarp"))
                    if x == 1 and z == 0:
                        elems.append(box([2, 0, 2], [14, 2, 14], "snow"))
                else:
                    # Sloping collapsed roof tarp (higher on left, sagging on right)
                    h_top = 12 - x * 3
                    elems.append(box([0, max(1, h_top - 3), 0], [16, h_top, 16], "tarp",
                                     {"origin": [8, h_top, 8], "axis": "z", "angle": -22.5}))
                    elems.append(box([2, h_top, 2], [14, min(16, h_top + 2), 14], "snow",
                                     {"origin": [8, h_top, 8], "axis": "z", "angle": -22.5}))
                tent_parts.append(elems)
    write_big_prop("l6_collapsed_tarp_tent", tent_parts, tent_tex)

    # 4. l6_camp_fire_ring (2x2 = 4 parts: dead frosted stone firepit with charred logs)
    fire_tex = {
        "rock": "noclip_backrooms:block/level6/l6_permafrost_rock",
        "wood": "noclip_backrooms:block/level6/l6_withered_shrub",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "particle": "noclip_backrooms:block/level6/l6_permafrost_rock",
    }
    write_big_prop("l6_camp_fire_ring", [
        [box([2, 0, 2], [16, 5, 8], "rock"), box([2, 0, 8], [8, 5, 16], "rock"), box([9, 0, 9], [16, 3, 16], "wood")],
        [box([0, 0, 2], [14, 5, 8], "rock"), box([8, 0, 8], [14, 5, 16], "rock"), box([0, 0, 9], [7, 3, 16], "snow")],
        [box([2, 0, 8], [16, 5, 14], "rock"), box([2, 0, 0], [8, 5, 8], "rock"), box([9, 0, 0], [16, 3, 7], "wood")],
        [box([0, 0, 8], [14, 5, 14], "rock"), box([8, 0, 0], [14, 5, 8], "rock"), box([0, 0, 0], [7, 2.5, 7], "wood")],
    ], fire_tex)


def main() -> None:
    make_textures()
    generate_models()
    print("Generated Level 6 B09 Frozen Almond Lake & Snow Picnic Outpost assets.")


if __name__ == "__main__":
    main()
