"""Generates Level 6 Batch B03 Middle-tier 128px/64px labPBR textures, 3D relief models, blockstates, and item JSONs.

Idempotent and safe to re-run; only writes Level 6 files under:
  - src/main/resources/assets/noclip_backrooms/{blockstates,items,models/block/level6,textures/block/level6}
  - src/main/resources/resourcepacks/realistic/assets/noclip_backrooms/textures/block/level6

Run from repo root:
  py -I tools/make_level6_b03_assets.py
"""
import json
import math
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

for d in (TEX_BASE, TEX_REAL, MODELS, STATES, ITEMS):
    d.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, data: dict) -> None:
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fbm(size: int, seed: int, octaves: int = 4) -> np.ndarray:
    """Tileable deterministic multi-octave value noise in [0, 1]."""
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


def save_pbr(name: str, rgb: np.ndarray, height: np.ndarray, smoothness: np.ndarray,
             f0: np.ndarray, emissive: np.ndarray | None = None, alpha: np.ndarray | None = None,
             normal_strength: float = 2.4) -> None:
    """Writes base color PNG plus realistic color + labPBR _n and _s maps."""
    h, w, _ = rgb.shape
    rgb_u8 = np.clip(rgb, 0, 255).astype(np.uint8)
    if alpha is not None:
        a_u8 = np.clip(alpha, 0, 255).astype(np.uint8)
        img = Image.fromarray(np.dstack([rgb_u8, a_u8]), mode="RGBA")
    else:
        img = Image.fromarray(rgb_u8, mode="RGB")

    img.save(TEX_BASE / f"{name}.png")
    img.save(TEX_REAL / f"{name}.png")

    # Sobel normal from heightmap (tileable wrap)
    h_f = np.clip(height, 0.0, 1.0).astype(np.float32)
    dx = (np.roll(h_f, -1, axis=1) - np.roll(h_f, 1, axis=1)) * normal_strength
    dy = (np.roll(h_f, -1, axis=0) - np.roll(h_f, 1, axis=0)) * normal_strength
    nx = -dx
    ny = -dy
    nz = np.ones_like(h_f)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    nx = np.clip((nx * inv * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    ny = np.clip((ny * inv * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    ao = np.clip((0.75 + 0.25 * h_f) * 255.0, 0, 255).astype(np.uint8)
    ht = np.clip(h_f * 255.0, 1, 255).astype(np.uint8)
    Image.fromarray(np.dstack([nx, ny, ao, ht]), mode="RGBA").save(TEX_REAL / f"{name}_n.png")

    sm = np.clip(smoothness * 255.0, 0, 255).astype(np.uint8)
    f0_u8 = np.clip(f0 * 255.0, 0, 255).astype(np.uint8)
    por = np.full((h, w), 32, dtype=np.uint8)
    em = np.zeros((h, w), dtype=np.uint8) if emissive is None else np.clip(emissive * 255.0, 0, 254).astype(np.uint8)
    Image.fromarray(np.dstack([sm, f0_u8, por, em]), mode="RGBA").save(TEX_REAL / f"{name}_s.png")


def make_concrete(name: str, seed: int, base_col=(52, 56, 62), stain_kind: str = "clean", size: int = 128) -> None:
    n1 = fbm(size, seed, 4)
    n2 = fbm(size, seed + 17, 5)
    pores = (n2 < 0.20).astype(np.float32)
    rgb = np.zeros((size, size, 3), dtype=np.float32)
    for c in range(3):
        rgb[..., c] = base_col[c] * (0.82 + 0.34 * n1) - pores * 12.0
    height = 0.55 + 0.30 * n1 - 0.25 * pores
    smooth = np.full((size, size), 0.24, dtype=np.float32) + 0.08 * n1
    f0 = np.full((size, size), 0.04, dtype=np.float32)

    yy, xx = np.mgrid[0:size, 0:size]
    if stain_kind == "drip":
        streaks = np.exp(-((np.sin(xx * 0.22 + seed) * 0.5 + 0.5) * 6.0)) * (1.0 - yy / size)
        rgb *= (1.0 - 0.35 * streaks[..., None])
        smooth += 0.25 * streaks
    elif stain_kind == "mold":
        mask = np.clip((fbm(size, seed + 91, 4) - 0.52) * 3.5, 0.0, 1.0)
        rgb[..., 0] = rgb[..., 0] * (1 - mask) + 28 * mask
        rgb[..., 1] = rgb[..., 1] * (1 - mask) + 42 * mask
        rgb[..., 2] = rgb[..., 2] * (1 - mask) + 32 * mask
        height -= 0.12 * mask
        smooth *= (1 - 0.4 * mask)
    elif stain_kind == "scratch":
        for i in range(4):
            y0 = 30 + i * 18
            band = np.exp(-((yy - (y0 + 0.15 * xx)) ** 2) / 4.5) * ((xx > 18) & (xx < 110))
            rgb -= band[..., None] * 18.0
            height -= band * 0.30

    save_pbr(name, rgb, height, smooth, f0)


def generate_textures() -> None:
    S = 128
    P = 64

    # 1. l6_corridor_concrete + 3 dirty variants
    make_concrete("l6_corridor_concrete", 601, (54, 58, 64), "clean", S)
    make_concrete("l6_corridor_concrete_1", 602, (50, 54, 60), "drip", S)
    make_concrete("l6_corridor_concrete_2", 603, (48, 53, 56), "mold", S)
    make_concrete("l6_corridor_concrete_3", 604, (52, 55, 60), "scratch", S)

    # 2. l6_moldy_plaster (peeling sickly cyan-gray concrete + dark green/black mold)
    n1 = fbm(S, 610, 4)
    peel = (fbm(S, 611, 3) > 0.56).astype(np.float32)
    mold = np.clip((fbm(S, 612, 4) - 0.48) * 3.0, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    base = np.array([46, 58, 61], dtype=np.float32)
    under = np.array([34, 38, 40], dtype=np.float32)
    for c in range(3):
        rgb[..., c] = (base[c] * (1 - peel) + under[c] * peel) * (0.82 + 0.35 * n1)
    rgb[..., 0] = rgb[..., 0] * (1 - mold) + 22 * mold
    rgb[..., 1] = rgb[..., 1] * (1 - mold) + 38 * mold
    rgb[..., 2] = rgb[..., 2] * (1 - mold) + 26 * mold
    save_pbr("l6_moldy_plaster", rgb, 0.65 - 0.30 * peel + 0.15 * n1, 0.22 + 0.12 * peel, np.full((S, S), 0.04))

    # 3. l6_tar_seep_wall (cracked concrete weeping glossy black tar -> high _s smoothness!)
    n1 = fbm(S, 620, 4)
    yy, xx = np.mgrid[0:S, 0:S]
    crack = np.exp(-((xx - (S * 0.5 + np.sin(yy * 0.09) * 14.0)) ** 2) / 14.0)
    drip1 = np.exp(-((xx - (S * 0.25 + np.cos(yy * 0.06) * 5.0)) ** 2) / 18.0) * (yy > 24)
    drip2 = np.exp(-((xx - (S * 0.78 + np.sin(yy * 0.07) * 6.0)) ** 2) / 22.0) * (yy > 16)
    tar = np.clip(crack + drip1 * 0.9 + drip2 * 0.85, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((48, 54, 58)):
        rgb[..., c] = bc * (0.8 + 0.32 * n1) * (1 - tar) + (10 + c) * tar
    smooth = 0.20 * (1 - tar) + 0.92 * tar  # Wet tar gleams under weak flashlight!
    height = 0.60 + 0.18 * n1 - 0.25 * crack + 0.15 * (drip1 + drip2)
    save_pbr("l6_tar_seep_wall", rgb, height, smooth, np.full((S, S), 0.05) + 0.08 * tar)

    # 4. l6_concrete_wainscot (horizontal formwork seam & bolt holes)
    n1 = fbm(S, 630, 4)
    yy, xx = np.mgrid[0:S, 0:S]
    groove = ((yy > 18) & (yy < 24)) | ((yy > 116) & (yy < 122))
    seam = (np.abs(xx - 64) < 2)
    bolts = (((xx - 16) ** 2 + (yy - 40) ** 2) < 10) | (((xx - 112) ** 2 + (yy - 40) ** 2) < 10)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((58, 62, 68)):
        rgb[..., c] = bc * (0.85 + 0.28 * n1)
    rgb[groove | seam] *= 0.62
    rgb[bolts] *= 0.45
    h_map = 0.65 + 0.15 * n1 - 0.35 * (groove | seam) - 0.45 * bolts
    save_pbr("l6_concrete_wainscot", rgb, h_map, np.full((S, S), 0.28), np.full((S, S), 0.04))

    # 5. l6_riveted_skirt (rusted dark industrial blast plate with rivets)
    n1 = fbm(S, 640, 4)
    rust = np.clip((fbm(S, 641, 4) - 0.45) * 2.4, 0.0, 1.0)
    yy, xx = np.mgrid[0:S, 0:S]
    rivet = np.zeros((S, S), dtype=np.float32)
    for rx in (12, 44, 84, 116):
        for ry in (14, 114):
            rivet = np.maximum(rivet, np.exp(-((xx - rx) ** 2 + (yy - ry) ** 2) / 9.0))
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    steel = np.array([56, 46, 44], dtype=np.float32)
    rust_c = np.array([86, 44, 28], dtype=np.float32)
    for c in range(3):
        rgb[..., c] = (steel[c] * (1 - rust) + rust_c[c] * rust) * (0.82 + 0.32 * n1) + rivet * 22.0
    save_pbr("l6_riveted_skirt", rgb, 0.55 + 0.12 * n1 + 0.35 * rivet, 0.48 * (1 - rust) + 0.18 * rust,
             np.full((S, S), 0.78) * (1 - 0.5 * rust))

    # 6. l6_anechoic_wedge (deep matte charcoal acoustic foam)
    n1 = fbm(S, 650, 5)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((30, 32, 37)):
        rgb[..., c] = bc * (0.78 + 0.40 * n1)
    save_pbr("l6_anechoic_wedge", rgb, 0.45 + 0.30 * n1, np.full((S, S), 0.08), np.full((S, S), 0.02))

    # 7. l6_quiet_switch_wall (smooth plaster with central white toggle switch + radial fingernail scratches)
    n1 = fbm(S, 660, 4)
    yy, xx = np.mgrid[0:S, 0:S]
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((62, 65, 70)):
        rgb[..., c] = bc * (0.88 + 0.22 * n1)
    h_map = 0.60 + 0.12 * n1
    # Radial scratches around switch
    ang = np.arctan2(yy - 64.0, xx - 64.0)
    dist = np.hypot(xx - 64.0, yy - 64.0)
    scratch = ((np.abs(np.sin(ang * 14.0)) > 0.94) & (dist > 20) & (dist < 58)).astype(np.float32)
    rgb -= scratch[..., None] * 26.0
    h_map -= scratch * 0.28
    # Central pale switch faceplate & toggle
    plate = (xx >= 50) & (xx <= 78) & (yy >= 44) & (yy <= 84)
    toggle = (xx >= 60) & (xx <= 68) & (yy >= 58) & (yy <= 70)
    rgb[plate] = np.array([205, 202, 194], dtype=np.float32)
    rgb[toggle] = np.array([235, 232, 224], dtype=np.float32)
    h_map[plate] = 0.85
    h_map[toggle] = 1.0
    sm = np.full((S, S), 0.22, dtype=np.float32)
    sm[plate] = 0.65
    save_pbr("l6_quiet_switch_wall", rgb, h_map, sm, np.full((S, S), 0.04))

    # 8. l6_oil_stained_floor + 2 variants
    for idx, (sd, sheen) in enumerate(((670, 0.34), (671, 0.55), (672, 0.45))):
        suf = "" if idx == 0 else f"_{idx}"
        n1 = fbm(S, sd, 4)
        stain = np.clip((fbm(S, sd + 30, 3) - 0.50) * 3.0, 0.0, 1.0)
        rgb = np.zeros((S, S, 3), dtype=np.float32)
        for c, bc in enumerate((42, 45, 49)):
            rgb[..., c] = bc * (0.82 + 0.32 * n1) * (1 - 0.65 * stain) + 12 * stain
        save_pbr(f"l6_oil_stained_floor{suf}", rgb, 0.55 + 0.18 * n1 - 0.08 * stain,
                 0.24 + sheen * stain, np.full((S, S), 0.04) + 0.06 * stain)

    # 9. l6_tar_sludge_layer (64px prop: glossy pitch-black oil slick)
    n1 = fbm(P, 680, 3)
    yy, xx = np.mgrid[0:P, 0:P]
    rad = np.hypot(xx - P / 2.0, yy - P / 2.0) / (P * 0.46)
    alpha = np.clip((1.08 - rad + (n1 - 0.5) * 0.38) * 6.0, 0.0, 1.0) * 245.0
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    rgb[..., 0] = 11 + n1 * 8
    rgb[..., 1] = 12 + n1 * 9
    rgb[..., 2] = 15 + n1 * 11
    save_pbr("l6_tar_sludge_layer", rgb, 0.60 + 0.25 * n1, np.full((P, P), 0.94),
             np.full((P, P), 0.10), alpha=alpha)

    # 10. l6_anechoic_grate_floor (double-mesh steel grate)
    yy, xx = np.mgrid[0:S, 0:S]
    bars = ((xx % 16) < 4) | ((yy % 16) < 4)
    n1 = fbm(S, 690, 3)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((56, 60, 66)):
        rgb[..., c] = np.where(bars, bc * (0.85 + 0.25 * n1), 16.0)
    save_pbr("l6_anechoic_grate_floor", rgb, np.where(bars, 0.85, 0.20),
             np.where(bars, 0.52, 0.12), np.where(bars, 0.80, 0.04))

    # 11. l6_drain_grate (slotted drain grate over glossy dark oil pit)
    yy, xx = np.mgrid[0:S, 0:S]
    frame = (xx < 12) | (xx >= S - 12) | (yy < 12) | (yy >= S - 12)
    slats = ((xx % 16) < 6) | (np.abs(yy - S // 2) < 5)
    solid = frame | slats
    n1 = fbm(S, 700, 3)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((50, 48, 46)):
        rgb[..., c] = np.where(solid, bc * (0.8 + 0.3 * n1), 9.0 + c)
    save_pbr("l6_drain_grate", rgb, np.where(solid, 0.88, 0.12),
             np.where(solid, 0.45, 0.90), np.where(solid, 0.78, 0.08))

    # 12. l6_ceiling_slab_stained (dead lamp scorch marks + seepage)
    n1 = fbm(S, 710, 4)
    yy, xx = np.mgrid[0:S, 0:S]
    scorch = np.exp(-((yy - 64.0) ** 2) / 140.0) * ((xx > 16) & (xx < 112))
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((50, 54, 57)):
        rgb[..., c] = bc * (0.84 + 0.28 * n1) * (1 - 0.48 * scorch)
    save_pbr("l6_ceiling_slab_stained", rgb, 0.55 + 0.20 * n1, 0.20 + 0.18 * scorch, np.full((S, S), 0.04))

    # 13. l6_ceiling_beam (heavy poured concrete beam)
    make_concrete("l6_ceiling_beam", 720, (46, 50, 55), "clean", S)

    # 14. l6_frost_concrete (freezing concrete encrusted with pale frost crystals)
    n1 = fbm(S, 730, 4)
    frost = np.clip((fbm(S, 731, 4) - 0.38) * 2.4, 0.0, 1.0)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    base = np.array([54, 62, 70], dtype=np.float32)
    ice = np.array([156, 178, 198], dtype=np.float32)
    for c in range(3):
        rgb[..., c] = base[c] * (1 - frost) + ice[c] * frost
        rgb[..., c] *= (0.88 + 0.22 * n1)
    save_pbr("l6_frost_concrete", rgb, 0.52 + 0.35 * frost, 0.22 + 0.58 * frost, np.full((S, S), 0.06))

    # 15. l6_bright_white_tile (unnaturally clean bright white tile for Level 7 exit corridor!)
    yy, xx = np.mgrid[0:S, 0:S]
    grout = ((xx % 32) < 2) | ((yy % 32) < 2)
    n1 = fbm(S, 740, 3)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    for c, bc in enumerate((238, 244, 250)):
        rgb[..., c] = np.where(grout, 185.0, bc - 6.0 * n1)
    em = np.where(grout, 0.25, 0.88).astype(np.float32)
    save_pbr("l6_bright_white_tile", rgb, np.where(grout, 0.35, 0.90),
             np.where(grout, 0.20, 0.88), np.full((S, S), 0.06), emissive=em)

    # 16. l6_tar_pipe_bundle (64px prop: rusted dual pipes + brackets)
    n1 = fbm(P, 750, 3)
    rust = np.clip((fbm(P, 751, 3) - 0.42) * 2.5, 0.0, 1.0)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (sc, rc) in enumerate(((68, 92), (56, 48), (52, 30))):
        rgb[..., c] = (sc * (1 - rust) + rc * rust) * (0.82 + 0.34 * n1)
    save_pbr("l6_tar_pipe_bundle", rgb, 0.58 + 0.22 * n1, 0.55 * (1 - rust) + 0.22 * rust,
             np.full((P, P), 0.82) * (1 - 0.45 * rust))

    # 17. l6_dangling_fluorescent (64px prop: dead grimy fluorescent housing + blackened glass tube)
    n1 = fbm(P, 760, 3)
    yy, xx = np.mgrid[0:P, 0:P]
    tube = (yy > P * 0.45)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, (hc, tc) in enumerate(((58, 120), (62, 126), (65, 130))):
        rgb[..., c] = np.where(tube, tc, hc) * (0.82 + 0.30 * n1)
    save_pbr("l6_dangling_fluorescent", rgb, 0.65 + 0.15 * n1, np.where(tube, 0.78, 0.35),
             np.where(tube, 0.08, 0.72))

    # 18. l6_shattered_lamp_debris (64px prop: translucent glass shards & bent sockets)
    n1 = fbm(P, 770, 4)
    shards = (n1 > 0.56).astype(np.float32)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    rgb[..., 0] = 150 + 55 * n1
    rgb[..., 1] = 164 + 50 * n1
    rgb[..., 2] = 172 + 48 * n1
    save_pbr("l6_shattered_lamp_debris", rgb, 0.50 + 0.45 * shards, np.full((P, P), 0.90),
             np.full((P, P), 0.08), alpha=shards * 225.0)

    # 19. l6_cable_gutter (64px prop: dark galvanized steel conduit + black cable stripe)
    n1 = fbm(P, 780, 3)
    yy, _ = np.mgrid[0:P, 0:P]
    cable = (yy > P * 0.35) & (yy < P * 0.65)
    rgb = np.zeros((P, P, 3), dtype=np.float32)
    for c, bc in enumerate((62, 66, 72)):
        rgb[..., c] = np.where(cable, 22.0 + 10.0 * n1, bc * (0.85 + 0.25 * n1))
    save_pbr("l6_cable_gutter", rgb, np.where(cable, 0.78, 0.52),
             np.where(cable, 0.42, 0.58), np.where(cable, 0.05, 0.78))


def generate_models_and_states() -> None:
    # Simple full-cube blocks
    simple_cubes = [
        "l6_moldy_plaster", "l6_tar_seep_wall", "l6_concrete_wainscot", "l6_riveted_skirt",
        "l6_quiet_switch_wall", "l6_anechoic_grate_floor", "l6_drain_grate",
        "l6_ceiling_slab_stained", "l6_frost_concrete", "l6_bright_white_tile",
    ]
    for name in simple_cubes:
        write_json(MODELS / f"{name}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"noclip_backrooms:block/level6/{name}"},
        })
        write_json(STATES / f"{name}.json", {
            "variants": {"": {"model": f"noclip_backrooms:block/level6/{name}"}}
        })
        write_json(ITEMS / f"{name}.json", {
            "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}
        })

    # Variant cube blocks (corridor concrete + oil stained floor)
    variant_cubes = {
        "l6_corridor_concrete": [("", 6), ("_1", 3), ("_2", 2), ("_3", 2)],
        "l6_oil_stained_floor": [("", 5), ("_1", 3), ("_2", 2)],
    }
    for name, vars_list in variant_cubes.items():
        entries = []
        for suf, w in vars_list:
            mname = f"{name}{suf}"
            write_json(MODELS / f"{mname}.json", {
                "parent": "minecraft:block/cube_all",
                "textures": {"all": f"noclip_backrooms:block/level6/{mname}"},
            })
            entries.append({"model": f"noclip_backrooms:block/level6/{mname}", "weight": w})
        write_json(STATES / f"{name}.json", {"variants": {"": entries}})
        write_json(ITEMS / f"{name}.json", {
            "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}
        })

    def facing_state(name: str) -> None:
        write_json(STATES / f"{name}.json", {
            "variants": {
                "facing=north": {"model": f"noclip_backrooms:block/level6/{name}"},
                "facing=east": {"model": f"noclip_backrooms:block/level6/{name}", "y": 90},
                "facing=south": {"model": f"noclip_backrooms:block/level6/{name}", "y": 180},
                "facing=west": {"model": f"noclip_backrooms:block/level6/{name}", "y": 270},
            }
        })
        write_json(ITEMS / f"{name}.json", {
            "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level6/{name}"}
        })

    # 3D Model 1: l6_anechoic_wedge (backing plate + 4x4 acoustic wedges protruding forward)
    wedge_elems = [
        {"from": [0, 0, 12], "to": [16, 16, 16], "faces": {
            f: {"texture": "#foam"} for f in ("north", "south", "east", "west", "up", "down")
        }}
    ]
    for gx in range(4):
        for gy in range(4):
            x0, y0 = gx * 4, gy * 4
            # Stepped pyramid cone (base + mid + tip)
            wedge_elems.append({"from": [x0 + 0.3, y0 + 0.3, 6], "to": [x0 + 3.7, y0 + 3.7, 12],
                                "faces": {f: {"texture": "#foam"} for f in ("north", "east", "west", "up", "down")}})
            wedge_elems.append({"from": [x0 + 1.0, y0 + 1.0, 2.5], "to": [x0 + 3.0, y0 + 3.0, 6],
                                "faces": {f: {"texture": "#foam"} for f in ("north", "east", "west", "up", "down")}})
            wedge_elems.append({"from": [x0 + 1.5, y0 + 1.5, 0.8], "to": [x0 + 2.5, y0 + 2.5, 2.5],
                                "faces": {f: {"texture": "#foam"} for f in ("north", "east", "west", "up", "down")}})
    write_json(MODELS / "l6_anechoic_wedge.json", {
        "textures": {"foam": "noclip_backrooms:block/level6/l6_anechoic_wedge",
                     "particle": "noclip_backrooms:block/level6/l6_anechoic_wedge"},
        "elements": wedge_elems,
    })
    facing_state("l6_anechoic_wedge")

    # 3D Model 2: l6_ceiling_beam (recessed concrete ceiling girder with lower flange)
    write_json(MODELS / "l6_ceiling_beam.json", {
        "textures": {"beam": "noclip_backrooms:block/level6/l6_ceiling_beam",
                     "particle": "noclip_backrooms:block/level6/l6_ceiling_beam"},
        "elements": [
            {"from": [0, 12, 4], "to": [16, 16, 12], "faces": {
                f: {"texture": "#beam"} for f in ("north", "south", "east", "west", "up", "down")
            }},
            {"from": [0, 10, 5], "to": [16, 12, 11], "faces": {
                f: {"texture": "#beam"} for f in ("north", "south", "east", "west", "down")
            }},
        ],
    })
    facing_state("l6_ceiling_beam")

    # 3D Model 3: l6_tar_pipe_bundle (dual horizontal rusted pipes + wall mounting brackets)
    write_json(MODELS / "l6_tar_pipe_bundle.json", {
        "textures": {"pipe": "noclip_backrooms:block/level6/l6_tar_pipe_bundle",
                     "particle": "noclip_backrooms:block/level6/l6_tar_pipe_bundle"},
        "elements": [
            {"from": [0, 3, 11], "to": [16, 6.5, 14.5], "faces": {
                f: {"texture": "#pipe"} for f in ("north", "south", "east", "west", "up", "down")
            }},
            {"from": [0, 9.5, 11.5], "to": [16, 12.5, 14.5], "faces": {
                f: {"texture": "#pipe"} for f in ("north", "south", "east", "west", "up", "down")
            }},
            {"from": [2, 2, 14], "to": [4, 14, 16], "faces": {
                f: {"texture": "#pipe"} for f in ("north", "south", "east", "west", "up", "down")
            }},
            {"from": [12, 2, 14], "to": [14, 14, 16], "faces": {
                f: {"texture": "#pipe"} for f in ("north", "south", "east", "west", "up", "down")
            }},
        ],
    })
    facing_state("l6_tar_pipe_bundle")

    # 3D Model 4: l6_dangling_fluorescent (broken single-chain dead fluorescent lamp hanging tilted)
    write_json(MODELS / "l6_dangling_fluorescent.json", {
        "textures": {"lamp": "noclip_backrooms:block/level6/l6_dangling_fluorescent",
                     "particle": "noclip_backrooms:block/level6/l6_dangling_fluorescent"},
        "elements": [
            # Remaining intact ceiling chain on left side
            {"from": [2.5, 9, 7.5], "to": [3.5, 16, 8.5], "faces": {
                f: {"texture": "#lamp"} for f in ("north", "south", "east", "west")
            }},
            # Tilted dead metal housing
            {"from": [1, 5, 5.5], "to": [15, 7.5, 10.5],
             "rotation": {"origin": [3, 9, 8], "axis": "z", "angle": -22.5},
             "faces": {f: {"texture": "#lamp"} for f in ("north", "south", "east", "west", "up", "down")}},
            # Dead blackened glass tube underneath
            {"from": [1.5, 3.8, 7], "to": [14.5, 5, 9],
             "rotation": {"origin": [3, 9, 8], "axis": "z", "angle": -22.5},
             "faces": {f: {"texture": "#lamp"} for f in ("north", "south", "east", "west", "up", "down")}},
        ],
    })
    facing_state("l6_dangling_fluorescent")

    # 3D Model 5: l6_cable_gutter (wall-base metal cable channel + exposed conduit cable)
    write_json(MODELS / "l6_cable_gutter.json", {
        "textures": {"gutter": "noclip_backrooms:block/level6/l6_cable_gutter",
                     "particle": "noclip_backrooms:block/level6/l6_cable_gutter"},
        "elements": [
            {"from": [0, 0, 13], "to": [16, 3.5, 16], "faces": {
                f: {"texture": "#gutter"} for f in ("north", "south", "east", "west", "up", "down")
            }},
            {"from": [0, 1, 12.2], "to": [16, 2.4, 13.2], "faces": {
                f: {"texture": "#gutter"} for f in ("north", "east", "west", "up", "down")
            }},
        ],
    })
    facing_state("l6_cable_gutter")

    # 3D Model 6: l6_tar_sludge_layer (layered irregular glossy pitch-black oil slick — pure 3D geometry, no alpha seams)
    write_json(MODELS / "l6_tar_sludge_layer.json", {
        "textures": {"tar": "noclip_backrooms:block/level6/l6_tar_sludge_layer",
                     "particle": "noclip_backrooms:block/level6/l6_tar_sludge_layer"},
        "elements": [
            {"from": [1, 0, 2], "to": [15, 0.7, 14], "faces": {
                f: {"texture": "#tar"} for f in ("up", "north", "south", "east", "west")
            }},
            {"from": [3, 0, 0.5], "to": [13, 0.9, 15.5], "faces": {
                f: {"texture": "#tar"} for f in ("up", "north", "south", "east", "west")
            }},
            {"from": [4, 0.6, 4], "to": [12, 1.2, 12],
             "rotation": {"origin": [8, 0.8, 8], "axis": "y", "angle": 22.5},
             "faces": {f: {"texture": "#tar"} for f in ("up", "north", "south", "east", "west")}},
        ],
    })
    write_json(STATES / "l6_tar_sludge_layer.json", {
        "variants": {"": {"model": "noclip_backrooms:block/level6/l6_tar_sludge_layer"}}
    })
    write_json(ITEMS / "l6_tar_sludge_layer.json", {
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_tar_sludge_layer"}
    })

    # 3D Model 7: l6_shattered_lamp_debris (scattered 3D glass tube shards & bent endcaps, no opaque floor quad!)
    write_json(MODELS / "l6_shattered_lamp_debris.json", {
        "textures": {"glass": "noclip_backrooms:block/level6/l6_shattered_lamp_debris",
                     "metal": "noclip_backrooms:block/level6/l6_dangling_fluorescent",
                     "particle": "noclip_backrooms:block/level6/l6_shattered_lamp_debris"},
        "elements": [
            {"from": [1.5, 0, 2.5], "to": [11.5, 1.2, 4.0],
             "rotation": {"origin": [6, 0.5, 3.2], "axis": "y", "angle": 22.5},
             "faces": {f: {"texture": "#glass"} for f in ("north", "south", "east", "west", "up")}},
            {"from": [4.0, 0, 7.0], "to": [13.5, 1.0, 8.3],
             "rotation": {"origin": [8.5, 0.5, 7.6], "axis": "y", "angle": -22.5},
             "faces": {f: {"texture": "#glass"} for f in ("north", "south", "east", "west", "up")}},
            {"from": [2.0, 0, 11.5], "to": [7.5, 0.9, 12.8],
             "rotation": {"origin": [4.5, 0.4, 12], "axis": "y", "angle": 45},
             "faces": {f: {"texture": "#glass"} for f in ("north", "south", "east", "west", "up")}},
            {"from": [9.5, 0, 10.0], "to": [14.2, 1.8, 12.2],
             "rotation": {"origin": [11.5, 0.8, 11], "axis": "y", "angle": -22.5},
             "faces": {f: {"texture": "#metal"} for f in ("north", "south", "east", "west", "up")}},
            {"from": [1.2, 0, 6.2], "to": [3.5, 1.4, 8.2],
             "rotation": {"origin": [2.2, 0.7, 7.2], "axis": "y", "angle": 22.5},
             "faces": {f: {"texture": "#metal"} for f in ("north", "south", "east", "west", "up")}},
        ],
    })
    write_json(STATES / "l6_shattered_lamp_debris.json", {
        "variants": {"": {"model": "noclip_backrooms:block/level6/l6_shattered_lamp_debris"}}
    })
    write_json(ITEMS / "l6_shattered_lamp_debris.json", {
        "model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level6/l6_shattered_lamp_debris"}
    })


def main() -> None:
    generate_textures()
    generate_models_and_states()
    print("Generated Level 6 B03 textures, labPBR maps, 3D models, blockstates, and items.")


if __name__ == "__main__":
    main()
