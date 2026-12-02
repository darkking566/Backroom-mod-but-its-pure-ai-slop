"""Generates Level 6 Batch B10 Upper Tundra Finale (#15 Monolith Clearing) assets.

Run from repo root:
  py -I tools/make_level6_b10_monolith.py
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
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * 2.6
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * 2.6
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
        np.full((h, w), 30, dtype=np.uint8),
        np.zeros((h, w), dtype=np.uint8),
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def make_textures() -> None:
    S, P = 128, 64
    yy, xx = np.mgrid[0:S, 0:S]

    # 1. l6_monolith_basalt (128px unnatural black-slate basalt with fractured seams)
    n1 = fbm(S, 1001, 4)
    n2 = fbm(S, 1002, 5)
    seam = ((np.abs((xx + (n1 * 18).astype(int)) % 64 - 32) < 2)
            | (np.abs((yy + (n2 * 14).astype(int)) % 64 - 32) < 2)).astype(np.float32)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((30, 32, 38)):
        rgb[..., c] = bc * (0.78 + 0.36 * n1) - seam * 12.0 + (n2 > 0.78) * 9.0
    save_pbr("l6_monolith_basalt", rgb, 0.72 + 0.16 * n1 - 0.35 * seam,
             np.full((S, S), 0.42), np.full((S, S), 0.05))

    # 2. l6_monolith_carved (128px deeply incised unknown wedge-glyphs on dark monolith basalt)
    n1 = fbm(S, 1003, 4)
    glyph = np.zeros((S, S), dtype=np.float32)
    # 4 horizontal bands of angular cuneiform-style incised marks
    for row in range(4):
        ry = 14 + row * 30
        glyph[ry:ry + 2, 10:118] = 1.0  # faint framing rule
        for col in range(5):
            cx = 16 + col * 22
            # Vertical wedge stem
            glyph[ry + 5:ry + 21, cx:cx + 3] = 1.0
            # Diagonal / horizontal cuneiform ticks deterministic per (row, col)
            pat = (row * 5 + col * 3) % 4
            if pat == 0:
                glyph[ry + 6:ry + 9, cx + 3:cx + 14] = 1.0
                glyph[ry + 14:ry + 17, cx + 3:cx + 11] = 1.0
            elif pat == 1:
                glyph[ry + 6:ry + 19, cx + 10:cx + 13] = 1.0
                glyph[ry + 11:ry + 14, cx + 3:cx + 11] = 1.0
            elif pat == 2:
                for k in range(10):
                    glyph[ry + 6 + k:ry + 8 + k, cx + 3 + k:cx + 5 + k] = 1.0
                glyph[ry + 17:ry + 20, cx + 3:cx + 13] = 1.0
            else:
                glyph[ry + 6:ry + 9, cx + 3:cx + 12] = 1.0
                glyph[ry + 12:ry + 15, cx + 6:cx + 14] = 1.0
                glyph[ry + 18:ry + 20, cx + 3:cx + 9] = 1.0
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, (bc, gc) in enumerate(((32, 82), (34, 96), (40, 112))):
        rgb[..., c] = bc * (0.80 + 0.34 * n1) * (1.0 - 0.65 * glyph) + gc * glyph * 0.85
    save_pbr("l6_monolith_carved", rgb, 0.76 + 0.14 * n1 - 0.55 * glyph,
             0.38 + 0.30 * glyph, np.full((S, S), 0.06))

    # 3. l6_tripod_metal (64px M.E.G. weathered olive-gunmetal aluminum survey equipment)
    n1 = fbm(P, 1004, 3)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((88, 94, 82)):
        rgb[..., c] = bc * (0.82 + 0.30 * n1)
    save_pbr("l6_tripod_metal", rgb, 0.55 + 0.18 * n1, np.full((P, P), 0.64), np.full((P, P), 0.72))

    # 4. l6_tripod_screen (64px flickering static-corrupted survey oscilloscope screen)
    py, px = np.mgrid[0:P, 0:P]
    n1 = fbm(P, 1005, 3)
    scan = ((py % 4) == 0).astype(np.float32)
    wave = (np.abs(py - (32 + 12 * np.sin(px * 0.25))) < 2.2).astype(np.float32)
    border = ((px < 5) | (px >= P - 5) | (py < 5) | (py >= P - 5)).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (bg, fg, br) in enumerate(((18, 86, 52), (42, 185, 56), (46, 178, 52))):
        val = bg * (0.8 + 0.3 * n1) * (1.0 - 0.2 * scan) + fg * wave
        rgb[..., c] = np.where(border > 0.5, br, val)
    save_pbr("l6_tripod_screen", rgb, 0.60 - 0.12 * border, np.full((P, P), 0.85), np.full((P, P), 0.10))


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
            # Clip elements to [-16, 32] per cell; assign element to cell containing its center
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
    cube_block("l6_monolith_basalt")
    cube_block("l6_monolith_carved")

    # 1. l6_monolith_apex (3x3x1, 9 parts: tapered pyramidal spire rising 2 full blocks 0..32)
    apex_tex = {
        "basalt": "noclip_backrooms:block/level6/l6_monolith_basalt",
        "carved": "noclip_backrooms:block/level6/l6_monolith_carved",
    }
    apex_elems = [
        # Lower tapered collar (3x3 footprint: 0..48 x 0..48, height 0..10)
        box([2, 0, 2], [16, 10, 16], "carved"),
        box([16, 0, 2], [32, 10, 16], "carved"),
        box([32, 0, 2], [46, 10, 16], "carved"),
        box([2, 0, 16], [16, 10, 32], "carved"),
        box([16, 0, 16], [32, 14, 32], "basalt"),
        box([32, 0, 16], [46, 10, 32], "carved"),
        box([2, 0, 32], [16, 10, 46], "carved"),
        box([16, 0, 32], [32, 10, 46], "carved"),
        box([32, 0, 32], [46, 10, 46], "carved"),
        # Mid stepped pyramid shoulder (y=10..20)
        box([10, 10, 10], [16, 16, 16], "basalt"),
        box([16, 10, 10], [32, 16, 16], "carved"),
        box([32, 10, 10], [38, 16, 16], "basalt"),
        box([10, 10, 16], [16, 16, 32], "carved"),
        box([32, 10, 16], [38, 16, 32], "carved"),
        box([10, 10, 32], [16, 16, 38], "basalt"),
        box([16, 10, 32], [32, 16, 38], "carved"),
        box([32, 10, 32], [38, 16, 38], "basalt"),
        # Upper pyramid & sharp peak in center tile (16..32, y=14..32)
        box([16, 14, 16], [32, 22, 32], "carved"),
        box([19, 22, 19], [29, 28, 29], "basalt"),
        box([22, 28, 22], [26, 32, 26], "basalt"),
    ]
    build_big_prop("l6_monolith_apex", 3, 3, 1, apex_tex, apex_elems)

    # 2. l6_crystal_pillar_broken (2x2x3, 12 parts: fractured basalt pillar with glowing cyan crystal shards)
    pillar_tex = {
        "basalt": "noclip_backrooms:block/level6/l6_monolith_basalt",
        "carved": "noclip_backrooms:block/level6/l6_monolith_carved",
        "crys": "noclip_backrooms:block/level6/l6_marked_crystal_cluster",
    }
    pillar_elems = [
        # Base plinth (y=0..14)
        box([2, 0, 2], [16, 14, 16], "basalt"),
        box([16, 0, 2], [30, 14, 16], "basalt"),
        box([2, 0, 16], [16, 14, 30], "basalt"),
        box([16, 0, 16], [30, 14, 30], "basalt"),
        # Fractured mid shaft (y=14..32)
        box([4, 14, 4], [16, 32, 16], "carved"),
        box([16, 14, 4], [28, 28, 16], "carved"),
        box([4, 14, 16], [16, 30, 28], "carved"),
        box([16, 14, 16], [28, 24, 28], "basalt"),
        # Jagged broken top + glowing cyan crystal spears (y=28..46)
        box([6, 32, 6], [15, 42, 15], "basalt"),
        box([10, 32, 10], [16, 46, 16], "crys", {"origin": [13, 36, 13], "axis": "z", "angle": 22.5}),
        box([17, 28, 8], [23, 44, 14], "crys", {"origin": [20, 34, 11], "axis": "z", "angle": -22.5}),
        box([8, 30, 18], [14, 43, 24], "crys", {"origin": [11, 34, 21], "axis": "x", "angle": 22.5}),
        box([18, 24, 18], [24, 38, 24], "crys"),
    ]
    build_big_prop("l6_crystal_pillar_broken", 2, 2, 3, pillar_tex, pillar_elems)

    # 3. l6_survey_tripod_dead (2x2x2, 8 parts: M.E.G. abandoned survey tripod + oscilloscope + field battery)
    tripod_tex = {
        "metal": "noclip_backrooms:block/level6/l6_tripod_metal",
        "screen": "noclip_backrooms:block/level6/l6_tripod_screen",
        "crate": "noclip_backrooms:block/level6/l6_prop_frost_crate",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
    }
    tripod_elems = [
        # Three splayed legs (y=0..16)
        box([4, 0, 5], [7, 16, 8], "metal", {"origin": [6, 8, 6], "axis": "z", "angle": -22.5}),
        box([24, 0, 5], [27, 16, 8], "metal", {"origin": [25, 8, 6], "axis": "z", "angle": 22.5}),
        box([14, 0, 24], [17, 16, 27], "metal", {"origin": [15, 8, 25], "axis": "x", "angle": -22.5}),
        # Lower leg braces + field battery pack at foot
        box([8, 6, 8], [16, 8, 16], "metal"),
        box([16, 6, 8], [24, 8, 16], "metal"),
        box([19, 0, 18], [29, 7, 27], "crate"),
        box([20, 7, 19], [28, 8, 26], "snow"),
        # Upper tripod collar & oscilloscope survey head (y=16..29)
        box([11, 16, 11], [21, 19, 21], "metal"),
        box([9, 19, 10], [23, 28, 22], "metal"),
        box([10, 20, 9.5], [22, 27, 10.5], "screen"),
        box([10, 28, 11], [22, 29.5, 21], "snow"),
        # Sighting lens hood sticking forward
        box([13, 21, 6], [19, 26, 10], "metal"),
    ]
    build_big_prop("l6_survey_tripod_dead", 2, 2, 2, tripod_tex, tripod_elems)

    # 4. l6_monolith_rubble_slab (3D fractured carved basalt slabs scattered on clearing steps)
    write_json(MODELS / "l6_monolith_rubble_slab.json", {
        "textures": {
            "basalt": "noclip_backrooms:block/level6/l6_monolith_basalt",
            "carved": "noclip_backrooms:block/level6/l6_monolith_carved",
            "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
            "particle": "noclip_backrooms:block/level6/l6_monolith_basalt",
        },
        "elements": [
            box([1, 0, 2], [11, 3, 12], "carved"),
            box([8, 0, 8], [15, 2.2, 15], "basalt", {"origin": [11, 1, 11], "axis": "y", "angle": 22.5}),
            box([2, 3, 3], [7, 4, 8], "snow"),
            box([11, 0, 1], [15, 1.8, 6], "basalt"),
        ],
    })
    write_json(STATES / "l6_monolith_rubble_slab.json", {
        "variants": {"": {"model": "noclip_backrooms:block/level6/l6_monolith_rubble_slab"}}
    })
    write_json(ITEMS / "l6_monolith_rubble_slab.json", {
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_monolith_rubble_slab"}
    })


if __name__ == "__main__":
    make_textures()
    make_models()
    print("B10 monolith clearing assets generated successfully.")
