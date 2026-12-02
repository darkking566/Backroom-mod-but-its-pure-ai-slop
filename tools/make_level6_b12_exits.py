"""Generates Level 6 Batch B12 Lower Tier Dual Exits (#17 Abyssal Cave Rift -> L8 & #18 Bright Ocean Exit -> L7) assets.

Run from repo root:
  py -I tools/make_level6_b12_exits.py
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
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * 2.5
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * 2.5
    nx, ny, nz = -dx, -dy, np.ones_like(h_f)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    n_img = np.dstack([
        np.clip((nx * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((ny * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((0.72 + 0.28 * h_f) * 255, 0, 255).astype(np.uint8),
        np.clip(h_f * 255, 1, 255).astype(np.uint8),
    ])
    Image.fromarray(n_img, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    s_img = np.dstack([
        np.clip(smooth * 255, 0, 255).astype(np.uint8),
        np.clip(f0 * 255, 0, 255).astype(np.uint8),
        np.full((h, w), 28, dtype=np.uint8),
        np.zeros((h, w), dtype=np.uint8),
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def make_textures() -> None:
    S, P = 128, 64
    yy, xx = np.mgrid[0:S, 0:S]

    # 1. l6_barnacle_wet_stone (128px salt-soaked coastal concrete stone with algae & pale barnacle clusters)
    n1 = fbm(S, 1201, 4)
    n2 = fbm(S, 1202, 5)
    algae = np.clip((n1 - 0.50) * 3.0, 0.0, 1.0)
    barnacle = (n2 > 0.78).astype(np.float32)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, (sc, ac, bc) in enumerate(((56, 36, 168), (64, 68, 166), (68, 52, 154))):
        base = sc * (1.0 - 0.55 * algae) + ac * 0.55 * algae
        rgb[..., c] = base * (0.80 + 0.32 * n1) * (1.0 - 0.75 * barnacle) + bc * 0.75 * barnacle
    save_pbr("l6_barnacle_wet_stone", rgb, 0.55 + 0.20 * n1 + 0.25 * barnacle,
             0.78 - 0.40 * barnacle, np.full((S, S), 0.06))

    # 2. l6_cave_rift_portal (128px deep limestone-obsidian abyssal fissure rock)
    n1 = fbm(S, 1203, 4)
    rad = np.hypot(xx - 64.0, yy - 64.0) / 64.0
    void_core = np.clip(1.0 - rad * 1.15, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((26, 28, 32)):
        rgb[..., c] = bc * (0.45 + 0.55 * n1) * (1.0 - 0.78 * void_core)
    save_pbr("l6_cave_rift_portal", rgb, 0.50 - 0.42 * void_core + 0.15 * n1,
             np.full((S, S), 0.35), np.full((S, S), 0.04))

    # 3. l6_seawater_door_wood (64px waterlogged pale weathered marine oak door planks)
    py, px = np.mgrid[0:P, 0:P]
    n1 = fbm(P, 1204, 3)
    plank = ((px % 16) < 2).astype(np.float32)
    wet_base = np.clip((py - 40.0) / 24.0, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((126, 98, 72)):
        rgb[..., c] = bc * (0.80 + 0.28 * n1) * (1.0 - 0.32 * wet_base) - plank * 24.0
    save_pbr("l6_seawater_door_wood", rgb, 0.65 - 0.28 * plank + 0.12 * n1,
             0.35 + 0.52 * wet_base, np.full((P, P), 0.05))

    # 4. l6_ocean_foam (64px cold foaming turquoise-white seawater seeping under the Level 7 exit door)
    n1 = fbm(P, 1205, 4)
    foam = np.clip((n1 - 0.46) * 2.8, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (wc, fc) in enumerate(((46, 215), (108, 232), (138, 240))):
        rgb[..., c] = wc * (1.0 - foam) + fc * foam
    save_pbr("l6_ocean_foam", rgb, 0.60 + 0.22 * foam,
             np.full((P, P), 0.92), np.full((P, P), 0.08))

    # 5. l6_lifebuoy_red (64px vivid marine safety orange-red with white reflective stripes)
    n1 = fbm(P, 1206, 3)
    stripe = ((px >= 24) & (px < 40)).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (rc, wc) in enumerate(((208, 232), (56, 234), (44, 236))):
        rgb[..., c] = (rc * (1.0 - stripe) + wc * stripe) * (0.86 + 0.18 * n1)
    save_pbr("l6_lifebuoy_red", rgb, 0.62 + 0.12 * n1,
             np.full((P, P), 0.55), np.full((P, P), 0.05))


def box(f, t, tex, rot=None):
    el = {"from": list(f), "to": list(t),
          "faces": {face: {"texture": f"#{tex}"} for face in ("north", "south", "east", "west", "up", "down")}}
    if rot:
        el["rotation"] = rot
    return el


def cube_block(name: str) -> None:
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"noclip_backrooms:block/level6/{name}"},
    })
    write_json(STATES / f"{name}.json", {"variants": {"": {"model": f"noclip_backrooms:block/level6/{name}"}}})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}})


def build_big_prop(name: str, w: int, d: int, h: int, textures: dict, elements: list) -> None:
    total = w * d * h
    for p in range(total):
        cx = p % w
        cz = (p // w) % d
        cy = p // (w * d)
        ox, oy, oz = cx * 16, cy * 16, cz * 16
        cell_elems = []
        for el in elements:
            f = [el["from"][0] - ox, el["from"][1] - oy, el["from"][2] - oz]
            t = [el["to"][0] - ox, el["to"][1] - oy, el["to"][2] - oz]
            mid = [(f[i] + t[i]) * 0.5 for i in range(3)]
            in_x = (0 <= mid[0] < 16) or (cx == 0 and mid[0] < 0) or (cx == w - 1 and mid[0] >= 16)
            in_y = (0 <= mid[1] < 16) or (cy == 0 and mid[1] < 0) or (cy == h - 1 and mid[1] >= 16)
            in_z = (0 <= mid[2] < 16) or (cz == 0 and mid[2] < 0) or (cz == d - 1 and mid[2] >= 16)
            if in_x and in_y and in_z:
                cf = [max(-16, min(32, v)) for v in f]
                ct = [max(-16, min(32, v)) for v in t]
                ne = {"from": cf, "to": ct, "faces": el["faces"]}
                if "rotation" in el:
                    r = dict(el["rotation"])
                    r["origin"] = [el["rotation"]["origin"][0] - ox, el["rotation"]["origin"][1] - oy, el["rotation"]["origin"][2] - oz]
                    ne["rotation"] = r
                cell_elems.append(ne)
        if not cell_elems:
            cell_elems = [box([7, 0, 7], [9, 1, 9], next(iter(textures.keys())))]
        write_json(MODELS / f"{name}_p{p}.json", {
            "textures": {**textures, "particle": next(iter(textures.values()))},
            "elements": cell_elems,
        })

    variants = {}
    for facing, yrot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for p in range(12):
            m = f"noclip_backrooms:block/level6/{name}_p{min(p, total - 1)}"
            variants[f"facing={facing},part={p}"] = {"model": m, "y": yrot} if yrot else {"model": m}
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level6/{name}_p0"})
    write_json(STATES / f"{name}.json", {"variants": variants})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}})


def make_models() -> None:
    cube_block("l6_barnacle_wet_stone")
    cube_block("l6_cave_rift_portal")

    # 1. l6_rift_gangplank (2x3x1, 6 parts: makeshift steel plank bridge spanning the broken catwalk gap to Level 8 cave)
    plank_tex = {
        "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
    }
    plank_elems = [
        # Two long heavy side runners (z=0..48)
        box([2, 12, 0], [5, 16, 16], "steel"),
        box([27, 12, 0], [30, 16, 16], "steel"),
        box([2, 12, 16], [5, 16, 32], "steel"),
        box([27, 12, 16], [30, 16, 32], "steel"),
        box([2, 12, 32], [5, 16, 48], "steel"),
        box([27, 12, 32], [30, 16, 48], "steel"),
        # Bolted steel & plank deck plates across the 3-block span
        box([5, 13, 1], [27, 16, 15], "steel"),
        box([5, 13.5, 17], [27, 16, 31], "wood"),
        box([5, 13, 33], [27, 16, 47], "steel"),
    ]
    build_big_prop("l6_rift_gangplank", 2, 3, 1, plank_tex, plank_elems)

    # 2. l6_mycelium_curtain (pure 3D hanging dark fungal tendrils & web strands — zero alpha seams!)
    write_json(MODELS / "l6_mycelium_curtain.json", {
        "textures": {
            "mold": "noclip_backrooms:block/level6/l6_abyssal_mold_cap",
            "wall": "noclip_backrooms:block/level6/l6_cavern_mold_wall",
            "particle": "noclip_backrooms:block/level6/l6_abyssal_mold_cap",
        },
        "elements": [
            box([2, 4, 6], [4, 16, 8], "mold"),
            box([7, 1, 7], [9, 16, 9], "wall"),
            box([12, 6, 6], [14, 16, 8], "mold"),
            box([3, 10, 6.5], [13, 12, 7.8], "mold"),
            box([5, 5, 7], [11, 7, 8.5], "wall"),
        ],
    })
    write_json(STATES / "l6_mycelium_curtain.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_mycelium_curtain"}}})
    write_json(ITEMS / "l6_mycelium_curtain.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_mycelium_curtain"}})

    # 3. l6_piton_helmet_relic (2x1x1, 2 parts: cracked yellow M.E.G. hard-hat, hammered pitons & coiled climbing rope)
    relic_tex = {
        "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "rope": "noclip_backrooms:block/level6/l6_prop_pack_canvas",
        "helm": "noclip_backrooms:block/level6/l6_cavern_warning_sign",
    }
    relic_elems = [
        # Cracked hard-hat on left (x=2..12)
        box([3, 0, 3], [12, 5, 12], "helm"),
        box([2, 0, 2], [13, 1.5, 13], "helm"),
        # Coiled climbing rope & hammered iron pitons on right (x=17..29)
        box([18, 0, 4], [28, 3.5, 13], "rope"),
        box([19, 3.5, 5], [27, 6, 12], "rope"),
        box([16, 0, 1], [18, 9, 3], "steel", {"origin": [17, 4, 2], "axis": "z", "angle": 22.5}),
        box([28, 0, 11], [30, 8, 13], "steel", {"origin": [29, 4, 12], "axis": "x", "angle": -22.5}),
    ]
    build_big_prop("l6_piton_helmet_relic", 2, 1, 1, relic_tex, relic_elems)

    # 4. l6_bright_fluorescent_lit (blazing intact twin-tube ceiling fluorescent for the Anomalous Bright Corridor)
    write_json(MODELS / "l6_bright_fluorescent_lit.json", {
        "textures": {
            "housing": "noclip_backrooms:block/level6/l6_bright_white_tile",
            "tube": "noclip_backrooms:block/level6/l6_prop_bulb_lit",
            "particle": "noclip_backrooms:block/level6/l6_prop_bulb_lit",
        },
        "elements": [
            box([1, 14, 3], [15, 16, 13], "housing"),
            box([2, 12.5, 4.5], [14, 14, 7], "tube"),
            box([2, 12.5, 9], [14, 14, 11.5], "tube"),
        ],
    })
    write_json(STATES / "l6_bright_fluorescent_lit.json", {
        "variants": {
            "facing=north": {"model": "noclip_backrooms:block/level6/l6_bright_fluorescent_lit"},
            "facing=east": {"model": "noclip_backrooms:block/level6/l6_bright_fluorescent_lit", "y": 90},
            "facing=south": {"model": "noclip_backrooms:block/level6/l6_bright_fluorescent_lit", "y": 180},
            "facing=west": {"model": "noclip_backrooms:block/level6/l6_bright_fluorescent_lit", "y": 270},
        }
    })
    write_json(ITEMS / "l6_bright_fluorescent_lit.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_bright_fluorescent_lit"}})

    # 5. l6_lifebuoy_rack (3D marine orange-white lifebuoy ring hung on wall bracket at north face z=0..3)
    write_json(MODELS / "l6_lifebuoy_rack.json", {
        "textures": {
            "buoy": "noclip_backrooms:block/level6/l6_lifebuoy_red",
            "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
            "particle": "noclip_backrooms:block/level6/l6_lifebuoy_red",
        },
        "elements": [
            box([6, 12, 0], [10, 15, 2.5], "steel"),
            box([3, 11, 1], [13, 14, 3.5], "buoy"),
            box([3, 2, 1], [13, 5, 3.5], "buoy"),
            box([2, 4, 1], [5, 12, 3.5], "buoy"),
            box([11, 4, 1], [14, 12, 3.5], "buoy"),
        ],
    })
    write_json(STATES / "l6_lifebuoy_rack.json", {
        "variants": {
            "facing=north": {"model": "noclip_backrooms:block/level6/l6_lifebuoy_rack"},
            "facing=east": {"model": "noclip_backrooms:block/level6/l6_lifebuoy_rack", "y": 90},
            "facing=south": {"model": "noclip_backrooms:block/level6/l6_lifebuoy_rack", "y": 180},
            "facing=west": {"model": "noclip_backrooms:block/level6/l6_lifebuoy_rack", "y": 270},
        }
    })
    write_json(ITEMS / "l6_lifebuoy_rack.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_lifebuoy_rack"}})

    # 6. l6_seawater_exit_door (2x1x2, 4 parts: swollen wet wooden double door with foaming seawater seeping beneath!)
    door_tex = {
        "wood": "noclip_backrooms:block/level6/l6_seawater_door_wood",
        "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "foam": "noclip_backrooms:block/level6/l6_ocean_foam",
    }
    door_elems = [
        # Heavy wooden frame jambs & lintel
        box([0, 0, 5], [3, 32, 11], "wood"),
        box([29, 0, 5], [32, 32, 11], "wood"),
        box([0, 29, 5], [32, 32, 11], "wood"),
        # Swollen double wooden door leaves
        box([3, 1.5, 6.5], [15.5, 29, 9.5], "wood"),
        box([16.5, 1.5, 6.5], [29, 29, 9.5], "wood"),
        # Brass/rusted handles & ocean hinges
        box([13, 13, 5.5], [14.8, 17, 10.5], "steel"),
        box([17.2, 13, 5.5], [19, 17, 10.5], "steel"),
        # Foaming turquoise-white seawater puddle seeping out under the threshold!
        box([1, 0, 1], [31, 1.6, 15], "foam"),
    ]
    build_big_prop("l6_seawater_exit_door", 2, 1, 2, door_tex, door_elems)


if __name__ == "__main__":
    make_textures()
    make_models()
    print("B12 dual exit assets generated successfully.")
