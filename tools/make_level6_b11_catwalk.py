"""Generates Level 6 Batch B11 Lower Tier (#16 Rickety Mold Catwalk) assets.

Run from repo root:
  py -I tools/make_level6_b11_catwalk.py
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

    # 1. l6_cavern_wet_rock (128px dark glistening damp cavern rock)
    n1 = fbm(S, 1101, 4)
    n2 = fbm(S, 1102, 5)
    drip = np.exp(-((np.sin(xx * 0.14 + n1 * 3.0)) ** 2) * 18.0) * (0.4 + 0.6 * n2)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((38, 42, 46)):
        rgb[..., c] = bc * (0.72 + 0.44 * n1) - drip * 10.0 + (n2 > 0.72) * 8.0
    save_pbr("l6_cavern_wet_rock", rgb, 0.55 + 0.35 * n1 - 0.12 * drip,
             0.55 + 0.30 * drip, np.full((S, S), 0.06))

    # 2. l6_cavern_mold_wall (128px wet rock overgrown with thick olive-black & violet-black abyssal mold)
    n1 = fbm(S, 1103, 4)
    n2 = fbm(S, 1104, 4)
    mold = np.clip((n2 - 0.40) * 3.0, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, (rc, mc) in enumerate(((38, 34), (42, 52), (46, 36))):
        rgb[..., c] = rc * (1.0 - mold) * (0.76 + 0.36 * n1) + mc * mold * (0.75 + 0.45 * n2)
    save_pbr("l6_cavern_mold_wall", rgb, 0.50 + 0.25 * n1 + 0.20 * mold,
             0.62 - 0.32 * mold, np.full((S, S), 0.05))

    # 3. l6_abyssal_mold_cap (64px fleshy deep-purple/olive-black fungal cap for giant mold clusters)
    n1 = fbm(P, 1105, 3)
    n2 = fbm(P, 1106, 4)
    spots = (n2 > 0.72).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (bc, sc) in enumerate(((46, 98), (38, 114), (56, 72))):
        rgb[..., c] = bc * (0.75 + 0.45 * n1) * (1.0 - 0.5 * spots) + sc * spots * 0.6
    save_pbr("l6_abyssal_mold_cap", rgb, 0.60 + 0.25 * n1 + 0.12 * spots,
             np.full((P, P), 0.35), np.full((P, P), 0.04))

    # 4. l6_rusted_catwalk_steel (64px pitted corroded iron-orange/gunmetal catwalk steel)
    n1 = fbm(P, 1107, 3)
    rust = np.clip((n1 - 0.48) * 3.2, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (mc, rc) in enumerate(((66, 118), (70, 66), (76, 44))):
        rgb[..., c] = mc * (1.0 - rust) + rc * rust
    save_pbr("l6_rusted_catwalk_steel", rgb, 0.62 - 0.18 * rust,
             0.65 - 0.42 * rust, 0.78 - 0.65 * rust)

    # 5. l6_cavern_warning_sign (64px yellow/black weathered abyssal drop warning placard)
    py, px = np.mgrid[0:P, 0:P]
    n1 = fbm(P, 1108, 3)
    stripe = (((px + py) // 8) % 2 == 0).astype(np.float32)
    inner = ((px >= 8) & (px < P - 8) & (py >= 10) & (py < P - 10)).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (yc, kc) in enumerate(((176, 30), (144, 30), (42, 32))):
        border_col = yc * stripe + kc * (1.0 - stripe)
        inner_col = yc * 0.85 * (0.75 + 0.35 * n1)
        rgb[..., c] = np.where(inner > 0.5, inner_col, border_col) * (0.78 + 0.30 * n1)
    save_pbr("l6_cavern_warning_sign", rgb, 0.60 + 0.12 * n1,
             np.full((P, P), 0.48), np.full((P, P), 0.35))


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
    cube_block("l6_cavern_wet_rock")
    cube_block("l6_cavern_mold_wall")

    # 1. l6_catwalk_grate (pure 3D perforated rusted steel grating slab at y=12..16)
    grate_elems = [
        # Outer frame rails
        box([0, 12, 0], [16, 16, 2], "steel"),
        box([0, 12, 14], [16, 16, 16], "steel"),
        box([0, 12, 2], [2, 16, 14], "steel"),
        box([14, 12, 2], [16, 16, 14], "steel"),
        # Cross slats leaving open air gaps underneath
        box([2, 14, 4], [14, 16, 6], "steel"),
        box([2, 14, 7.5], [14, 16, 9.5], "steel"),
        box([2, 14, 11], [14, 16, 13], "steel"),
        box([5, 13, 2], [7, 15, 14], "steel"),
        box([9, 13, 2], [11, 15, 14], "steel"),
    ]
    write_json(MODELS / "l6_catwalk_grate.json", {
        "textures": {
            "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
            "particle": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        },
        "elements": grate_elems,
    })
    write_json(STATES / "l6_catwalk_grate.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_catwalk_grate"}}})
    write_json(ITEMS / "l6_catwalk_grate.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_catwalk_grate"}})

    # 2. l6_catwalk_loose_grate (sagging, tilted, cracked rusted grate panel!)
    loose_elems = [
        box([0, 11, 0], [16, 14.5, 2], "steel"),
        box([0, 11, 14], [16, 14.5, 16], "steel"),
        box([1, 11.5, 2], [3, 14.5, 14], "steel"),
        box([13, 11.5, 2], [15, 14.5, 14], "steel"),
        box([2, 12, 4], [14, 14, 6], "steel", {"origin": [8, 13, 5], "axis": "z", "angle": -22.5}),
        box([2, 12.5, 9], [14, 14.5, 11.5], "steel", {"origin": [8, 13, 10], "axis": "z", "angle": 22.5}),
    ]
    write_json(MODELS / "l6_catwalk_loose_grate.json", {
        "textures": {
            "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
            "particle": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        },
        "elements": loose_elems,
    })
    write_json(STATES / "l6_catwalk_loose_grate.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_catwalk_loose_grate"}}})
    write_json(ITEMS / "l6_catwalk_loose_grate.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_catwalk_loose_grate"}})

    # 3. l6_catwalk_railing (facing-aware crooked rusted industrial handrail along north edge z=0..2)
    rail_elems = [
        box([1, 0, 0.5], [3, 16, 2.5], "steel"),
        box([13, 0, 0.5], [15, 15, 2.5], "steel", {"origin": [14, 8, 1.5], "axis": "x", "angle": -22.5}),
        box([0, 14, 0.5], [16, 16, 2.5], "steel"),
        box([0, 7, 0.7], [16, 8.8, 2.3], "steel"),
        box([0, 0, 0.3], [16, 2, 2.7], "steel"),
    ]
    write_json(MODELS / "l6_catwalk_railing.json", {
        "textures": {
            "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
            "particle": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        },
        "elements": rail_elems,
    })
    write_json(STATES / "l6_catwalk_railing.json", {
        "variants": {
            "facing=north": {"model": "noclip_backrooms:block/level6/l6_catwalk_railing"},
            "facing=east": {"model": "noclip_backrooms:block/level6/l6_catwalk_railing", "y": 90},
            "facing=south": {"model": "noclip_backrooms:block/level6/l6_catwalk_railing", "y": 180},
            "facing=west": {"model": "noclip_backrooms:block/level6/l6_catwalk_railing", "y": 270},
        }
    })
    write_json(ITEMS / "l6_catwalk_railing.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_catwalk_railing"}})

    # 4. l6_hanging_chain_long (pure 3D interlocking rusted chain links spanning y=0..16)
    chain_elems = [
        box([7, 0, 6.2], [9, 4.5, 9.8], "steel"),
        box([6.2, 3.5, 7], [9.8, 8.5, 9], "steel"),
        box([7, 7.5, 6.2], [9, 12.5, 9.8], "steel"),
        box([6.2, 11.5, 7], [9.8, 16, 9], "steel"),
    ]
    write_json(MODELS / "l6_hanging_chain_long.json", {
        "textures": {
            "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
            "particle": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        },
        "elements": chain_elems,
    })
    write_json(STATES / "l6_hanging_chain_long.json", {"variants": {"": {"model": "noclip_backrooms:block/level6/l6_hanging_chain_long"}}})
    write_json(ITEMS / "l6_hanging_chain_long.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_hanging_chain_long"}})

    # 5. l6_giant_mold_cluster (2x2x2, 8 parts: massive abyssal black-violet fungal colony)
    mold_tex = {
        "cap": "noclip_backrooms:block/level6/l6_abyssal_mold_cap",
        "wall": "noclip_backrooms:block/level6/l6_cavern_mold_wall",
    }
    mold_elems = [
        # Bulbous fungal root mass (y=0..12)
        box([2, 0, 2], [16, 10, 16], "wall"),
        box([14, 0, 4], [29, 9, 18], "wall"),
        box([4, 0, 14], [18, 8, 28], "wall"),
        box([16, 0, 16], [30, 11, 30], "wall"),
        # Thick fungal stalks (y=8..24)
        box([7, 9, 7], [14, 24, 14], "wall"),
        box([18, 8, 17], [25, 21, 24], "wall"),
        box([19, 8, 6], [24, 17, 11], "wall"),
        # Giant umbrella-like abyssal mold caps (y=16..31)
        box([2, 22, 2], [18, 30, 18], "cap"),
        box([5, 30, 5], [15, 32, 15], "cap"),
        box([14, 19, 14], [30, 26, 30], "cap"),
        box([17, 26, 17], [27, 28, 27], "cap"),
        box([16, 15, 3], [28, 20, 15], "cap"),
    ]
    build_big_prop("l6_giant_mold_cluster", 2, 2, 2, mold_tex, mold_elems)

    # 6. l6_catwalk_bracket (1x2x2, 4 parts: cantilevered rusted steel I-beam gusset supporting catwalk)
    br_tex = {
        "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
    }
    br_elems = [
        # Horizontal top ledger beam under catwalk (y=26..32, z=0..32)
        box([5, 26, 0], [11, 32, 16], "steel"),
        box([5, 26, 16], [11, 32, 32], "steel"),
        # Vertical anchor column bolted to cavern wall at z=0..6
        box([4, 0, 0], [12, 32, 6], "steel"),
        # Diagonal knee brace rising from lower wall toward outer catwalk edge
        box([6, 8, 6], [10, 14, 24], "steel", {"origin": [8, 11, 15], "axis": "x", "angle": 45}),
        box([6, 18, 14], [10, 24, 30], "steel", {"origin": [8, 21, 22], "axis": "x", "angle": 45}),
    ]
    build_big_prop("l6_catwalk_bracket", 1, 2, 2, br_tex, br_elems)

    # 7. l6_cavern_rope_reel (2x2x1, 4 parts: survey rope spool, piton crate & yellow-black drop warning sign)
    reel_tex = {
        "steel": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "wood": "noclip_backrooms:block/level6/l6_prop_frost_crate",
        "rope": "noclip_backrooms:block/level6/l6_prop_pack_canvas",
        "sign": "noclip_backrooms:block/level6/l6_cavern_warning_sign",
    }
    reel_elems = [
        # Coiled survey rope drum on left (x=2..14, z=3..14)
        box([2, 0, 3], [14, 2, 14], "wood"),
        box([4, 2, 5], [12, 10, 12], "rope"),
        box([2, 10, 3], [14, 12, 14], "wood"),
        # Warning placard on rusted tripod stand (x=17..30, z=4..12)
        box([18, 0, 7], [20, 15, 9], "steel"),
        box([27, 0, 7], [29, 15, 9], "steel"),
        box([17, 7, 6.5], [30, 16, 9.5], "sign"),
        # Piton & carabiner metal supply box (x=6..18, z=18..28)
        box([6, 0, 18], [18, 8, 28], "steel"),
        box([20, 0, 19], [28, 5, 27], "wood"),
    ]
    build_big_prop("l6_cavern_rope_reel", 2, 2, 1, reel_tex, reel_elems)


if __name__ == "__main__":
    make_textures()
    make_models()
    print("B11 rickety mold catwalk assets generated successfully.")
