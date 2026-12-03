"""Level 6 Batch B15 Visual & Anti-Repetition Polish:
1. Eliminates texture tiling homogenization on continuous surfaces (frost concrete, tar seep walls,
   permafrost turf/rock, carved monolith glyphs, cavern walls, sludge puddles, lamp debris, cables, branches).
2. Upgrades 3D silhouettes of industrial & landmark props (tar separator tank, valve manifold, I-beam rubble,
   frozen vault blast door, staggered supply crates, bare filament bulb, camp stove kit).

Run from repo root:
  py -I tools/make_level6_b15_polish.py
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
        up = np.array(
            Image.fromarray((base * 255).astype(np.uint8)).resize((size, size), Image.Resampling.BICUBIC),
            dtype=np.float32,
        ) / 255.0
        acc += up * amp
        norm += amp
        amp *= 0.5
    return np.clip(acc / max(norm, 1e-6), 0.0, 1.0)


def save_pbr(name: str, rgb: np.ndarray, height: np.ndarray, smooth: np.ndarray, f0: np.ndarray,
             emissive: np.ndarray | None = None) -> None:
    h, w, _ = rgb.shape
    u8 = np.clip(rgb, 0, 255).astype(np.uint8)
    Image.fromarray(u8, mode="RGB").save(TEX_BASE / f"{name}.png")
    Image.fromarray(u8, mode="RGB").save(TEX_REAL / f"{name}.png")

    h_f = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * 2.4
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * 2.4
    nx, ny, nz = -dx, -dy, np.ones_like(h_f)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    n_img = np.dstack([
        np.clip((nx * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((ny * inv * 0.5 + 0.5) * 255, 0, 255).astype(np.uint8),
        np.clip((0.72 + 0.28 * h_f) * 255, 0, 255).astype(np.uint8),
        np.clip(h_f * 255, 1, 255).astype(np.uint8),
    ])
    Image.fromarray(n_img, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    em = np.zeros((h, w), dtype=np.uint8) if emissive is None else np.clip(emissive * 254, 0, 254).astype(np.uint8)
    s_img = np.dstack([
        np.clip(smooth * 255, 0, 255).astype(np.uint8),
        np.clip(f0 * 255, 0, 255).astype(np.uint8),
        np.full((h, w), 28, dtype=np.uint8),
        em,
    ])
    Image.fromarray(s_img, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def cube_variant_models(stem: str, names: list[str], rotate_y: bool = False) -> None:
    entries = []
    for nm in names:
        write_json(MODELS / f"{nm}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"noclip_backrooms:block/level6/{nm}"},
        })
        if rotate_y:
            for y in (0, 90, 180, 270):
                entries.append({"model": f"noclip_backrooms:block/level6/{nm}", **({"y": y} if y else {})})
        else:
            entries.append({"model": f"noclip_backrooms:block/level6/{nm}"})
    write_json(STATES / f"{stem}.json", {"variants": {"": entries}})


def polish_textures_and_variants() -> None:
    S, P = 128, 64
    yy, xx = np.mgrid[0:S, 0:S]

    # 1. l6_frost_concrete (3 subtle cold slate-concrete variants with rime frost near seams, NOT noisy Dalmatian!)
    frost_names = ["l6_frost_concrete", "l6_frost_concrete_1", "l6_frost_concrete_2"]
    for i, nm in enumerate(frost_names):
        n1 = fbm(S, 1501 + i * 7, 4)
        n2 = fbm(S, 1502 + i * 7, 5)
        # Subtle rime frost gathering near top/bottom mortar & faint diagonal wind streaks
        edge_rime = np.clip((1.0 - np.minimum(yy, S - 1 - yy) / 26.0) * 0.55 + (n2 - 0.56) * 1.6, 0.0, 1.0)
        seam = ((yy == 0) | (yy == 64)).astype(np.float32)
        rgb = np.zeros((S, S, 3), dtype=np.float32)
        for c, (cc, fc) in enumerate(((48, 138), (54, 154), (62, 168))):
            rgb[..., c] = (cc * (0.84 + 0.30 * n1)) * (1.0 - 0.58 * edge_rime) + fc * 0.58 * edge_rime - seam * 10.0
        save_pbr(nm, rgb, 0.65 + 0.16 * n1 + 0.14 * edge_rime - 0.20 * seam,
                 0.35 + 0.45 * edge_rime, np.full((S, S), 0.06))
    cube_variant_models("l6_frost_concrete", frost_names, rotate_y=False)

    # Also tone down l6_prop_frost_steel so the blast door reads as dark cold steel with frost rime, not noisy camo!
    n1 = fbm(P, 1520, 4)
    n2 = fbm(P, 1521, 4)
    rime = np.clip((n2 - 0.58) * 1.9, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (sc, fc) in enumerate(((52, 150), (60, 168), (70, 182))):
        rgb[..., c] = sc * (0.85 + 0.25 * n1) * (1.0 - 0.55 * rime) + fc * 0.55 * rime
    save_pbr("l6_prop_frost_steel", rgb, 0.62 + 0.14 * n1 + 0.16 * rime,
             0.62 + 0.24 * rime, 0.72 * (1.0 - 0.5 * rime) + 0.06)

    # 2. l6_tar_seep_wall (3 organic top-down viscous tar streak variants — NO wavy sine squiggles!)
    seep_names = ["l6_tar_seep_wall", "l6_tar_seep_wall_1", "l6_tar_seep_wall_2"]
    rng = np.random.default_rng(1530)
    for i, nm in enumerate(seep_names):
        n1 = fbm(S, 1531 + i * 11, 4)
        n2 = fbm(S, 1532 + i * 11, 5)
        tar = np.zeros((S, S), dtype=np.float32)
        # 2..4 straight vertical gravity drips of varying length & width starting from top crack
        n_drips = 2 + i
        for _ in range(n_drips):
            cx = int(rng.integers(14, S - 14))
            w = float(rng.uniform(2.2, 5.5))
            length = int(rng.integers(38, 118))
            wobble = (n2[:, cx] - 0.5) * 4.5
            for y in range(length):
                dist = np.abs(np.arange(S) - (cx + wobble[y]))
                taper = 1.0 - 0.45 * (y / max(length, 1))
                tar[y] = np.maximum(tar[y], np.clip(1.0 - dist / max(w * taper, 1.2), 0.0, 1.0))
        # Subtle top horizontal crack seep
        top_band = np.clip((10.0 - yy) / 10.0 + (n1 - 0.5) * 0.5, 0.0, 1.0) * 0.65
        tar = np.clip(np.maximum(tar, top_band), 0.0, 1.0)
        mold = np.clip((n2 - 0.55) * 1.8, 0.0, 1.0) * (1.0 - tar)
        rgb = np.zeros((S, S, 3), dtype=np.float32)
        for c, (wc, mc, tc) in enumerate(((58, 38, 12), (64, 52, 13), (66, 44, 15))):
            wall = wc * (0.80 + 0.34 * n1) * (1.0 - 0.45 * mold) + mc * 0.45 * mold
            rgb[..., c] = wall * (1.0 - 0.88 * tar) + tc * 0.88 * tar
        save_pbr(nm, rgb, 0.62 + 0.18 * n1 + 0.14 * tar,
                 0.28 + 0.64 * tar, np.full((S, S), 0.05))
    cube_variant_models("l6_tar_seep_wall", seep_names, rotate_y=False)

    # 3. l6_permafrost_turf (3 variants x 4 Y-rotations = 12 combinations to kill valley floor grid!)
    turf_names = ["l6_permafrost_turf", "l6_permafrost_turf_1", "l6_permafrost_turf_2"]
    for i, nm in enumerate(turf_names):
        n1 = fbm(S, 1550 + i * 9, 4)
        n2 = fbm(S, 1551 + i * 9, 5)
        rime = np.clip((n2 - 0.62) * 2.0, 0.0, 1.0)
        rgb = np.zeros((S, S, 3), dtype=np.float32)
        for c, (dc, sc, fc) in enumerate(((52, 40, 146), (48, 44, 154), (44, 48, 160))):
            soil = dc * (0.76 + 0.42 * n1) * (0.7 + 0.3 * (n2 > 0.4)) + sc * 0.2 * (n1 < 0.35)
            rgb[..., c] = soil * (1.0 - 0.38 * rime) + fc * 0.38 * rime
        save_pbr(nm, rgb, 0.48 + 0.34 * n1 + 0.10 * rime,
                 0.22 + 0.32 * rime, np.full((S, S), 0.04))
    cube_variant_models("l6_permafrost_turf", turf_names, rotate_y=True)

    # Add 4 Y-rotations to existing single-texture natural blocks so they never look grid-aligned!
    for rot_block in ("l6_permafrost_rock", "l6_almond_ice_thick", "l6_cavern_wet_rock", "l6_cavern_mold_wall", "l6_monolith_basalt"):
        write_json(STATES / f"{rot_block}.json", {
            "variants": {
                "": [
                    {"model": f"noclip_backrooms:block/level6/{rot_block}"},
                    {"model": f"noclip_backrooms:block/level6/{rot_block}", "y": 90},
                    {"model": f"noclip_backrooms:block/level6/{rot_block}", "y": 180},
                    {"model": f"noclip_backrooms:block/level6/{rot_block}", "y": 270},
                ]
            }
        })

    # 4. l6_monolith_carved (3 distinct glyph tablet variants so the 14m monolith shaft doesn't stamp-repeat!)
    carved_names = ["l6_monolith_carved", "l6_monolith_carved_1", "l6_monolith_carved_2"]
    for v, nm in enumerate(carved_names):
        if v == 0:
            continue  # keep base l6_monolith_carved.png from B10, add _1 and _2
        n1 = fbm(S, 1570 + v * 13, 4)
        glyph = np.zeros((S, S), dtype=np.float32)
        rng_g = np.random.default_rng(1580 + v * 17)
        n_rows = 3 if v == 1 else 5
        for r_idx in range(n_rows):
            ry = int(10 + r_idx * (108 // n_rows))
            if v == 1:
                glyph[ry:ry + 2, 16:112] = 0.8
            n_cols = int(rng_g.integers(3, 6))
            for c_idx in range(n_cols):
                cx = int(14 + c_idx * (96 // max(n_cols, 1)) + rng_g.integers(-3, 4))
                h_stem = int(rng_g.integers(10, 18))
                glyph[ry + 3:ry + 3 + h_stem, cx:cx + 3] = 1.0
                if rng_g.random() < 0.7:
                    w_bar = int(rng_g.integers(6, 14))
                    glyph[ry + 4:ry + 7, cx:min(S - 4, cx + w_bar)] = 1.0
                if rng_g.random() < 0.65:
                    w_bar2 = int(rng_g.integers(5, 12))
                    glyph[ry + h_stem - 2:ry + h_stem + 1, max(4, cx - 3):min(S - 4, cx + w_bar2)] = 1.0
        # Weathering diagonal crack across tablet
        crack = (np.abs((yy - (24 + v * 28)) - (xx * (0.35 if v == 1 else -0.28))) < 1.6).astype(np.float32)
        rgb = np.zeros((S, S, 3), dtype=np.float32)
        for c, (bc, gc) in enumerate(((32, 82), (34, 96), (40, 112))):
            rgb[..., c] = bc * (0.80 + 0.34 * n1) * (1.0 - 0.65 * glyph) + gc * glyph * 0.85 - crack * 14.0
        save_pbr(nm, rgb, 0.76 + 0.14 * n1 - 0.55 * glyph - 0.35 * crack,
                 0.38 + 0.30 * glyph, np.full((S, S), 0.06))
    cube_variant_models("l6_monolith_carved", carved_names, rotate_y=False)

    # 5. Add pressure dial gauge 64px texture (l6_prop_gauge_dial) for clear industrial valve readability!
    py, px = np.mgrid[0:P, 0:P]
    rad = np.hypot(px - 32.0, py - 32.0)
    rim = (rad >= 24.0).astype(np.float32)
    needle = ((np.abs((px - 32.0) + (py - 32.0) * 0.7) < 2.2) & (px >= 16) & (py <= 36) & (rad < 22)).astype(np.float32)
    red_zone = ((px > 34) & (py < 28) & (rad >= 16) & (rad < 23)).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (fc, rc, nc, zc) in enumerate(((212, 58, 24, 196), (210, 60, 24, 48), (198, 64, 28, 42))):
        val = np.where(rim > 0.5, rc, fc)
        val = np.where(red_zone > 0.5, zc, val)
        val = np.where(needle > 0.5, nc, val)
        rgb[..., c] = val
    save_pbr("l6_prop_gauge_dial", rgb, 0.68 - 0.18 * rim, np.full((P, P), 0.82), np.full((P, P), 0.12))

    # 6. Repaint l6_prop_tarp_gray as woven olive-slate ripstop canvas tarp (replaces noisy marbled gravel look!)
    t_n1 = fbm(P, 1590, 4)
    t_rime = np.clip((fbm(P, 1591, 4) - 0.60) * 2.0, 0.0, 1.0)
    weave = (((px % 4 == 0) | (py % 4 == 0)).astype(np.float32)) * 0.08
    seam = ((np.abs(px - 32) <= 1)).astype(np.float32)
    t_rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (tc, fc) in enumerate(((74, 168), (82, 180), (78, 188))):
        base_c = tc * (0.86 + 0.24 * t_n1 - weave) - seam * 12.0
        t_rgb[..., c] = base_c * (1.0 - 0.42 * t_rime) + fc * 0.42 * t_rime
    save_pbr("l6_prop_tarp_gray", t_rgb, 0.54 + 0.16 * t_n1 + 0.12 * seam,
             0.26 + 0.35 * t_rime, np.full((P, P), 0.04))

    # 7. Upgrade l6_tripod_metal (weathered M.E.G. survey-ochre yellow painted aluminum + rime frost)
    m_n1 = fbm(P, 1601, 4)
    m_wear = np.clip((fbm(P, 1602, 4) - 0.58) * 2.4, 0.0, 1.0)
    m_rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (yc, sc) in enumerate(((176, 82), (134, 86), (48, 90))):
        m_rgb[..., c] = (yc * (1.0 - 0.55 * m_wear) + sc * 0.55 * m_wear) * (0.84 + 0.26 * m_n1)
    save_pbr("l6_tripod_metal", m_rgb, 0.60 + 0.16 * m_n1 - 0.14 * m_wear,
             0.55 + 0.15 * m_wear, 0.28 + 0.42 * m_wear)

    # 8. Upgrade l6_tripod_screen (crisp oscilloscope graticule + anomaly spike trace + red low-battery LED + faint CRT glow)
    s_n1 = fbm(P, 1605, 3)
    bezel = ((px < 5) | (px >= P - 5) | (py < 5) | (py >= P - 5)).astype(np.float32)
    grid = (((px % 12 == 6) | (py % 12 == 6)) & (bezel < 0.5)).astype(np.float32)
    # Jagged monolith resonance spike waveform across center
    target_y = 34.0 - 16.0 * np.exp(-((px - 28.0) / 5.5) ** 2) + 7.0 * np.sin(px * 0.38) * np.exp(-((px - 34.0) / 18.0) ** 2)
    trace = ((np.abs(py - target_y) < 1.9) & (px >= 7) & (px < P - 7)).astype(np.float32)
    low_batt = ((px >= P - 15) & (px <= P - 8) & (py >= 8) & (py <= 13)).astype(np.float32)
    scr_rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (bg, gr, tr, lb, bz) in enumerate(((14, 26, 78, 214, 38), (30, 62, 224, 44, 42), (34, 68, 212, 38, 46))):
        v = bg * (0.85 + 0.25 * s_n1)
        v = np.where(grid > 0.5, gr, v)
        v = np.where(trace > 0.5, tr, v)
        v = np.where(low_batt > 0.5, lb, v)
        scr_rgb[..., c] = np.where(bezel > 0.5, bz, v)
    em_mask = np.clip(trace * 0.48 + low_batt * 0.42 + (1.0 - bezel) * 0.08, 0.0, 1.0)
    save_pbr("l6_tripod_screen", scr_rgb, 0.64 - 0.16 * bezel, np.full((P, P), 0.88), np.full((P, P), 0.10),
             emissive=em_mask)


def box(f, t, tex, rot=None, face_uvs=None):
    faces = {}
    for face in ("north", "south", "east", "west", "up", "down"):
        fd = {"texture": f"#{tex}"}
        if face_uvs and face in face_uvs:
            fd["uv"] = face_uvs[face]
        faces[face] = fd
    el = {"from": list(f), "to": list(t), "faces": faces}
    if rot:
        el["rotation"] = rot
    return el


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
            if "rotation" not in el:
                # Exact per-cell clipping [0..16] so multi-block doors/tanks/tents NEVER drop or truncate spans!
                cf = [round(max(0.0, v), 3) for v in f]
                ct = [round(min(16.0, v), 3) for v in t]
                if cf[0] < ct[0] - 0.01 and cf[1] < ct[1] - 0.01 and cf[2] < ct[2] - 0.01:
                    cell_elems.append({"from": cf, "to": ct, "faces": el["faces"]})
            else:
                mid = [(f[i] + t[i]) * 0.5 for i in range(3)]
                in_x = (0 <= mid[0] < 16) or (cx == 0 and mid[0] < 0) or (cx == w - 1 and mid[0] >= 16)
                in_y = (0 <= mid[1] < 16) or (cy == 0 and mid[1] < 0) or (cy == h - 1 and mid[1] >= 16)
                in_z = (0 <= mid[2] < 16) or (cz == 0 and mid[2] < 0) or (cz == d - 1 and mid[2] >= 16)
                if in_x and in_y and in_z:
                    cf = [max(-16, min(32, v)) for v in f]
                    ct = [max(-16, min(32, v)) for v in t]
                    r = dict(el["rotation"])
                    r["origin"] = [el["rotation"]["origin"][0] - ox, el["rotation"]["origin"][1] - oy, el["rotation"]["origin"][2] - oz]
                    cell_elems.append({"from": cf, "to": ct, "faces": el["faces"], "rotation": r})
        if not cell_elems:
            cell_elems = [box([7, 0, 7], [9, 0.5, 9], next(iter(textures.keys())))]
        write_json(MODELS / f"{name}_p{p}.json", {
            "textures": {**textures, "particle": next(iter(textures.values()))},
            "elements": cell_elems,
        })
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level6/{name}_p0"})


def upgrade_3d_models() -> None:
    # 1. Scatter / floor 3D models: add organic variants & 4-way rotations so floor clutter NEVER aligns in a grid!
    for rot_prop in ("l6_shattered_lamp_debris", "l6_fallen_branch_pile", "l6_monolith_rubble_slab"):
        write_json(STATES / f"{rot_prop}.json", {
            "variants": {
                "": [
                    {"model": f"noclip_backrooms:block/level6/{rot_prop}"},
                    {"model": f"noclip_backrooms:block/level6/{rot_prop}", "y": 90},
                    {"model": f"noclip_backrooms:block/level6/{rot_prop}", "y": 180},
                    {"model": f"noclip_backrooms:block/level6/{rot_prop}", "y": 270},
                ]
            }
        })

    # l6_tar_sludge_layer: 2 asymmetric multi-lobe puddle shapes x 4 rotations (replaces uniform round disks!)
    sludge_tex = {
        "tar": "noclip_backrooms:block/level6/l6_tar_sludge_layer",
        "particle": "noclip_backrooms:block/level6/l6_tar_sludge_layer",
    }
    write_json(MODELS / "l6_tar_sludge_layer.json", {
        "textures": sludge_tex,
        "elements": [
            box([2, 0, 3], [13, 0.8, 12], "tar"),
            box([5, 0, 1], [15, 0.6, 8], "tar"),
            box([1, 0, 8], [9, 0.5, 15], "tar"),
        ],
    })
    write_json(MODELS / "l6_tar_sludge_layer_1.json", {
        "textures": sludge_tex,
        "elements": [
            box([4, 0, 2], [14, 0.7, 14], "tar"),
            box([1, 0, 5], [7, 0.5, 11], "tar"),
        ],
    })
    sludge_entries = []
    for m in ("l6_tar_sludge_layer", "l6_tar_sludge_layer_1"):
        for y in (0, 90, 180, 270):
            sludge_entries.append({"model": f"noclip_backrooms:block/level6/{m}", **({"y": y} if y else {})})
    write_json(STATES / "l6_tar_sludge_layer.json", {"variants": {"": sludge_entries}})

    # l6_tripwire_cables: add 4 Y-rotations so floor cables weave erratically instead of parallel tracks!
    write_json(STATES / "l6_tripwire_cables.json", {
        "variants": {
            "": [
                {"model": "noclip_backrooms:block/level6/l6_tripwire_cables"},
                {"model": "noclip_backrooms:block/level6/l6_tripwire_cables", "y": 90},
                {"model": "noclip_backrooms:block/level6/l6_tripwire_cables", "y": 180},
                {"model": "noclip_backrooms:block/level6/l6_tripwire_cables", "y": 270},
            ]
        }
    })

    # 2. l6_tar_separator_tank (2x2x3: octagonal cylindrical vessel + steel bands + sight-glass + top manhole + spoked wheel)
    tank_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "rust": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "tar": "noclip_backrooms:block/level6/l6_tar_sludge_layer",
        "dial": "noclip_backrooms:block/level6/l6_prop_gauge_dial",
    }
    tank_elems = [
        # 4 heavy I-beam support legs with footplates (y=0..8)
        box([4, 0, 4], [9, 8, 9], "rust"),
        box([23, 0, 4], [28, 8, 9], "rust"),
        box([4, 0, 23], [9, 8, 28], "rust"),
        box([23, 0, 23], [28, 8, 28], "rust"),
        # Bottom conical drain hopper (y=5..8)
        box([9, 5, 9], [23, 8, 23], "steel"),
        box([13, 1, 13], [19, 5, 19], "rust"),
        # Chamfered octagonal cylindrical drum body (cross of two rectangles: 5..27 x 8..24 and 8..24 x 5..27, y=8..40)
        box([5, 8, 8], [16, 24, 16], "steel"),
        box([16, 8, 8], [27, 24, 16], "steel"),
        box([5, 8, 16], [16, 24, 24], "steel"),
        box([16, 8, 16], [27, 24, 24], "steel"),
        box([8, 8, 5], [16, 24, 8], "steel"),
        box([16, 8, 5], [24, 24, 8], "steel"),
        box([8, 8, 24], [16, 24, 27], "steel"),
        box([16, 8, 24], [24, 24, 27], "steel"),
        # Upper drum tier (y=24..40)
        box([5, 24, 8], [16, 40, 16], "steel"),
        box([16, 24, 8], [27, 40, 16], "steel"),
        box([5, 24, 16], [16, 40, 24], "steel"),
        box([16, 24, 16], [27, 40, 24], "steel"),
        box([8, 24, 5], [16, 40, 8], "steel"),
        box([16, 24, 5], [24, 40, 8], "steel"),
        box([8, 24, 24], [16, 40, 27], "steel"),
        box([16, 24, 24], [24, 40, 27], "steel"),
        # Rusty horizontal reinforcing girth bands (y=15..17 and y=31..33)
        box([4.5, 15, 7.5], [27.5, 17, 24.5], "rust"),
        box([7.5, 15, 4.5], [24.5, 17, 27.5], "rust"),
        box([4.5, 31, 7.5], [27.5, 33, 24.5], "rust"),
        box([7.5, 31, 4.5], [24.5, 33, 27.5], "rust"),
        # Domed tank cap + bolted manhole hatch + overhead outlet pipe (y=40..47)
        box([8, 40, 8], [24, 44, 24], "steel"),
        box([12, 44, 12], [20, 46.5, 20], "rust"),
        box([14, 42, 2], [18, 47, 12], "rust"),
        # Front vertical black-tar sight glass + pressure dial + spoked red handwheel (north face z=2..5)
        box([19, 11, 3.5], [21.5, 36, 5.2], "tar"),
        box([10, 26, 3.2], [15, 31, 5.0], "dial"),
        # Spoked red valve wheel on front-left (rim + cross spokes!)
        box([11.5, 14, 2.2], [13.5, 16, 5.2], "rust"),
        box([9, 17, 1.8], [16, 18.5, 2.8], "red"),
        box([9, 11.5, 1.8], [16, 13, 2.8], "red"),
        box([9, 12.5, 1.8], [10.5, 17.5, 2.8], "red"),
        box([14.5, 12.5, 1.8], [16, 17.5, 2.8], "red"),
        box([12, 12.5, 2.0], [13, 17.5, 2.6], "red"),
        box([9.5, 14.5, 2.0], [15.5, 15.5, 2.6], "red"),
    ]
    build_big_prop("l6_tar_separator_tank", 2, 2, 3, tank_tex, tank_elems)

    # 3. l6_tar_valve_station (2x1x2: unmistakable pipe manifold + 2 spoked red handwheels + top pressure dial!)
    valve_elems = [
        # Floor mounting baseplates & twin vertical riser pipes
        box([3, 0, 5], [9, 2, 11], "rust"),
        box([23, 0, 5], [29, 2, 11], "rust"),
        box([4.5, 2, 6.5], [7.5, 26, 9.5], "steel"),
        box([24.5, 2, 6.5], [27.5, 26, 9.5], "steel"),
        # Horizontal cross-headers (lower y=10..13 & upper y=22..25) with flange rings
        box([1, 10, 6.5], [16, 13, 9.5], "rust"),
        box([16, 10, 6.5], [31, 13, 9.5], "rust"),
        box([3, 22, 6.5], [16, 25, 9.5], "steel"),
        box([16, 22, 6.5], [29, 25, 9.5], "steel"),
        box([14.5, 9, 5.5], [17.5, 14, 10.5], "rust"),
        # Top pressure dial gauge in center (y=25..31)
        box([15, 25, 7], [17, 27, 9], "rust"),
        box([13, 26.5, 6], [19, 31.5, 9.5], "dial"),
        # Left large spoked red handwheel (x=3..11, y=14..22, z=2.5..4)
        box([6, 17, 4], [8, 19, 7], "rust"),
        box([3, 20.5, 2.5], [11, 22, 3.8], "red"),
        box([3, 14, 2.5], [11, 15.5, 3.8], "red"),
        box([3, 15, 2.5], [4.5, 21, 3.8], "red"),
        box([9.5, 15, 2.5], [11, 21, 3.8], "red"),
        box([6.5, 15, 2.8], [7.5, 21, 3.5], "red"),
        box([4, 17.5, 2.8], [10, 18.5, 3.5], "red"),
        # Right secondary spoked red handwheel (x=21..29, y=13..20, z=2.5..4)
        box([24, 16, 4], [26, 18, 7], "rust"),
        box([21.5, 19, 2.5], [28.5, 20.5, 3.8], "red"),
        box([21.5, 13.5, 2.5], [28.5, 15, 3.8], "red"),
        box([21.5, 14.5, 2.5], [23, 19.5, 3.8], "red"),
        box([27, 14.5, 2.5], [28.5, 19.5, 3.8], "red"),
        box([24.5, 14.5, 2.8], [25.5, 19.5, 3.5], "red"),
    ]
    build_big_prop("l6_tar_valve_station", 2, 1, 2, tank_tex, valve_elems)

    # 4. l6_rubble_beam_pile (2x2x2: crossed rusted steel I-beams + tilted broken ceiling slabs + jutting rebar!)
    rubble_tex = {
        "conc": "noclip_backrooms:block/level6/l6_corridor_concrete",
        "beam": "noclip_backrooms:block/level6/l6_ceiling_beam",
        "rust": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
    }
    rubble_elems = [
        # Broken concrete base chunks
        box([2, 0, 4], [15, 6, 16], "conc"),
        box([14, 0, 12], [29, 5, 28], "conc"),
        box([4, 0, 17], [16, 4, 29], "beam"),
        # Tilted shattered concrete ceiling slab resting at an angle
        box([6, 4, 6], [24, 8, 20], "conc", {"origin": [15, 6, 13], "axis": "z", "angle": -22.5}),
        # True rusted steel I-beam #1 (flanges + web) jutting diagonally up to y=24!
        box([3, 7, 12], [29, 8.5, 17], "rust", {"origin": [16, 11, 14], "axis": "z", "angle": 22.5}),
        box([3, 8.5, 13.8], [29, 12.5, 15.2], "rust", {"origin": [16, 11, 14], "axis": "z", "angle": 22.5}),
        box([3, 12.5, 12], [29, 14, 17], "rust", {"origin": [16, 11, 14], "axis": "z", "angle": 22.5}),
        # Crossed secondary girder & protruding twisted rebar rods
        box([12, 5, 3], [16, 9, 28], "beam", {"origin": [14, 7, 15], "axis": "x", "angle": -22.5}),
        box([9, 6, 9], [10.2, 22, 10.2], "rust", {"origin": [9.5, 12, 9.5], "axis": "x", "angle": 22.5}),
        box([21, 5, 19], [22.2, 20, 20.2], "rust", {"origin": [21.5, 11, 19.5], "axis": "z", "angle": -22.5}),
    ]
    build_big_prop("l6_rubble_beam_pile", 2, 2, 2, rubble_tex, rubble_elems)

    # 5. l6_frozen_blast_door (3x1x4: heavy recessed blast door leaves + locking bars + central submarine wheel + ice!)
    # Note: Level6BigBlock supports PART 0..11 (3 * 1 * 4 = 12 parts: w=3, d=1, h=4, y=0..64!)
    door_tex = {
        "frame": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "steel": "noclip_backrooms:block/level6/l6_prop_frost_steel",
        "rust": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "ice": "noclip_backrooms:block/level6/l6_prop_icicle_ice",
    }
    door_elems = [
        # Heavy outer armored door frame jambs (x=0..5 and x=43..48) & top lintel (y=58..64)
        box([0, 0, 3], [5, 64, 13], "frame"),
        box([43, 0, 3], [48, 64, 13], "frame"),
        box([5, 58, 3], [43, 64, 13], "frame"),
        box([5, 0, 4], [43, 4, 12], "frame"),
        # Recessed left & right blast door leaves with dark center seam (x=5..23.5 and x=24.5..43)
        box([5, 4, 6], [23.4, 58, 10], "steel"),
        box([24.6, 4, 6], [43, 58, 10], "steel"),
        box([23.4, 4, 6.5], [24.6, 58, 9.5], "frame"),
        # Heavy horizontal locking dog bars across both leaves (y=14..17 and y=45..48)
        box([6, 14, 4.5], [42, 17, 11.5], "frame"),
        box([6, 45, 4.5], [42, 48, 11.5], "frame"),
        # Heavy side hinge knuckles on left & right jambs
        box([3, 12, 2], [6.5, 20, 6], "rust"),
        box([3, 43, 2], [6.5, 51, 6], "rust"),
        box([41.5, 12, 2], [45, 20, 6], "rust"),
        box([41.5, 43, 2], [45, 51, 6], "rust"),
        # Central submarine/vault circular locking handwheel (centered at x=24, y=31, z=2.5..6)!
        box([22, 29, 3.5], [26, 33, 6.5], "frame"),
        box([18, 35.5, 2.2], [30, 37.5, 3.8], "rust"),
        box([18, 24.5, 2.2], [30, 26.5, 3.8], "rust"),
        box([18, 26, 2.2], [20, 36, 3.8], "rust"),
        box([28, 26, 2.2], [30, 36, 3.8], "rust"),
        box([23.2, 26, 2.5], [24.8, 36, 3.5], "rust"),
        box([19.5, 30.2, 2.5], [28.5, 31.8, 3.5], "rust"),
        # Jagged ice / rime icicles hanging from lintel & locking bars!
        box([8, 51, 2.2], [12, 59, 4.5], "ice"),
        box([34, 49, 2.2], [38, 59, 4.5], "ice"),
        box([22, 18, 2.0], [26, 25, 3.8], "ice"),
    ]
    build_big_prop("l6_frozen_blast_door", 3, 1, 4, door_tex, door_elems)

    # 6. l6_frozen_supply_crates (2x2x2: staggered wooden crates of distinct heights + iron straps + snow caps!)
    crate_tex = {
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "frost": "noclip_backrooms:block/level6/l6_prop_frost_crate",
        "steel": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
    }
    crate_elems = [
        # Large lower-left crate (x=1..17, y=0..16, z=2..18) + corner straps
        box([1, 0, 2], [17, 16, 18], "wood"),
        box([0.7, 0, 1.7], [3, 16, 4], "steel"),
        box([15, 0, 1.7], [17.3, 16, 4], "steel"),
        box([0.7, 14, 1.7], [17.3, 16.2, 18.3], "frost"),
        # Smaller tilted upper crate stacked on top (x=3..15, y=16..27, z=4..16) + snow cap
        box([3, 16, 4], [15, 27, 16], "frost", {"origin": [9, 21, 10], "axis": "y", "angle": 22.5}),
        box([4, 27, 5], [14, 28.5, 15], "snow", {"origin": [9, 27, 10], "axis": "y", "angle": 22.5}),
        # Medium front-right crate (x=18..31, y=0..13, z=5..19) + snow drift
        box([18, 0, 5], [31, 13, 19], "wood"),
        box([17.8, 11, 4.8], [31.2, 13.2, 19.2], "frost"),
        box([19, 13, 6], [30, 14.5, 18], "snow"),
        # Long low munition/ration box in back-right (x=14..30, y=0..9, z=20..30)
        box([14, 0, 20], [30, 9, 30], "frost"),
        box([15, 9, 21], [29, 10.2, 29], "snow"),
    ]
    build_big_prop("l6_frozen_supply_crates", 2, 2, 2, crate_tex, crate_elems)

    # 7. l6_quiet_bare_bulb (cord + ceramic socket + distinct pear-shaped glass bulb, off & lit)
    for suffix, bulb_tex in (("", "l6_prop_bulb_off"), ("_lit", "l6_prop_bulb_lit")):
        write_json(MODELS / f"l6_quiet_bare_bulb{suffix}.json", {
            "textures": {
                "cord": "noclip_backrooms:block/level6/l6_prop_cable_black",
                "sock": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
                "bulb": f"noclip_backrooms:block/level6/{bulb_tex}",
                "particle": f"noclip_backrooms:block/level6/{bulb_tex}",
            },
            "elements": [
                box([7.4, 11, 7.4], [8.6, 16, 8.6], "cord"),
                box([6.6, 8.8, 6.6], [9.4, 11.2, 9.4], "sock"),
                box([6.9, 7.4, 6.9], [9.1, 8.8, 9.1], "bulb"),
                box([6.0, 4.4, 6.0], [10.0, 7.6, 10.0], "bulb"),
                box([6.7, 3.4, 6.7], [9.3, 4.5, 9.3], "bulb"),
            ],
        })

    # 8. l6_camp_stove_kit (2x2x1: butane stove + burner trivet + round aluminum pot with handle + red fuel bottle + mug)
    stove_tex = {
        "steel": "noclip_backrooms:block/level6/l6_prop_cart_metal",
        "dark": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "foil": "noclip_backrooms:block/level6/l6_prop_snack_foil",
    }
    stove_elems = [
        # Portable flat butane stove base (x=5..17, y=0..3.5, z=6..16)
        box([5, 0, 6], [17, 3.2, 16], "dark"),
        box([7.5, 3.2, 7.5], [14.5, 4.2, 14.5], "steel"),
        # Cylindrical cooking pot with lid & long side handle on burner (x=8..14, y=4.2..9.5, z=8..14)
        box([8, 4.2, 8], [14, 9.2, 14], "steel"),
        box([10.2, 9.2, 10.2], [11.8, 10.0, 11.8], "dark"),
        box([14, 7.2, 10.4], [18.5, 8.0, 11.6], "dark"),
        # Red pressurized fuel canister beside stove (x=20..25, y=0..8, z=8..13)
        box([20, 0, 8], [25, 7.5, 13], "red"),
        box([21.5, 7.5, 9.5], [23.5, 9.0, 11.5], "steel"),
        # Tin mug & ration wrapper in front (z=19..26)
        box([9, 0, 19], [12.5, 4.2, 22.5], "steel"),
        box([17, 0, 20], [24, 1.4, 26], "foil", {"origin": [20, 1, 23], "axis": "y", "angle": 22.5}),
    ]
    build_big_prop("l6_camp_stove_kit", 2, 2, 1, stove_tex, stove_elems)

    # 9. l6_frozen_wheel_lock (2x1x2: bulkhead gear housing + pressure riser + jammed red handwheel + dial + icicles!)
    lock_tex = {
        "frame": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "steel": "noclip_backrooms:block/level6/l6_prop_frost_steel",
        "rust": "noclip_backrooms:block/level6/l6_rusted_catwalk_steel",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "ice": "noclip_backrooms:block/level6/l6_prop_icicle_ice",
        "dial": "noclip_backrooms:block/level6/l6_prop_gauge_dial",
    }
    lock_elems = [
        # Heavy recessed bulkhead gearbox cabinet against wall (z=7..15, x=3..29, y=0..24)
        box([2, 0, 6], [30, 3, 15], "frame"),
        box([4, 3, 7], [28, 23, 15], "steel"),
        box([3, 21, 6], [29, 24, 15], "frame"),
        # Vertical hydraulic locking rod & upper pressure dial (x=22..26, y=3..30)
        box([22.5, 3, 4.5], [25.5, 27, 7.5], "rust"),
        box([21, 26, 3.8], [27, 31, 7.2], "dial"),
        # Exposed rusted spur gear & axle hub on left (x=8..18, y=9..19, z=4..7)
        box([9, 10, 5], [17, 18, 7.2], "rust"),
        box([11.5, 12.5, 2.5], [14.5, 15.5, 6], "frame"),
        # Spoked red bulkhead handwheel in front (z=1.8..3.2) jammed by a jagged icicle!
        box([8, 17.5, 1.8], [18, 19.2, 3.2], "red"),
        box([8, 8.8, 1.8], [18, 10.5, 3.2], "red"),
        box([8, 10, 1.8], [9.8, 18, 3.2], "red"),
        box([16.2, 10, 1.8], [18, 18, 3.2], "red"),
        box([12.3, 10, 2.0], [13.7, 18, 3.0], "red"),
        box([9.5, 13.3, 2.0], [16.5, 14.7, 3.0], "red"),
        # Frost/icicle spears jamming the wheel & hanging from housing lintel
        box([11, 4, 1.5], [14.5, 13.5, 3.8], "ice"),
        box([5, 16, 4.2], [8, 23.5, 6.8], "ice"),
    ]
    build_big_prop("l6_frozen_wheel_lock", 2, 1, 2, lock_tex, lock_elems)

    # 10. l6_collapsed_tarp_tent (3x2x2: wooden A-frame poles + ridge beam + sloped canvas lean-to + sheltered gear!)
    tent_tex = {
        "tarp": "noclip_backrooms:block/level6/l6_prop_tarp_gray",
        "wood": "noclip_backrooms:block/level6/l6_prop_wood_plank",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
        "bag": "noclip_backrooms:block/level6/l6_prop_sleeping_bag",
        "crate": "noclip_backrooms:block/level6/l6_prop_frost_crate",
    }
    tent_elems = [
        # Left standing wooden A-frame post & diagonal brace (x=2..4.5, y=0..28)
        box([2, 0, 4], [4.5, 27, 6.5], "wood"),
        box([2, 0, 26], [4.5, 16, 28.5], "wood"),
        # Right half-snapped wooden post (x=43..45.5, y=0..18 — sagged under blizzard weight!)
        box([43, 0, 5], [45.5, 18, 7.5], "wood"),
        box([43, 0, 26], [45.5, 11, 28.5], "wood"),
        # Sloping wooden ridge pole connecting left high peak to right sagged post
        box([2, 24, 4.5], [25, 26.5, 7], "wood"),
        box([24, 18, 4.5], [45.5, 21, 7], "wood"),
        # Stepped sloped canvas lean-to roof sloping down toward back (z=4..30) & sagging right!
        box([1, 23, 3], [26, 25, 12], "tarp"),
        box([1, 18, 11], [26, 23, 21], "tarp"),
        box([1, 12, 20], [26, 18, 30], "tarp"),
        box([1, 0, 28], [46, 13, 31], "tarp"),
        # Right sagged roof half
        box([25, 17, 4], [46, 20, 13], "tarp"),
        box([25, 13, 12], [46, 17, 22], "tarp"),
        box([25, 9, 21], [46, 13, 30], "tarp"),
        # Left windbreak side flap & snow drifts accumulated on tarp folds
        box([1, 0, 4], [3, 23, 29], "tarp"),
        box([4, 25, 5], [22, 26.5, 11], "snow"),
        box([5, 18, 21], [24, 19.5, 28], "snow"),
        box([27, 17, 13], [43, 18.5, 21], "snow"),
        # Sheltered survivor sleeping mat & frost ration crate tucked underneath!
        box([7, 0, 9], [23, 3.2, 23], "bag"),
        box([29, 0, 11], [40, 9.5, 22], "crate"),
    ]
    build_big_prop("l6_collapsed_tarp_tent", 3, 2, 2, tent_tex, tent_elems)

    # 11. l6_withered_stump (2x2x2: unified tapered gnarled dead trunk + spreading buttress roots + snow hollow!)
    stump_tex = {
        "bark": "noclip_backrooms:block/level6/l6_withered_shrub",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
    }
    stump_elems = [
        # Spreading gnarled buttress roots on all 4 sides (y=0..6)
        box([3, 0, 11], [29, 5, 21], "bark"),
        box([11, 0, 3], [21, 5, 29], "bark"),
        box([6, 0, 6], [26, 8, 26], "bark"),
        # Main thick lower trunk (x=9..23, z=9..23, y=8..18)
        box([9, 8, 9], [23, 18, 23], "bark"),
        # Jagged shattered upper trunk spire & hollow rim (y=18..27) + snow cap
        box([10, 18, 10], [16, 27, 19], "bark"),
        box([16, 18, 11], [22, 23, 21], "bark"),
        box([11, 18, 18], [20, 21, 22], "bark"),
        box([12, 21, 12], [19, 22.5, 18], "snow"),
        # Dead angled side bough stub
        box([19, 14, 13], [28, 17, 17], "bark", {"origin": [20, 15, 15], "axis": "z", "angle": 22.5}),
    ]
    build_big_prop("l6_withered_stump", 2, 2, 2, stump_tex, stump_elems)

    # 12. l6_survey_tripod_dead (2x2x2: M.E.G. ochre-yellow survey total station + unobstructed north CRT waveform
    #     display + south optical telescope barrel aimed at the monolith + field battery pack & power lead!)
    tripod_tex = {
        "yellow": "noclip_backrooms:block/level6/l6_tripod_metal",
        "dark": "noclip_backrooms:block/level6/l6_prop_steel_dark",
        "screen": "noclip_backrooms:block/level6/l6_tripod_screen",
        "lens": "noclip_backrooms:block/level6/l6_prop_gauge_dial",
        "red": "noclip_backrooms:block/level6/l6_prop_valve_red",
        "crate": "noclip_backrooms:block/level6/l6_prop_frost_crate",
        "snow": "noclip_backrooms:block/level6/l6_patchy_snow",
    }
    tripod_elems = [
        # Three slender telescoping survey legs (ochre-yellow upper struts + dark steel lower spikes)
        # Front-left leg (west-north)
        box([8.5, 4, 9.5], [10.8, 16, 11.8], "yellow", {"origin": [10, 15, 11], "axis": "z", "angle": -22.5}),
        box([6.2, 0, 8.2], [8.0, 6, 10.0], "dark", {"origin": [7, 3, 9], "axis": "z", "angle": -22.5}),
        # Front-right leg (east-north)
        box([21.2, 4, 9.5], [23.5, 16, 11.8], "yellow", {"origin": [22, 15, 11], "axis": "z", "angle": 22.5}),
        box([24.0, 0, 8.2], [25.8, 6, 10.0], "dark", {"origin": [25, 3, 9], "axis": "z", "angle": 22.5}),
        # Rear leg (center-south, braced toward monolith)
        box([14.8, 4, 19.5], [17.2, 16, 21.8], "yellow", {"origin": [16, 15, 20], "axis": "x", "angle": 22.5}),
        box([15.1, 0, 23.8], [16.9, 6, 25.6], "dark", {"origin": [16, 3, 24.5], "axis": "x", "angle": 22.5}),

        # Central spider spreader arms & vertical leveling column (y=8..17.5)
        box([9.5, 8.2, 11.5], [22.5, 9.4, 12.8], "dark"),
        box([15.3, 8.2, 12.5], [16.7, 9.4, 21.5], "dark"),
        box([15.0, 8.0, 15.0], [17.0, 15.5, 17.0], "dark"),

        # External frosted field battery box at foot + red power cable snaking up column!
        box([20, 0, 18], [28, 6.2, 25], "crate"),
        box([20.5, 6.2, 18.5], [27.5, 7.2, 24.5], "snow"),
        box([21.2, 6.2, 19.2], [22.6, 7.8, 20.6], "red"),
        box([16.8, 6.5, 16.5], [21.5, 7.5, 19.8], "red"),

        # Tribrach leveling baseplate & azimuth turret (y=15.0..18.2)
        box([12.0, 15.0, 12.0], [20.0, 16.6, 20.0], "dark"),
        box([11.2, 16.6, 12.5], [20.8, 18.2, 19.5], "yellow"),

        # U-shaped yellow Total-Station Alidade Yoke Uprights (left & right standards, y=18.2..27.2)
        box([10.5, 18.2, 13.0], [12.5, 27.2, 19.0], "yellow"),
        box([19.5, 18.2, 13.0], [21.5, 27.2, 19.0], "yellow"),
        # Top carrying handle arch + light snow dusting
        box([11.5, 27.2, 14.5], [20.5, 28.8, 17.5], "dark"),
        box([12.5, 28.8, 14.8], [19.5, 29.5, 17.2], "snow"),
        # Side horizontal trunnion axle & fine-tuning rotary knobs
        box([9.4, 22.0, 15.0], [10.6, 24.0, 17.0], "dark"),
        box([21.4, 22.0, 15.0], [22.6, 24.0, 17.0], "dark"),

        # Central instrument body + UNOBSTRUCTED North-facing CRT Waveform Display (faces player at z=11.4!)
        box([12.5, 18.8, 12.2], [19.5, 26.5, 19.2], "dark"),
        # Seamless 2-half full-UV screen on NORTH face (z=11.5..12.2): east half [16..19.2] + west half [12.8..16]
        box([16.0, 20.4, 11.5], [19.2, 25.8, 12.2], "screen", face_uvs={"north": [0, 0, 8, 16]}),
        box([12.8, 20.4, 11.5], [16.0, 25.8, 12.2], "screen", face_uvs={"north": [8, 0, 16, 16]}),
        # Operator control buttons & rotary knob row below screen (z=11.4..12.2, y=19.0..20.1)
        box([13.2, 19.0, 11.3], [14.4, 20.0, 12.2], "yellow"),
        box([15.2, 19.0, 11.3], [16.4, 20.0, 12.2], "red"),
        box([17.4, 19.0, 11.3], [18.8, 20.1, 12.2], "yellow"),

        # SOUTH-facing Optical Sighting Telescope Barrel & Sunshade Hood (aimed at Monolith, z=19.2..25.6!)
        box([13.8, 21.0, 19.2], [18.2, 25.4, 23.6], "dark"),
        box([13.3, 20.5, 23.4], [18.7, 25.9, 25.6], "yellow"),
        box([14.1, 21.3, 24.8], [16.0, 25.1, 25.7], "lens", face_uvs={"south": [0, 0, 8, 16]}),
        box([16.0, 21.3, 24.8], [17.9, 25.1, 25.7], "lens", face_uvs={"south": [8, 0, 16, 16]}),
    ]
    build_big_prop("l6_survey_tripod_dead", 2, 2, 2, tripod_tex, tripod_elems)


if __name__ == "__main__":
    polish_textures_and_variants()
    upgrade_3d_models()
    print("B15 visual anti-repetition & 3D silhouette polish applied successfully.")
