#!/usr/bin/env python3
"""
M02 Asset Generator for Level 6 Super Megastructure:
The Anechoic Monolith Chasm (零號無響碑淵).

Generates:
  - 11 new 128px/64px labPBR textures (base + _n + _s) in both default & realistic packs:
      * l6_abyss_wedge_wall_0..2 (128px, 3 anti-homogenization variants)
      * l6_abyss_glyph_dormant, l6_abyss_glyph_pulse (128px, dormant vs cyan-white emissive runes)
      * l6_deep_tar_pool (128px, ultra-glossy viscous black crude tar)
      * l6_abyss_cable_strut (128px, twisted steel suspension cable)
      * l6_abyss_brass, l6_abyss_gunmetal, l6_abyss_crystal_core, l6_abyss_cable_reel (64px prop materials)
  - Blockstates, item definitions, and exact [0..16] cell-clipped multi-block 3D models for:
      * 4 structural blocks: l6_abyss_wedge_wall, l6_abyss_glyph_stone, l6_deep_tar_pool, l6_abyss_cable_strut
      * 5 high-readability 3D props:
          1. l6_thumper_wind_bell (2x2x3)
          2. l6_thumper_tuning_fork (2x2x3)
          3. l6_thumper_sub_hammer (2x2x3)
          4. l6_cable_anchor_winch (2x3x2)
          5. l6_sanctum_resonance_core (2x2x3)
"""

import json
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REALISTIC = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"

TEX_DEF = ASSETS / "textures/block/level6"
TEX_REAL = REALISTIC / "textures/block/level6"
MODELS = ASSETS / "models/block/level6"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"

for d in (TEX_DEF, TEX_REAL, MODELS, STATES, ITEMS):
    d.mkdir(parents=True, exist_ok=True)


def fbm(size: int, seed: int, octaves: int = 4) -> np.ndarray:
    rng = np.random.default_rng(seed)
    acc = np.zeros((size, size), dtype=np.float32)
    amp = 0.5
    for o in range(octaves):
        grid = max(4, size >> (octaves - 1 - o))
        noise = rng.random((grid, grid), dtype=np.float32)
        up = np.array(
            Image.fromarray((noise * 255).astype(np.uint8)).resize((size, size), Image.Resampling.BILINEAR),
            dtype=np.float32,
        ) / 255.0
        acc += up * amp
        amp *= 0.5
    acc -= acc.min()
    if acc.max() > 1e-6:
        acc /= acc.max()
    return acc


def save_pbr(name: str, rgb: np.ndarray, height: np.ndarray,
             smooth: np.ndarray, f0: np.ndarray, emissive: np.ndarray | None = None,
             normal_strength: float = 2.6):
    """Save default 16px/64px/128px base PNG and realistic labPBR (_n, _s) trio."""
    h, w, _ = rgb.shape
    base_img = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), "RGB")
    base_img.save(TEX_DEF / f"{name}.png")
    base_img.save(TEX_REAL / f"{name}.png")

    # Compute labPBR normal map (R=nx, G=ny, B=ao, A=height)
    dx = np.roll(height, -1, axis=1) - np.roll(height, 1, axis=1)
    dy = np.roll(height, -1, axis=0) - np.roll(height, 1, axis=0)
    nx = -dx * normal_strength
    ny = -dy * normal_strength
    nz = np.ones_like(height)
    norm = np.sqrt(nx * nx + ny * ny + nz * nz)
    nx /= norm
    ny /= norm
    ao = np.clip(0.55 + 0.45 * height, 0.0, 1.0)
    n_rgba = np.zeros((h, w, 4), dtype=np.uint8)
    n_rgba[..., 0] = np.clip((nx * 0.5 + 0.5) * 255, 0, 255)
    n_rgba[..., 1] = np.clip((ny * 0.5 + 0.5) * 255, 0, 255)
    n_rgba[..., 2] = np.clip(ao * 255, 0, 255)
    n_rgba[..., 3] = np.clip(height * 255, 0, 255)
    Image.fromarray(n_rgba, "RGBA").save(TEX_REAL / f"{name}_n.png")

    # labPBR specular map (R=smoothness, G=f0/metal, B=porosity, A=emissive 0..254 where 255=off)
    s_rgba = np.zeros((h, w, 4), dtype=np.uint8)
    s_rgba[..., 0] = np.clip(smooth * 255, 0, 255)
    s_rgba[..., 1] = np.clip(f0 * 255, 0, 255)
    s_rgba[..., 2] = np.clip((1.0 - smooth) * 60, 0, 64)
    if emissive is None:
        s_rgba[..., 3] = 255
    else:
        e_u8 = np.where(emissive > 0.03, np.clip(emissive * 254, 1, 254), 255)
        s_rgba[..., 3] = e_u8.astype(np.uint8)
    Image.fromarray(s_rgba, "RGBA").save(TEX_REAL / f"{name}_s.png")


def generate_textures():
    # 1. l6_abyss_wedge_wall_0..2 (128px): Giant matte charcoal acoustic pyramid wedge array
    for v in range(3):
        sz = 128
        yy, xx = np.mgrid[0:sz, 0:sz]
        # 4x4 acoustic wedges with slight per-variant weathering & seam grime
        cell = 32
        lx = (xx % cell) / float(cell) - 0.5
        ly = (yy % cell) / float(cell) - 0.5
        pyr = 1.0 - 2.0 * np.maximum(np.abs(lx), np.abs(ly))
        pyr = np.clip(pyr, 0.0, 1.0)
        n1 = fbm(sz, 7100 + v * 37, 4)
        n2 = fbm(sz, 7200 + v * 53, 3)
        height = np.clip(pyr * 0.82 + n1 * 0.14 + (0.04 if v == 1 else 0.0), 0.0, 1.0)
        # Subtle dust/frost highlight on wedge tips, deep matte charcoal in valleys
        base = 24.0 + pyr * 22.0 + (n1 - 0.5) * 10.0 + (v - 1) * 3.0
        if v == 2:
            # Slight oil/damp stain streak on variant 2
            streak = np.clip(1.0 - np.abs(xx - 48) / 26.0, 0.0, 1.0) * n2
            base -= streak * 9.0
        rgb = np.stack([base * 0.94, base * 0.98, base * 1.06], axis=-1)
        smooth = np.full((sz, sz), 0.12, dtype=np.float32) + n2 * 0.06
        f0 = np.full((sz, sz), 0.04, dtype=np.float32)
        save_pbr(f"l6_abyss_wedge_wall_{v}", rgb, height, smooth, f0, normal_strength=4.2)

    # 2. l6_abyss_glyph_dormant & l6_abyss_glyph_pulse (128px): Carved basalt with geometric unknown glyphs
    sz = 128
    n1 = fbm(sz, 7301, 4)
    n2 = fbm(sz, 7302, 3)
    glyph_mask = np.zeros((sz, sz), dtype=np.float32)
    # Draw crisp horizontal rune registers & angular alien glyph strokes
    for row_y in (18, 52, 86, 114):
        glyph_mask[row_y:row_y + 3, 6:122] = 0.85
    # Vertical angular glyph characters between registers
    patterns = [
        (14, 24, 30, 48), (38, 24, 52, 48), (64, 24, 78, 48), (92, 24, 110, 48),
        (18, 58, 34, 82), (48, 58, 66, 82), (76, 58, 90, 82), (100, 58, 116, 82),
        (12, 92, 28, 110), (42, 92, 60, 110), (72, 92, 88, 110), (96, 92, 114, 110),
    ]
    for idx, (x0, y0, x1, y1) in enumerate(patterns):
        xm = (x0 + x1) // 2
        ym = (y0 + y1) // 2
        glyph_mask[y0:y1, xm - 1:xm + 2] = 1.0
        if idx % 3 == 0:
            glyph_mask[y0:y0 + 3, x0:x1] = 1.0
            glyph_mask[ym:ym + 3, x0:xm + 2] = 1.0
        elif idx % 3 == 1:
            glyph_mask[y1 - 3:y1, x0:x1] = 1.0
            glyph_mask[y0:ym, x0:x0 + 3] = 1.0
            glyph_mask[ym:y1, x1 - 3:x1] = 1.0
        else:
            glyph_mask[y0:y0 + 3, x0:xm + 3] = 1.0
            glyph_mask[ym - 1:ym + 2, x0:x1] = 1.0
            glyph_mask[y1 - 3:y1, xm - 2:x1] = 1.0

    basalt = 22.0 + n1 * 18.0 + n2 * 7.0
    height_dormant = np.clip(0.68 + n1 * 0.22 - glyph_mask * 0.45, 0.0, 1.0)
    rgb_dormant = np.stack([
        basalt * 0.90 + glyph_mask * 12.0,
        basalt * 0.95 + glyph_mask * 17.0,
        basalt * 1.05 + glyph_mask * 22.0,
    ], axis=-1)
    smooth_d = np.clip(0.18 + n2 * 0.12 - glyph_mask * 0.08, 0.05, 0.4)
    f0_d = np.full((sz, sz), 0.06, dtype=np.float32)
    save_pbr("l6_abyss_glyph_dormant", rgb_dormant, height_dormant, smooth_d, f0_d, normal_strength=3.6)

    # Pulse variant: cold pale cyan-white glowing runes + subtle halo
    rgb_pulse = np.stack([
        basalt * 0.85 + glyph_mask * 128.0,
        basalt * 0.96 + glyph_mask * 198.0,
        basalt * 1.08 + glyph_mask * 218.0,
    ], axis=-1)
    emissive_p = glyph_mask * 0.72
    save_pbr("l6_abyss_glyph_pulse", rgb_pulse, height_dormant, smooth_d + glyph_mask * 0.35, f0_d, emissive_p, 3.6)

    # 3. l6_deep_tar_pool (128px): Ultra-glossy viscous crude black tar pool
    n_tar1 = fbm(sz, 7401, 4)
    n_tar2 = fbm(sz, 7402, 3)
    yy, xx = np.mgrid[0:sz, 0:sz]
    ripple = np.sin((xx * 0.14 + n_tar1 * 5.0)) * 0.5 + 0.5
    tar_v = 7.0 + ripple * 8.0 + n_tar2 * 6.0
    rgb_tar = np.stack([tar_v * 0.92, tar_v * 0.98, tar_v * 1.15], axis=-1)
    height_tar = np.clip(0.45 + ripple * 0.25 + n_tar1 * 0.2, 0.0, 1.0)
    smooth_tar = np.clip(0.86 + ripple * 0.10, 0.82, 0.98)
    f0_tar = np.full((sz, sz), 0.12, dtype=np.float32)
    save_pbr("l6_deep_tar_pool", rgb_tar, height_tar, smooth_tar, f0_tar, normal_strength=1.8)

    # 4. l6_abyss_cable_strut (128px): Twisted braided steel suspension cable with tar staining
    n_cab = fbm(sz, 7501, 4)
    strand = np.sin(((xx * 0.45 + yy * 0.28) % (2 * np.pi))) * 0.5 + 0.5
    cab_v = 42.0 + strand * 32.0 + (n_cab - 0.5) * 18.0
    rgb_cab = np.stack([cab_v * 0.96, cab_v * 0.98, cab_v * 1.03], axis=-1)
    height_cab = np.clip(0.35 + strand * 0.50 + n_cab * 0.12, 0.0, 1.0)
    smooth_cab = np.clip(0.42 + strand * 0.22, 0.2, 0.72)
    f0_cab = np.full((sz, sz), 0.78, dtype=np.float32)
    save_pbr("l6_abyss_cable_strut", rgb_cab, height_cab, smooth_cab, f0_cab, normal_strength=3.2)

    # 5..8. 64px Prop Materials (aged acoustic brass, cold gunmetal, dark crystal core, wound cable reel)
    ps = 64
    pyy, pxx = np.mgrid[0:ps, 0:ps]

    # l6_abyss_brass: weathered industrial cast brass for bells, tuning forks & clamps
    nb = fbm(ps, 7601, 4)
    br_streak = np.sin(pyy * 0.35) * 6.0
    rgb_brass = np.stack([
        142.0 + nb * 36.0 + br_streak,
        112.0 + nb * 28.0 + br_streak * 0.8,
        56.0 + nb * 18.0,
    ], axis=-1)
    save_pbr("l6_abyss_brass", rgb_brass, np.clip(0.4 + nb * 0.35, 0, 1),
             np.clip(0.55 + nb * 0.22, 0.3, 0.85), np.full((ps, ps), 0.92, dtype=np.float32), normal_strength=2.2)

    # l6_abyss_gunmetal: cold bolted M.E.G. dark steel frame with rivets
    ng = fbm(ps, 7701, 4)
    rivet = (((pxx % 16 - 4) ** 2 + (pyy % 16 - 4) ** 2) < 3.5).astype(np.float32)
    gv = 46.0 + ng * 22.0 + rivet * 18.0
    rgb_gun = np.stack([gv * 0.92, gv * 0.97, gv * 1.05], axis=-1)
    save_pbr("l6_abyss_gunmetal", rgb_gun, np.clip(0.42 + ng * 0.2 + rivet * 0.35, 0, 1),
             np.clip(0.40 + ng * 0.2, 0.2, 0.7), np.full((ps, ps), 0.82, dtype=np.float32), normal_strength=2.8)

    # l6_abyss_crystal_core: deep translucent-looking cyan-black etched resonance prism
    nc = fbm(ps, 7801, 4)
    facet = np.abs(np.sin((pxx + pyy) * 0.18)) * 0.6 + np.abs(np.cos((pxx - pyy) * 0.14)) * 0.4
    vein = (np.abs(np.sin((pxx * 0.25 - pyy * 0.32) + nc * 3.0)) > 0.90).astype(np.float32)
    rgb_crys = np.stack([
        22.0 + facet * 32.0 + vein * 110.0,
        62.0 + facet * 58.0 + vein * 145.0,
        78.0 + facet * 72.0 + vein * 155.0,
    ], axis=-1)
    emissive_c = np.clip(vein * 0.75 + facet * 0.15, 0.0, 0.85)
    save_pbr("l6_abyss_crystal_core", rgb_crys, np.clip(0.3 + facet * 0.55, 0, 1),
             np.full((ps, ps), 0.88, dtype=np.float32), np.full((ps, ps), 0.16, dtype=np.float32),
             emissive_c, normal_strength=3.4)

    # l6_abyss_cable_reel: tightly wound horizontal steel cable coils on anchor winch drum
    nr = fbm(ps, 7901, 3)
    coil = np.sin(pxx * 1.25) * 0.5 + 0.5
    rv = 36.0 + coil * 38.0 + (nr - 0.5) * 14.0
    rgb_reel = np.stack([rv * 0.96, rv * 0.98, rv * 1.04], axis=-1)
    save_pbr("l6_abyss_cable_reel", rgb_reel, np.clip(0.25 + coil * 0.65, 0, 1),
             np.clip(0.45 + coil * 0.25, 0.2, 0.75), np.full((ps, ps), 0.80, dtype=np.float32), normal_strength=3.5)


def write_json(path: Path, data: dict):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def write_item_def(block_id: str):
    write_json(ITEMS / f"{block_id}.json", {
        "model": {
            "type": "minecraft:model",
            "model": f"noclip_backrooms:block/level6/{block_id}",
        }
    })


def write_structural_models():
    # 1. l6_abyss_wedge_wall: 3 variants + 4-way Y rotation (anti-homogenization!)
    variants = []
    for v in range(3):
        m_id = f"l6_abyss_wedge_wall_{v}"
        write_json(MODELS / f"{m_id}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"noclip_backrooms:block/level6/{m_id}"},
        })
        for rot in (0, 90, 180, 270):
            variants.append({"model": f"noclip_backrooms:block/level6/{m_id}", "y": rot})
    # Base model for item icon
    write_json(MODELS / "l6_abyss_wedge_wall.json", {
        "parent": "noclip_backrooms:block/level6/l6_abyss_wedge_wall_0",
    })
    write_json(STATES / "l6_abyss_wedge_wall.json", {"variants": {"": variants}})
    write_item_def("l6_abyss_wedge_wall")

    # 2. l6_abyss_glyph_stone: resonating=false (dormant) / true (pulse)
    write_json(MODELS / "l6_abyss_glyph_stone.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "noclip_backrooms:block/level6/l6_abyss_glyph_dormant"},
    })
    write_json(MODELS / "l6_abyss_glyph_stone_pulse.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "noclip_backrooms:block/level6/l6_abyss_glyph_pulse"},
    })
    write_json(STATES / "l6_abyss_glyph_stone.json", {
        "variants": {
            "resonating=false": [
                {"model": "noclip_backrooms:block/level6/l6_abyss_glyph_stone", "y": r} for r in (0, 90, 180, 270)
            ],
            "resonating=true": [
                {"model": "noclip_backrooms:block/level6/l6_abyss_glyph_stone_pulse", "y": r} for r in (0, 90, 180, 270)
            ],
        }
    })
    write_item_def("l6_abyss_glyph_stone")

    # 3. l6_deep_tar_pool: full-height viscous crude tar block (non-colliding cushion)
    write_json(MODELS / "l6_deep_tar_pool.json", {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "noclip_backrooms:block/level6/l6_deep_tar_pool"},
    })
    write_json(STATES / "l6_deep_tar_pool.json", {
        "variants": {
            "": [{"model": "noclip_backrooms:block/level6/l6_deep_tar_pool", "y": r} for r in (0, 90, 180, 270)]
        }
    })
    write_item_def("l6_deep_tar_pool")

    # 4. l6_abyss_cable_strut: thick 3D octagonal braided steel suspension cable
    write_json(MODELS / "l6_abyss_cable_strut.json", {
        "textures": {
            "cab": "noclip_backrooms:block/level6/l6_abyss_cable_strut",
            "gun": "noclip_backrooms:block/level6/l6_abyss_gunmetal",
            "particle": "noclip_backrooms:block/level6/l6_abyss_cable_strut",
        },
        "elements": [
            {"from": [4, 4, 0], "to": [12, 12, 16], "faces": {f: {"texture": "#cab"} for f in ("north", "south", "east", "west", "up", "down")}},
            {"from": [3, 5, 5], "to": [13, 11, 11], "faces": {f: {"texture": "#gun"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })
    write_json(STATES / "l6_abyss_cable_strut.json", {
        "variants": {"": {"model": "noclip_backrooms:block/level6/l6_abyss_cable_strut"}}
    })
    write_item_def("l6_abyss_cable_strut")


def box(f, t, tex, rot=None, faces_override=None):
    el = {
        "from": list(f),
        "to": list(t),
        "faces": {k: {"texture": f"#{tex}"} for k in ("north", "south", "east", "west", "up", "down")},
    }
    if faces_override:
        for k, v in faces_override.items():
            el["faces"][k] = v
    if rot is not None:
        el["rotation"] = rot
    return el


def build_big_prop(block_id: str, w: int, d: int, h: int, textures: dict, elements: list):
    """Split multi-block 3D prop into exact [0..16] cell-clipped part models + facing blockstate."""
    total = w * d * h
    buckets = [[] for _ in range(total)]

    for el in elements:
        x0, y0, z0 = el["from"]
        x1, y1, z1 = el["to"]
        if "rotation" in el:
            cx = max(0, min(w - 1, int((x0 + x1) * 0.5 // 16)))
            cy = max(0, min(h - 1, int((y0 + y1) * 0.5 // 16)))
            cz = max(0, min(d - 1, int((z0 + z1) * 0.5 // 16)))
            p = (cy * d + cz) * w + cx
            cel = json.loads(json.dumps(el))
            cel["from"] = [max(-16.0, min(32.0, x0 - cx * 16)), max(-16.0, min(32.0, y0 - cy * 16)), max(-16.0, min(32.0, z0 - cz * 16))]
            cel["to"] = [max(-16.0, min(32.0, x1 - cx * 16)), max(-16.0, min(32.0, y1 - cy * 16)), max(-16.0, min(32.0, z1 - cz * 16))]
            org = cel["rotation"]["origin"]
            cel["rotation"]["origin"] = [org[0] - cx * 16, org[1] - cy * 16, org[2] - cz * 16]
            buckets[p].append(cel)
        else:
            cx0 = max(0, min(w - 1, int(x0 // 16)))
            cx1 = max(0, min(w - 1, int((x1 - 1e-4) // 16)))
            cy0 = max(0, min(h - 1, int(y0 // 16)))
            cy1 = max(0, min(h - 1, int((y1 - 1e-4) // 16)))
            cz0 = max(0, min(d - 1, int(z0 // 16)))
            cz1 = max(0, min(d - 1, int((z1 - 1e-4) // 16)))
            for cy in range(cy0, cy1 + 1):
                for cz in range(cz0, cz1 + 1):
                    for cx in range(cx0, cx1 + 1):
                        lx0 = max(0.0, x0 - cx * 16)
                        lx1 = min(16.0, x1 - cx * 16)
                        ly0 = max(0.0, y0 - cy * 16)
                        ly1 = min(16.0, y1 - cy * 16)
                        lz0 = max(0.0, z0 - cz * 16)
                        lz1 = min(16.0, z1 - cz * 16)
                        if lx1 - lx0 < 0.05 or ly1 - ly0 < 0.05 or lz1 - lz0 < 0.05:
                            continue
                        p = (cy * d + cz) * w + cx
                        cel = json.loads(json.dumps(el))
                        cel["from"] = [round(lx0, 3), round(ly0, 3), round(lz0, 3)]
                        cel["to"] = [round(lx1, 3), round(ly1, 3), round(lz1, 3)]
                        buckets[p].append(cel)

    tex_block = dict(textures)
    tex_block["particle"] = next(iter(textures.values()))
    variants = {}
    facings = {"north": 0, "east": 90, "south": 180, "west": 270}
    for p in range(total):
        part_name = f"{block_id}_p{p}"
        write_json(MODELS / f"{part_name}.json", {
            "textures": tex_block,
            "elements": buckets[p] if buckets[p] else [
                {"from": [7.9, 0.0, 7.9], "to": [8.1, 0.2, 8.1], "faces": {"up": {"texture": "#particle"}}}
            ],
        })
        for f_name, y_rot in facings.items():
            variants[f"facing={f_name},part={p}"] = {
                "model": f"noclip_backrooms:block/level6/{part_name}",
                "y": y_rot,
            }

    write_json(STATES / f"{block_id}.json", {"variants": variants})
    # Item preview model points to part 0
    write_json(MODELS / f"{block_id}.json", {
        "parent": f"noclip_backrooms:block/level6/{block_id}_p0",
    })
    write_item_def(block_id)


def generate_big_props():
    t_gun = "noclip_backrooms:block/level6/l6_abyss_gunmetal"
    t_brass = "noclip_backrooms:block/level6/l6_abyss_brass"
    t_crys = "noclip_backrooms:block/level6/l6_abyss_crystal_core"
    t_reel = "noclip_backrooms:block/level6/l6_abyss_cable_reel"
    t_cab = "noclip_backrooms:block/level6/l6_abyss_cable_strut"
    t_basalt = "noclip_backrooms:block/level6/l6_monolith_basalt"
    t_glyph = "noclip_backrooms:block/level6/l6_abyss_glyph_pulse"
    t_screen = "noclip_backrooms:block/level6/l6_tripod_screen"
    t_yellow = "noclip_backrooms:block/level6/l6_tripod_metal"

    # 1. l6_thumper_wind_bell (2x2x3 = 32x32x48): Upper Rim Organ A — Industrial Bell Tower + Suspended Brass Bell + Wind Vane
    build_big_prop("l6_thumper_wind_bell", 2, 2, 3, {
        "gun": t_gun, "brass": t_brass, "cab": t_cab, "yel": t_yellow
    }, [
        # Heavy bolted square base ring
        box([2, 0, 2], [30, 3, 30], "gun"),
        box([4, 3, 4], [28, 5, 28], "gun"),
        # 4 slender steel tower uprights (leaves wide open view of the brass bell inside!)
        box([3, 5, 3], [6, 42, 6], "gun"),
        box([26, 5, 3], [29, 42, 6], "gun"),
        box([3, 5, 26], [6, 42, 29], "gun"),
        box([26, 5, 26], [29, 42, 29], "gun"),
        # Top gantry beam + cross yoke
        box([2, 41, 13], [30, 44, 19], "gun"),
        box([13, 41, 2], [19, 44, 30], "gun"),
        # Acoustic wind-vane scoop on top (y=44..48)
        box([14, 44, 14], [18, 48, 18], "brass"),
        box([7, 45, 15], [25, 48, 17], "yel"),
        # Suspended giant cast-brass bell (stepped bell silhouette y=14..38, clearly visible from all 4 sides!)
        box([14, 38, 14], [18, 41, 18], "cab"),     # Hanging shaft
        box([11, 34, 11], [21, 38, 21], "brass"),   # Bell crown
        box([9, 25, 9], [23, 34, 23], "brass"),     # Bell waist
        box([7, 17, 7], [25, 25, 25], "brass"),     # Flared bell lip
        box([6, 15, 6], [26, 17, 26], "brass"),     # Rim bead
        box([14, 10, 14], [18, 15, 18], "gun"),     # Hanging iron clapper ball
        # Side activation lever box on North-East leg
        box([25, 12, 1], [30, 19, 4], "yel"),
        box([27, 15, 0], [29, 22, 1.5], "brass"),
    ])

    # 2. l6_thumper_tuning_fork (2x2x3 = 32x32x48): Middle Pod Organ B — Giant Dual-Prong Acoustic Tuning Fork + Console
    build_big_prop("l6_thumper_tuning_fork", 2, 2, 3, {
        "gun": t_gun, "brass": t_brass, "scr": t_screen, "yel": t_yellow
    }, [
        # Heavy vibration-isolated pedestal base
        box([3, 0, 3], [29, 4, 29], "gun"),
        box([5, 4, 5], [27, 13, 27], "gun"),
        # Front North-facing M.E.G. frequency monitor panel (unobstructed!)
        box([10, 7, 4], [22, 12, 5.2], "yel"),
        box([11, 8, 3.6], [16, 11.2, 4.2], "scr", faces_override={"north": {"texture": "#scr", "uv": [8, 0, 16, 16]}}),
        box([16, 8, 3.6], [21, 11.2, 4.2], "scr", faces_override={"north": {"texture": "#scr", "uv": [0, 0, 8, 16]}}),
        # Central stem & U-shoulder of the giant tuning fork
        box([13, 13, 13], [19, 20, 19], "brass"),
        box([6, 18, 13], [26, 22, 19], "brass"),
        # Twin towering parallel brass prongs (clearly separated gap x=10..22!)
        box([6, 22, 13], [10, 47, 19], "brass"),
        box([22, 22, 13], [26, 47, 19], "brass"),
        # Central electromagnetic exciter coil mounted between the prongs
        box([12, 26, 14], [20, 31, 18], "gun"),
        box([11, 27, 15], [21, 30, 17], "yel"),
    ])

    # 3. l6_thumper_sub_hammer (2x2x3 = 32x32x48): Lower Tip Organ C — Drop-Weight Seismic Thumper + Upward Horn
    build_big_prop("l6_thumper_sub_hammer", 2, 2, 3, {
        "gun": t_gun, "brass": t_brass, "cab": t_cab, "yel": t_yellow
    }, [
        # Seismic anvil strike base
        box([2, 0, 2], [30, 5, 30], "gun"),
        box([8, 5, 8], [24, 9, 24], "brass"),
        # Twin vertical steel guide rails (East & West)
        box([4, 5, 14], [7, 45, 18], "gun"),
        box([25, 5, 14], [28, 45, 18], "gun"),
        box([4, 43, 13], [28, 46, 19], "gun"),
        # Heavy cylindrical drop-weight hammer suspended mid-rail (y=18..29)
        box([9, 18, 10], [23, 29, 22], "gun"),
        box([8, 20, 11], [24, 27, 21], "yel"),
        # Twin hoist tension cables above hammer
        box([11, 29, 15], [13, 43, 17], "cab"),
        box([19, 29, 15], [21, 43, 17], "cab"),
        # Upward-aimed acoustic resonator horn on crown (pointed at floating monolith tip!)
        box([12, 34, 12], [20, 39, 20], "brass"),
        box([9, 39, 9], [23, 43, 23], "brass"),
        box([7, 46, 7], [25, 48, 25], "brass"),
    ])

    # 4. l6_cable_anchor_winch (2x3x2 = 32x48x32): Massive Steel Suspension Cable Winch & Turnbuckle Anchor
    build_big_prop("l6_cable_anchor_winch", 2, 3, 2, {
        "gun": t_gun, "reel": t_reel, "brass": t_brass, "cab": t_cab
    }, [
        # Heavy bolted steel bedplate (32x48 footprint)
        box([2, 0, 2], [30, 5, 46], "gun"),
        # Twin massive side drum bearings (West & East)
        box([3, 5, 12], [7, 24, 34], "gun"),
        box([25, 5, 12], [29, 24, 34], "gun"),
        # Horizontal wound steel cable drum (clearly readable ribbed cylinder!)
        box([7, 8, 15], [25, 22, 31], "reel"),
        box([6, 7, 14], [8, 23, 32], "brass"),
        box([24, 7, 14], [26, 23, 32], "brass"),
        # Side ratchet gear & brake lever
        box([1, 10, 19], [3, 20, 27], "brass"),
        # Front tension fairlead rollers & outgoing anchor cable (North face z=0..15)
        box([11, 5, 4], [21, 15, 12], "gun"),
        box([13, 11, 0], [19, 17, 15], "cab"),
        # Rear anchor tie-down bolt block (South face z=34..45)
        box([9, 5, 35], [23, 14, 44], "gun"),
        box([12, 14, 37], [20, 18, 42], "brass"),
    ])

    # 5. l6_sanctum_resonance_core (2x2x3 = 32x32x48): Sanctum Centerpiece — Altar + 4 Prongs + Hovering Crystal Prism
    build_big_prop("l6_sanctum_resonance_core", 2, 2, 3, {
        "bas": t_basalt, "gly": t_glyph, "brass": t_brass, "crys": t_crys
    }, [
        # Stepped carved basalt altar base (y=0..15)
        box([2, 0, 2], [30, 5, 30], "bas"),
        box([5, 5, 5], [27, 11, 27], "gly"),
        box([8, 11, 8], [24, 15, 24], "bas"),
        # 4 slender brass containment prongs rising around the hovering core (leaves airy gap y=15..20!)
        box([7, 15, 7], [9.5, 29, 9.5], "brass"),
        box([22.5, 15, 7], [25, 29, 9.5], "brass"),
        box([7, 15, 22.5], [9.5, 29, 25], "brass"),
        box([22.5, 15, 22.5], [25, 29, 25], "brass"),
        # Levitating faceted dark cyan resonance crystal prism (hovering cleanly y=20..46!)
        box([13, 20, 13], [19, 24, 19], "crys"),
        box([11, 24, 11], [21, 38, 21], "crys"),
        box([13, 38, 13], [19, 44, 19], "crys"),
        box([14.5, 44, 14.5], [17.5, 47, 17.5], "crys"),
    ])


def main():
    generate_textures()
    write_structural_models()
    generate_big_props()
    print("M02 megastructure textures, blockstates, and 5 multi-block 3D props generated successfully.")


if __name__ == "__main__":
    main()
