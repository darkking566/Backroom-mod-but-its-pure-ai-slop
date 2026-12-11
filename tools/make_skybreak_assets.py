"""Generates all visual assets for the Skybreak (裂雲原野) scenic level.

Outputs:
  1. High-resolution painted sky/cloud/god-ray textures (textures/entity/skybreak/):
     - skybreak_cloud_canopy.png (1024x1024 RGBA): dark storm clouds, tilted oval sky opening,
       billowing sunlit silver-white cumulus rims, and lower iridescent rainbow corona.
     - skybreak_cloud_rim_inner.png (1024x1024 RGBA): secondary parallax silver-lining puffs.
     - skybreak_storm_dome.png (1024x512 RGBA): 360-degree deep navy storm canopy to cerulean horizon.
     - skybreak_godray_blue.png (512x1024 RGBA): soft volumetric cool sky-blue light shafts.
     - skybreak_godray_rainbow.png (512x1024 RGBA): prismatic iridescent rainbow light shafts.
     - skybreak_horizon_mist.png (512x256 RGBA): luminous misty blue-white horizon haze band.
  2. 128x128 block & foliage textures (+ labPBR _n / _s in realistic resourcepack) and
     blockstates, block models, item definitions, and initial loot tables.

Run from repository root:
    py -I tools/make_skybreak_assets.py
"""
from __future__ import annotations

import json
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REALISTIC = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"

TEX_BLOCK = ASSETS / "textures/block/skybreak"
TEX_BLOCK_REAL = REALISTIC / "textures/block/skybreak"
TEX_ENTITY = ASSETS / "textures/entity/skybreak"
BLOCKSTATES = ASSETS / "blockstates"
MODELS_BLOCK = ASSETS / "models/block/skybreak"
ITEMS_DIR = ASSETS / "items"
LOOT_BLOCKS = DATA / "loot_table/blocks"


def ensure_dirs() -> None:
    for d in (TEX_BLOCK, TEX_BLOCK_REAL, TEX_ENTITY, BLOCKSTATES, MODELS_BLOCK, ITEMS_DIR, LOOT_BLOCKS):
        d.mkdir(parents=True, exist_ok=True)


def write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------
# Fast vectorized tileable & non-tileable value-noise / fBM helpers
# ---------------------------------------------------------------------------
def _smoothstep(t: np.ndarray) -> np.ndarray:
    return t * t * (3.0 - 2.0 * t)


def value_noise_2d(h: int, w: int, grid_y: int, grid_x: int, seed: int, tile_x: bool = False, tile_y: bool = False) -> np.ndarray:
    rng = np.random.default_rng(seed)
    gy = grid_y + (0 if tile_y else 1)
    gx = grid_x + (0 if tile_x else 1)
    g = rng.random((gy, gx), dtype=np.float32)

    ys = np.linspace(0.0, grid_y, h, endpoint=False, dtype=np.float32)
    xs = np.linspace(0.0, grid_x, w, endpoint=False, dtype=np.float32)
    yi = np.floor(ys).astype(np.int32)
    xi = np.floor(xs).astype(np.int32)
    yf = _smoothstep(ys - yi)[:, None]
    xf = _smoothstep(xs - xi)[None, :]

    yi1 = (yi + 1) % grid_y if tile_y else np.minimum(yi + 1, grid_y)
    xi1 = (xi + 1) % grid_x if tile_x else np.minimum(xi + 1, grid_x)

    v00 = g[yi[:, None], xi[None, :]]
    v10 = g[yi[:, None], xi1[None, :]]
    v01 = g[yi1[:, None], xi[None, :]]
    v11 = g[yi1[:, None], xi1[None, :]]

    top = v00 * (1.0 - xf) + v10 * xf
    bot = v01 * (1.0 - xf) + v11 * xf
    return top * (1.0 - yf) + bot * yf


def fbm_2d(h: int, w: int, base_y: int, base_x: int, octaves: int, seed: int,
           tile_x: bool = False, tile_y: bool = False, persistence: float = 0.52) -> np.ndarray:
    acc = np.zeros((h, w), dtype=np.float32)
    amp = 1.0
    total = 0.0
    for i in range(octaves):
        mul = 1 << i
        acc += amp * value_noise_2d(h, w, base_y * mul, base_x * mul, seed + i * 97, tile_x=tile_x, tile_y=tile_y)
        total += amp
        amp *= persistence
    return acc / total


def save_rgba(path: Path, arr: np.ndarray) -> None:
    arr_u8 = np.clip(arr * 255.0, 0, 255).astype(np.uint8)
    Image.fromarray(arr_u8, mode="RGBA").save(path)


# ---------------------------------------------------------------------------
# 1. Sky & Volumetric Phenomenon Textures
# ---------------------------------------------------------------------------
def generate_cloud_canopy() -> None:
    """Paints the iconic storm-cloud opening with sculpted 3D billowing cumulus rims & rainbow corona."""
    size = 1024
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    u = (xx / (size - 1)) * 2.0 - 1.0  # -1..+1 left to right
    v = (yy / (size - 1)) * 2.0 - 1.0  # -1..+1 top to bottom

    # Tilt the oval opening slightly (~13 deg: top leans slightly right, bottom leans left)
    theta = math.radians(-13.0)
    ct, st = math.cos(theta), math.sin(theta)
    cx, cy = 0.03, -0.04
    du = u - cx
    dv = v - cy
    ru = du * ct - dv * st
    rv = du * st + dv * ct

    # Teardrop / tall organic oval shape: narrower at top, slightly wider mid-lower
    width_mod = 0.30 + 0.07 * np.clip(rv + 0.15, -0.5, 0.5)
    height_mod = 0.52
    base_dist = np.sqrt((ru / width_mod) ** 2 + (rv / height_mod) ** 2)

    # Multi-scale turbulence + billowed ridge noise for cauliflower cumulus structure
    n_coarse = fbm_2d(size, size, 5, 5, 5, seed=4101, persistence=0.55)
    n_med = fbm_2d(size, size, 12, 12, 5, seed=4209, persistence=0.58)
    n_fine = fbm_2d(size, size, 28, 28, 4, seed=4337, persistence=0.54)
    # Billowed puff noise: 1 - |2*n - 1| creates rounded cauliflower cumulus lobes!
    billow_med = 1.0 - np.abs(n_med * 2.0 - 1.0)
    billow_fine = 1.0 - np.abs(n_fine * 2.0 - 1.0)

    # Domain-warped coordinates so every cumulus lobe has organic cauliflower edges (never round circles!)
    n_wx = fbm_2d(size, size, 10, 10, 4, seed=4501, persistence=0.55)
    n_wy = fbm_2d(size, size, 10, 10, 4, seed=4603, persistence=0.55)
    wru = ru + (n_wx - 0.5) * 0.18
    wrv = rv + (n_wy - 0.5) * 0.18

    # Sculpted cumulus lobes ringing the opening contour (gives authentic 3D puffy cloud rim!)
    rng = np.random.default_rng(4444)
    lobe_field = np.zeros((size, size), dtype=np.float32)
    lobe_light = np.zeros((size, size), dtype=np.float32)
    num_lobes = 72
    for i in range(num_lobes):
        ang = (i / num_lobes) * math.tau + rng.uniform(-0.04, 0.04)
        l_rv = math.sin(ang) * height_mod
        l_w = 0.30 + 0.07 * max(-0.5, min(0.5, l_rv + 0.15))
        r_off = rng.uniform(0.90, 1.14)
        l_ru = math.cos(ang) * l_w * r_off
        l_rv *= r_off
        rad = rng.uniform(0.08, 0.17)
        if l_rv > 0.30:
            rad *= 0.72
        d2 = ((wru - l_ru) ** 2 + (wrv - l_rv) ** 2) / (rad * rad)
        lobe = np.clip(1.0 - d2, 0.0, 1.0)
        lobe = lobe * lobe * (3.0 - 2.0 * lobe)
        lobe_field = np.maximum(lobe_field, lobe)
        to_in_u = -l_ru
        to_in_v = -l_rv
        norm_in = math.hypot(to_in_u, to_in_v) + 1e-5
        to_in_u /= norm_in
        to_in_v /= norm_in
        dot = ((wru - l_ru) * to_in_u + (wrv - l_rv) * to_in_v) / rad
        puff_lit = np.clip(dot * 0.85 + 0.25, 0.0, 1.0) * lobe
        lobe_light = np.maximum(lobe_light, puff_lit)

    # Combine base contour + cauliflower lobes + fine billow warp
    warp = (n_coarse - 0.5) * 0.28 + (billow_med - 0.5) * 0.18 + (billow_fine - 0.5) * 0.08
    dist = base_dist + warp - lobe_field * 0.24

    # Sharp-yet-organic cloud boundary (much crisper cumulus silhouette than blurry noise)
    cloud_density = _smoothstep(np.clip((dist - 0.86) / 0.11, 0.0, 1.0))

    # Inside the opening: bright luminous clear cerulean-cyan sky
    sky_grad = np.clip((v + 1.0) * 0.5, 0.0, 1.0)
    sky_r = 0.24 + 0.30 * sky_grad + 0.18 * np.exp(-((ru * 1.7) ** 2 + ((rv - 0.18) * 1.3) ** 2))
    sky_g = 0.62 + 0.24 * sky_grad + 0.14 * np.exp(-((ru * 1.7) ** 2 + ((rv - 0.18) * 1.3) ** 2))
    sky_b = 0.97 + 0.03 * sky_grad

    # Delicate backlit white cumulus wisps peeking inside the opening rim
    inner_wisp = np.clip((billow_med * 0.6 + billow_fine * 0.4 - 0.52) * 2.4, 0.0, 1.0) * (1.0 - cloud_density)
    inner_wisp *= _smoothstep(np.clip((dist - 0.52) / 0.34, 0.0, 1.0))
    sky_r = sky_r + (0.98 - sky_r) * inner_wisp * 0.85
    sky_g = sky_g + (0.99 - sky_g) * inner_wisp * 0.85
    sky_b = sky_b + (1.00 - sky_b) * inner_wisp * 0.85

    # Iridescent rainbow corona hugging the lower inner rim of the cloud opening!
    corona_band = np.exp(-((dist - 0.84) / 0.12) ** 2) * _smoothstep(np.clip((rv - 0.06) / 0.38, 0.0, 1.0))
    corona_band *= (0.72 + 0.28 * billow_med)
    spec_t = np.clip((dist - 0.70) / 0.28, 0.0, 1.0)
    rb_r = np.clip(np.sin(spec_t * math.pi * 1.6 + 0.3) * 0.5 + 0.58, 0.0, 1.0)
    rb_g = np.clip(np.sin(spec_t * math.pi * 1.6 + 2.3) * 0.5 + 0.50, 0.0, 1.0)
    rb_b = np.clip(np.sin(spec_t * math.pi * 1.6 + 4.3) * 0.5 + 0.58, 0.0, 1.0)
    sky_r = np.clip(sky_r + rb_r * corona_band * 0.65, 0.0, 1.0)
    sky_g = np.clip(sky_g + rb_g * corona_band * 0.48, 0.0, 1.0)
    sky_b = np.clip(sky_b + rb_b * corona_band * 0.55, 0.0, 1.0)

    # Storm clouds outside the opening: dramatic 3D light-to-shadow contrast!
    # Deep storm navy base far from the rim
    bot_lift = _smoothstep(np.clip((v + 0.15) * 0.85, 0.0, 1.0))
    puff_shade = np.clip(n_coarse * 0.45 + billow_med * 0.38 + billow_fine * 0.17, 0.0, 1.0)
    dark_r = 0.025 + 0.065 * puff_shade + 0.11 * bot_lift
    dark_g = 0.095 + 0.125 * puff_shade + 0.22 * bot_lift
    dark_b = 0.225 + 0.185 * puff_shade + 0.31 * bot_lift

    # Thick sculptural grey-blue mid-cloud volume right behind the silver rim
    mid_mask = np.clip(lobe_field * 0.85 + np.exp(-((dist - 0.98) / 0.18) ** 2) * 0.6, 0.0, 1.0)
    mid_r = 0.22 + 0.34 * puff_shade
    mid_g = 0.36 + 0.36 * puff_shade
    mid_b = 0.58 + 0.30 * puff_shade

    cloud_r = dark_r * (1.0 - mid_mask * 0.72) + mid_r * (mid_mask * 0.72)
    cloud_g = dark_g * (1.0 - mid_mask * 0.72) + mid_g * (mid_mask * 0.72)
    cloud_b = dark_b * (1.0 - mid_mask * 0.72) + mid_b * (mid_mask * 0.72)

    # Blinding crisp silver-white backlit cumulus rims (silver lining!)
    rim_edge = np.exp(-((dist - 0.90) / 0.055) ** 2)
    silver = np.clip(rim_edge * 0.95 + lobe_light * np.exp(-((dist - 0.95) / 0.14) ** 2) * 0.85, 0.0, 1.0)
    silver *= (0.58 + 0.42 * billow_fine)
    cloud_r = np.clip(cloud_r + (1.00 - cloud_r) * silver, 0.0, 1.0)
    cloud_g = np.clip(cloud_g + (1.00 - cloud_g) * silver, 0.0, 1.0)
    cloud_b = np.clip(cloud_b + (1.00 - cloud_b) * silver, 0.0, 1.0)

    # Subtle iridescent tint on the lower inner cloud puffs
    cloud_r = np.clip(cloud_r + rb_r * corona_band * 0.40, 0.0, 1.0)
    cloud_g = np.clip(cloud_g + rb_g * corona_band * 0.30, 0.0, 1.0)
    cloud_b = np.clip(cloud_b + rb_b * corona_band * 0.35, 0.0, 1.0)

    r = sky_r * (1.0 - cloud_density) + cloud_r * cloud_density
    g = sky_g * (1.0 - cloud_density) + cloud_g * cloud_density
    b = sky_b * (1.0 - cloud_density) + cloud_b * cloud_density

    # Soft organic alpha fade outside the sculpted cumulus rim so it blends 100% seamlessly into STORM_DOME!
    # Keep full opacity inside the opening & across the sculpted cumulus clouds (dist <= 1.25), then dissolve smoothly.
    cloud_fade = 1.0 - _smoothstep(np.clip((dist - 1.18) / 0.55, 0.0, 1.0))
    edge_r = np.sqrt(u * u + v * v)
    quad_fade = 1.0 - _smoothstep(np.clip((edge_r - 0.65) / 0.32, 0.0, 1.0))
    alpha = cloud_fade * quad_fade

    save_rgba(TEX_ENTITY / "skybreak_cloud_canopy.png", np.stack([r, g, b, alpha], axis=-1))

    # Secondary inner silver-lining cumulus puff layer (subtle 3D parallax depth)
    rim_only_alpha = np.clip(silver * 0.82, 0.0, 1.0) * alpha
    rim_only_r = np.clip(0.88 + 0.12 * billow_fine + rb_r * corona_band * 0.35, 0.0, 1.0)
    rim_only_g = np.clip(0.93 + 0.07 * billow_fine + rb_g * corona_band * 0.25, 0.0, 1.0)
    rim_only_b = np.clip(0.99 + 0.01 * billow_fine + rb_b * corona_band * 0.30, 0.0, 1.0)
    save_rgba(TEX_ENTITY / "skybreak_cloud_rim_inner.png",
              np.stack([rim_only_r, rim_only_g, rim_only_b, rim_only_alpha * 0.65], axis=-1))


def generate_storm_dome() -> None:
    """Clear sunlit cerulean sky dome seen through the 3D volumetric cloud opening, fading to misty horizon blue."""
    h, w = 512, 1024
    yy = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None]  # 0 = zenith, 1 = horizon
    n1 = fbm_2d(h, w, 4, 8, 4, seed=5101, tile_x=True, tile_y=False, persistence=0.52)

    # Clear bright sky overhead (#3A99F0 -> #6CC4FF) so the real sky shines through the 3D hole in the cloud deck,
    # transitioning softly to misty cerulean (#467CB2) along the lower horizon behind the distant pylons.
    horiz = _smoothstep(np.clip((yy - 0.56) / 0.44, 0.0, 1.0))
    mid = _smoothstep(np.clip(yy / 0.65, 0.0, 1.0))

    r = (0.20 + 0.22 * mid + 0.05 * n1) * (1.0 - horiz) + (0.28 + 0.05 * n1) * horiz
    g = (0.56 + 0.24 * mid + 0.05 * n1) * (1.0 - horiz) + (0.50 + 0.05 * n1) * horiz
    b = np.broadcast_to((0.94 + 0.06 * mid) * (1.0 - horiz) + 0.76 * horiz, (h, w))

    a = np.ones((h, w), dtype=np.float32)
    save_rgba(TEX_ENTITY / "skybreak_storm_dome.png", np.stack([r, g, b, a], axis=-1))


def generate_cloud_puff_atlas() -> None:
    """Generates a 4x2 atlas (1024x512 RGBA) of 8 sculpted 3D volumetric cumulus cloud puffs for real 3D cloud decks."""
    cols, rows = 4, 2
    cell = 256
    atlas = np.zeros((rows * cell, cols * cell, 4), dtype=np.float32)

    yy, xx = np.mgrid[0:cell, 0:cell].astype(np.float32)
    u = (xx / (cell - 1)) * 2.0 - 1.0  # -1..+1
    v = (yy / (cell - 1)) * 2.0 - 1.0  # -1..+1

    for idx in range(cols * rows):
        rng = np.random.default_rng(9100 + idx * 137)
        # Build each cloud puff from 7-9 overlapping soft cauliflower sub-lobes + fBM edge detail
        density = np.zeros((cell, cell), dtype=np.float32)
        top_light = np.zeros((cell, cell), dtype=np.float32)

        n_warp_x = fbm_2d(cell, cell, 6, 6, 4, seed=9200 + idx * 31)
        n_warp_y = fbm_2d(cell, cell, 6, 6, 4, seed=9300 + idx * 31)
        n_detail = fbm_2d(cell, cell, 12, 12, 4, seed=9400 + idx * 31)
        billow = 1.0 - np.abs(n_detail * 2.0 - 1.0)

        wu = u + (n_warp_x - 0.5) * 0.34
        wv = v + (n_warp_y - 0.5) * 0.34

        for k in range(9):
            if k == 0:
                cx, cy, rx, ry = 0.0, 0.0, 0.54, 0.46
            else:
                ang = (k / 8.0) * math.tau + rng.uniform(-0.3, 0.3)
                rad = rng.uniform(0.18, 0.42)
                cx = math.cos(ang) * rad * 1.15
                cy = math.sin(ang) * rad * 0.88
                rx = rng.uniform(0.26, 0.46)
                ry = rng.uniform(0.24, 0.42)
            d2 = ((wu - cx) / rx) ** 2 + ((wv - cy) / ry) ** 2
            lobe = np.clip(1.0 - d2, 0.0, 1.0)
            lobe = lobe * lobe * (3.0 - 2.0 * lobe)
            # Subtle 3D internal shading: top-left/top of each lobe brighter, bottom shadowed
            shade = np.clip(0.68 - (wv - cy) / (ry * 1.6) * 0.38, 0.25, 1.0)
            top_light = np.maximum(top_light, lobe * shade)
            density = np.maximum(density, lobe)

        # Modulate silhouette with crisp cumulus billow noise & soft circular edge cutoff
        edge_r = np.sqrt(u * u + v * v)
        radial_cut = 1.0 - _smoothstep(np.clip((edge_r - 0.68) / 0.30, 0.0, 1.0))
        alpha = np.clip((density * (0.72 + 0.38 * billow) - 0.08) * 1.35, 0.0, 1.0) * radial_cut

        # Neutral white-to-soft-grey internal volume shading (vertex color tints it dark navy, sunlit white, or rainbow!)
        lum = np.clip(0.58 + 0.42 * top_light * (0.78 + 0.22 * billow), 0.45, 1.0)
        # Subtle warm-white highlight on upper billow crests
        r = lum
        g = lum
        b = np.clip(lum * 1.03, 0.0, 1.0)

        row = idx // cols
        col = idx % cols
        atlas[row * cell:(row + 1) * cell, col * cell:(col + 1) * cell, 0] = r
        atlas[row * cell:(row + 1) * cell, col * cell:(col + 1) * cell, 1] = g
        atlas[row * cell:(row + 1) * cell, col * cell:(col + 1) * cell, 2] = b
        atlas[row * cell:(row + 1) * cell, col * cell:(col + 1) * cell, 3] = alpha

    save_rgba(TEX_ENTITY / "skybreak_cloud_puffs.png", atlas)


def generate_godrays() -> None:
    """Generates volumetric cool blue and prismatic rainbow crepuscular ray curtains."""
    h, w = 1024, 512
    yy = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None]  # 0 = top (cloud hole), 1 = bottom (grass)
    xx = np.linspace(0.0, 1.0, w, dtype=np.float32)[None, :]

    # Vertical envelope: smooth fade-in at cloud hole, strong along shaft, gentle glow at ground
    v_top = _smoothstep(np.clip(yy / 0.22, 0.0, 1.0))
    v_bot = 1.0 - _smoothstep(np.clip((yy - 0.86) / 0.14, 0.0, 1.0)) * 0.65
    v_env = v_top * v_bot

    # Horizontal soft edges so no hard quad border ever appears
    h_env = _smoothstep(np.clip(xx / 0.18, 0.0, 1.0)) * _smoothstep(np.clip((1.0 - xx) / 0.18, 0.0, 1.0))

    # Fine vertical light-beam striations (crepuscular rays)
    rng = np.random.default_rng(6101)
    x_1d = np.linspace(0.0, 1.0, w, dtype=np.float32)
    streaks = np.zeros(w, dtype=np.float32)
    for freq, amp in [(5, 0.35), (11, 0.30), (23, 0.22), (41, 0.13)]:
        phase = rng.uniform(0.0, math.tau)
        streaks += amp * (0.5 + 0.5 * np.sin(x_1d * freq * math.tau + phase))
    streaks = np.clip(streaks, 0.0, 1.0)[None, :]
    # Subtle lengthwise turbulence
    turb = fbm_2d(h, w, 4, 16, 3, seed=6203)
    beam = (0.38 + 0.62 * streaks) * (0.82 + 0.18 * turb)

    # 1. Cool sky-blue / cyan-white volumetric god-ray curtain (silky & transparent so clouds shine clearly behind)
    blue_alpha = np.clip(v_env * h_env * (0.35 + 0.65 * beam) * 0.48, 0.0, 1.0)
    b_r = 0.65 + 0.25 * yy + 0.10 * streaks
    b_g = 0.86 + 0.11 * yy + 0.03 * streaks
    b_b = np.full((h, w), 1.0, dtype=np.float32)
    save_rgba(TEX_ENTITY / "skybreak_godray_blue.png", np.stack([b_r, b_g, b_b, blue_alpha], axis=-1))

    # 2. Vivid-yet-dreamy pastel iridescent rainbow god-ray curtain (rose-pink, peach-gold, aqua-cyan, soft violet)
    rb_phase = xx * 1.45 + 0.05
    rr = 0.72 + 0.28 * np.sin(rb_phase * math.tau + 0.15)
    rg = 0.70 + 0.28 * np.sin(rb_phase * math.tau + 2.20)
    rb = 0.76 + 0.24 * np.sin(rb_phase * math.tau + 4.15)

    # Luminous pastel rainbow streaks
    rr = np.broadcast_to(np.clip(rr * 0.86 + 0.14 + 0.10 * streaks, 0.0, 1.0), (h, w))
    rg = np.broadcast_to(np.clip(rg * 0.86 + 0.14 + 0.10 * streaks, 0.0, 1.0), (h, w))
    rb = np.broadcast_to(np.clip(rb * 0.86 + 0.14 + 0.10 * streaks, 0.0, 1.0), (h, w))

    rb_streaks = np.power(np.clip(streaks, 0.0, 1.0), 1.25)
    rb_alpha = np.clip(v_env * h_env * (0.32 + 0.68 * rb_streaks) * 0.54, 0.0, 1.0)
    save_rgba(TEX_ENTITY / "skybreak_godray_rainbow.png", np.stack([rr, rg, rb, rb_alpha], axis=-1))


def generate_horizon_mist() -> None:
    """Soft luminous azure-blue mist band hugging the horizon with zero hard top or side edges."""
    h, w = 256, 512
    yy = np.linspace(0.0, 1.0, h, dtype=np.float32)[:, None]  # 0 = top, 1 = bottom (ground)
    xx = np.linspace(0.0, 1.0, w, dtype=np.float32)[None, :]

    n = fbm_2d(h, w, 4, 8, 4, seed=7101, tile_x=True)
    # Power-curve vertical fade so top edge is 100% invisible (zero rectangular seam!)
    v_fade = np.power(np.clip(yy, 0.0, 1.0), 2.4)
    h_fade = _smoothstep(np.clip(xx / 0.18, 0.0, 1.0)) * _smoothstep(np.clip((1.0 - xx) / 0.18, 0.0, 1.0))
    center_glow = np.exp(-((xx - 0.48) / 0.35) ** 2)

    r = 0.34 + 0.34 * center_glow * v_fade + 0.05 * n
    g = 0.56 + 0.28 * center_glow * v_fade + 0.05 * n
    b = 0.82 + 0.14 * center_glow * v_fade + 0.03 * n
    a = np.clip(v_fade * h_fade * (0.62 + 0.20 * center_glow) * (0.86 + 0.14 * n), 0.0, 0.85)
    save_rgba(TEX_ENTITY / "skybreak_horizon_mist.png", np.stack([r, g, b, a], axis=-1))


# ---------------------------------------------------------------------------
# 2. Block Textures (128x128 + labPBR _n / _s)
# ---------------------------------------------------------------------------
def write_block_pbr(name: str, rgb: np.ndarray, height_map: np.ndarray,
                    roughness: float = 0.85, emissive: float = 0.0, alpha: np.ndarray | None = None) -> None:
    """Saves diffuse (main + realistic) and labPBR _n / _s (realistic)."""
    h, w = rgb.shape[:2]
    if alpha is None:
        a = np.ones((h, w), dtype=np.float32)
    else:
        a = alpha
    rgba = np.concatenate([np.clip(rgb, 0.0, 1.0), np.clip(a, 0.0, 1.0)[..., None]], axis=-1)
    save_rgba(TEX_BLOCK / f"{name}.png", rgba)
    save_rgba(TEX_BLOCK_REAL / f"{name}.png", rgba)

    # Normal map from height_map (Sobel-like wrap-around gradient)
    gx = (np.roll(height_map, -1, axis=1) - np.roll(height_map, 1, axis=1)) * 1.8
    gy = (np.roll(height_map, -1, axis=0) - np.roll(height_map, 1, axis=0)) * 1.8
    nx = np.clip(-gx * 0.5 + 0.5, 0.0, 1.0)
    ny = np.clip(-gy * 0.5 + 0.5, 0.0, 1.0)
    nz = np.ones_like(height_map)
    ao = np.clip(0.75 + 0.25 * height_map, 0.0, 1.0)
    save_rgba(TEX_BLOCK_REAL / f"{name}_n.png", np.stack([nx, ny, nz, ao], axis=-1))

    # labPBR specular: R = perceptual smoothness (1 - roughness), G = F0, B = porosity, A = emission (0..254/255)
    smooth = np.clip((1.0 - roughness) + (height_map - 0.5) * 0.08, 0.02, 0.98)
    f0 = np.full((h, w), 0.04, dtype=np.float32)
    porosity = np.full((h, w), 0.35, dtype=np.float32)
    # In labPBR, alpha=255 means NO emission; 1..254 is emission intensity!
    em_val = (255.0 / 255.0) if emissive <= 0.001 else np.clip(emissive * (254.0 / 255.0), 1.0 / 255.0, 254.0 / 255.0)
    em = np.full((h, w), em_val, dtype=np.float32)
    save_rgba(TEX_BLOCK_REAL / f"{name}_s.png", np.stack([smooth, f0, porosity, em], axis=-1))


def make_turf_texture(name: str, base_rgb: tuple[float, float, float], hi_rgb: tuple[float, float, float],
                      seed: int, emissive: float = 0.0) -> None:
    s = 128
    n_macro = fbm_2d(s, s, 4, 4, 4, seed=seed, tile_x=True, tile_y=True)
    # Wind-swept directional grass micro-blades (stretched along diagonal wind)
    n_blade = fbm_2d(s, s, 16, 48, 3, seed=seed + 31, tile_x=True, tile_y=True)
    n_fine = value_noise_2d(s, s, 64, 64, seed=seed + 77, tile_x=True, tile_y=True)
    mix = np.clip(n_macro * 0.45 + n_blade * 0.40 + n_fine * 0.15, 0.0, 1.0)
    rgb = np.zeros((s, s, 3), dtype=np.float32)
    for c in range(3):
        rgb[..., c] = base_rgb[c] * (1.0 - mix) + hi_rgb[c] * mix
    write_block_pbr(name, rgb, mix, roughness=0.88, emissive=emissive)


def make_grass_blades_texture(name: str, root_rgb: tuple[float, float, float], tip_rgb: tuple[float, float, float],
                              seed: int, tall: bool = False, emissive: float = 0.0) -> None:
    """Generates a 16-frame seamless wind-swaying grass sprite strip (128x2048) + .png.mcmeta (interpolate: true)."""
    s = 128
    frames = 16
    rng = np.random.default_rng(seed)

    # Pre-sample blade parameters so every blade sways continuously across all 16 frames
    num_blades = 58 if tall else 46
    blades = []
    for _ in range(num_blades):
        x0 = rng.uniform(6, s - 6)
        blade_h = rng.uniform(s * 0.70, s * 0.96) if tall else rng.uniform(s * 0.48, s * 0.86)
        base_lean = rng.uniform(-28.0, -10.0)
        sway_amp = rng.uniform(5.5, 11.5) if tall else rng.uniform(4.0, 9.0)
        phase = rng.uniform(0.0, math.tau)
        width_base = rng.uniform(2.2, 4.0)
        shade = rng.uniform(0.76, 1.18)
        blades.append((x0, blade_h, base_lean, sway_amp, phase, width_base, shade))

    strip_rgb = np.zeros((s * frames, s, 3), dtype=np.float32)
    strip_alpha = np.zeros((s * frames, s), dtype=np.float32)
    strip_height = np.zeros((s * frames, s), dtype=np.float32)

    for f in range(frames):
        theta = (f / frames) * math.tau
        rgb = np.zeros((s, s, 3), dtype=np.float32)
        alpha = np.zeros((s, s), dtype=np.float32)
        height = np.zeros((s, s), dtype=np.float32)

        for x0, blade_h, base_lean, sway_amp, phase, width_base, shade in blades:
            # Slow organic wind wave + gentle secondary gust harmonic
            lean = base_lean + sway_amp * math.sin(theta + phase) + (sway_amp * 0.25) * math.sin(2.0 * theta + phase * 1.7)
            steps = int(blade_h * 1.35)
            for st in range(steps):
                t = st / max(1, steps - 1)  # 0 at root, 1 at tip
                y = int(round((s - 1) - t * blade_h))
                if y < 0 or y >= s:
                    continue
                x_center = x0 + lean * (t ** 1.65)
                half_w = max(0.5, width_base * (1.0 - t * 0.82))
                x_min = int(math.floor(x_center - half_w))
                x_max = int(math.ceil(x_center + half_w))
                for x in range(x_min, x_max + 1):
                    if 0 <= x < s:
                        c_r = (root_rgb[0] * (1.0 - t) + tip_rgb[0] * t) * shade
                        c_g = (root_rgb[1] * (1.0 - t) + tip_rgb[1] * t) * shade
                        c_b = (root_rgb[2] * (1.0 - t) + tip_rgb[2] * t) * shade
                        rgb[y, x, 0] = min(1.0, c_r)
                        rgb[y, x, 1] = min(1.0, c_g)
                        rgb[y, x, 2] = min(1.0, c_b)
                        alpha[y, x] = 1.0
                        height[y, x] = 0.3 + 0.7 * t

        y_off = f * s
        strip_rgb[y_off:y_off + s] = rgb
        strip_alpha[y_off:y_off + s] = alpha
        strip_height[y_off:y_off + s] = height

    write_block_pbr(name, strip_rgb, strip_height, roughness=0.86, emissive=emissive, alpha=strip_alpha)

    mcmeta = {"animation": {"frametime": 4, "interpolate": True}}
    write_json(TEX_BLOCK / f"{name}.png.mcmeta", mcmeta)
    write_json(TEX_BLOCK_REAL / f"{name}.png.mcmeta", mcmeta)
    write_json(TEX_BLOCK_REAL / f"{name}_n.png.mcmeta", mcmeta)
    write_json(TEX_BLOCK_REAL / f"{name}_s.png.mcmeta", mcmeta)


def make_pylon_textures() -> None:
    """Slender high-voltage steel lattice transmission tower & crossarm textures."""
    s = 128
    # 1. Steel lattice truss (X-bracing + corner uprights, transparent open interior)
    rgb = np.zeros((s, s, 3), dtype=np.float32)
    alpha = np.zeros((s, s), dtype=np.float32)
    hmap = np.zeros((s, s), dtype=np.float32)

    steel = np.array([0.16, 0.25, 0.36], dtype=np.float32)  # cool atmospheric blue-steel
    steel_hi = np.array([0.24, 0.35, 0.48], dtype=np.float32)
    n = value_noise_2d(s, s, 32, 32, seed=8801, tile_x=True, tile_y=True)

    yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
    # Outer frame uprights (left/right edges) + top/bottom horizontal bars
    frame = (xx < 9) | (xx >= s - 9) | (yy < 7) | (yy >= s - 7)
    # Crisp diagonal X-bracing
    diag1 = np.abs(xx - yy) < 5.5
    diag2 = np.abs((s - 1 - xx) - yy) < 5.5
    # Secondary half-X mid bar
    mid_bar = np.abs(yy - s * 0.5) < 4.0
    mask = frame | diag1 | diag2 | mid_bar

    for c in range(3):
        rgb[..., c] = np.where(mask, steel[c] * (1.0 - n * 0.35) + steel_hi[c] * (n * 0.35), 0.0)
    alpha = np.where(mask, 1.0, 0.0).astype(np.float32)
    hmap = np.where(mask, 0.75, 0.0).astype(np.float32)
    write_block_pbr("sb_pylon_lattice", rgb, hmap, roughness=0.55, emissive=0.0, alpha=alpha)

    # 2. Cross-arm beam (slender tapered horizontal truss bar)
    rgb2 = np.zeros((s, s, 3), dtype=np.float32)
    mask2 = (yy >= 44) & (yy <= 84) & ((yy < 51) | (yy > 77) | (np.abs(((xx % 40) - 20) - (yy - 64)) < 5.0)
                                       | (np.abs(((xx % 40) - 20) + (yy - 64)) < 5.0))
    for c in range(3):
        rgb2[..., c] = np.where(mask2, steel[c] * (1.0 - n * 0.3) + steel_hi[c] * (n * 0.3), 0.0)
    write_block_pbr("sb_pylon_crossarm", rgb2, np.where(mask2, 0.7, 0.0).astype(np.float32),
                    roughness=0.55, emissive=0.0, alpha=np.where(mask2, 1.0, 0.0).astype(np.float32))


def generate_block_assets() -> None:
    # 1. Deep storm-shadowed meadow turf (3 clean variants to prevent tiling repetition)
    make_turf_texture("sb_shadow_turf", (0.045, 0.135, 0.118), (0.095, 0.235, 0.195), seed=101)
    make_turf_texture("sb_shadow_turf_v1", (0.042, 0.128, 0.115), (0.088, 0.222, 0.188), seed=102)
    make_turf_texture("sb_shadow_turf_v2", (0.048, 0.142, 0.120), (0.102, 0.242, 0.200), seed=103)

    # 2. Penumbra transitional olive-gold meadow turf
    make_turf_texture("sb_edge_turf", (0.20, 0.36, 0.16), (0.46, 0.56, 0.20), seed=201, emissive=0.18)

    # 3. Blinding golden-yellow sunlit meadow turf (emissive so it glows like pure sunbeam!)
    make_turf_texture("sb_sunlit_turf", (0.86, 0.80, 0.22), (1.00, 0.98, 0.56), seed=301, emissive=0.88)
    make_turf_texture("sb_sunlit_turf_v1", (0.88, 0.83, 0.26), (1.00, 0.99, 0.62), seed=302, emissive=0.92)

    # 4. Windswept grass blades (shadow, tall shadow, penumbra edge, glowing golden sunlit)
    make_grass_blades_texture("sb_shadow_grass", (0.025, 0.085, 0.080), (0.095, 0.245, 0.205), seed=401, tall=False)
    make_grass_blades_texture("sb_shadow_tall_grass", (0.022, 0.078, 0.074), (0.105, 0.260, 0.215), seed=402, tall=True)
    make_grass_blades_texture("sb_edge_grass", (0.14, 0.28, 0.12), (0.52, 0.64, 0.22), seed=403, tall=False, emissive=0.16)
    make_grass_blades_texture("sb_sunlit_grass", (0.80, 0.74, 0.18), (1.00, 0.99, 0.62), seed=404, tall=False, emissive=0.92)

    # 5. Distant power transmission pylon lattice & cross-arm
    make_pylon_textures()


# ---------------------------------------------------------------------------
# 3. Blockstates, Block Models, Item Definitions & Initial Loot Tables
# ---------------------------------------------------------------------------
def write_cube_block(block_id: str, variants: list[str]) -> None:
    var_entries = []
    for tex in variants:
        model_name = f"noclip_backrooms:block/skybreak/{tex}"
        write_json(MODELS_BLOCK / f"{tex}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"noclip_backrooms:block/skybreak/{tex}"}
        })
        var_entries.append({"model": model_name})
    write_json(BLOCKSTATES / f"{block_id}.json", {
        "variants": {"": var_entries if len(var_entries) > 1 else var_entries[0]}
    })
    write_json(ITEMS_DIR / f"{block_id}.json", {
        "model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/skybreak/{variants[0]}"}
    })
    write_initial_loot(block_id)


def write_cross_grass(block_id: str, tex: str) -> None:
    model_name = f"noclip_backrooms:block/skybreak/{block_id}"
    write_json(MODELS_BLOCK / f"{block_id}.json", {
        "parent": "minecraft:block/cross",
        "render_type": "minecraft:cutout",
        "textures": {"cross": f"noclip_backrooms:block/skybreak/{tex}"}
    })
    write_json(BLOCKSTATES / f"{block_id}.json", {
        "variants": {"": {"model": model_name}}
    })
    write_json(ITEMS_DIR / f"{block_id}.json", {
        "model": {"type": "minecraft:model", "model": model_name}
    })
    write_initial_loot(block_id)


def write_pylon_block(block_id: str, tex: str, crossarm: bool = False) -> None:
    model_name = f"noclip_backrooms:block/skybreak/{block_id}"
    if crossarm:
        # Thin horizontal truss bar centered vertically
        write_json(MODELS_BLOCK / f"{block_id}.json", {
            "parent": "minecraft:block/block",
            "render_type": "minecraft:cutout",
            "textures": {
                "all": f"noclip_backrooms:block/skybreak/{tex}",
                "particle": f"noclip_backrooms:block/skybreak/{tex}"
            },
            "elements": [{
                "from": [0, 5, 5],
                "to": [16, 11, 11],
                "faces": {
                    "north": {"texture": "#all"},
                    "south": {"texture": "#all"},
                    "east": {"texture": "#all"},
                    "west": {"texture": "#all"},
                    "up": {"texture": "#all"},
                    "down": {"texture": "#all"}
                }
            }]
        })
    else:
        write_json(MODELS_BLOCK / f"{block_id}.json", {
            "parent": "minecraft:block/cube_all",
            "render_type": "minecraft:cutout",
            "textures": {"all": f"noclip_backrooms:block/skybreak/{tex}"}
        })
    write_json(BLOCKSTATES / f"{block_id}.json", {
        "variants": {"": {"model": model_name}}
    })
    write_json(ITEMS_DIR / f"{block_id}.json", {
        "model": {"type": "minecraft:model", "model": model_name}
    })
    write_initial_loot(block_id)


def write_initial_loot(block_id: str) -> None:
    path = LOOT_BLOCKS / f"{block_id}.json"
    if not path.exists():
        write_json(path, {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1.0,
                "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{block_id}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
            }]
        })


def generate_models_and_states() -> None:
    write_cube_block("sb_shadow_turf", ["sb_shadow_turf", "sb_shadow_turf_v1", "sb_shadow_turf_v2"])
    write_cube_block("sb_edge_turf", ["sb_edge_turf"])
    write_cube_block("sb_sunlit_turf", ["sb_sunlit_turf", "sb_sunlit_turf_v1"])

    write_cross_grass("sb_shadow_grass", "sb_shadow_grass")
    write_cross_grass("sb_shadow_tall_grass", "sb_shadow_tall_grass")
    write_cross_grass("sb_edge_grass", "sb_edge_grass")
    write_cross_grass("sb_sunlit_grass", "sb_sunlit_grass")

    write_pylon_block("sb_pylon_lattice", "sb_pylon_lattice", crossarm=False)
    write_pylon_block("sb_pylon_crossarm", "sb_pylon_crossarm", crossarm=True)


def main() -> None:
    ensure_dirs()
    print("Painting Skybreak cloud puff atlas, sunlit sky dome, god rays, and horizon mist...")
    generate_cloud_canopy()
    generate_storm_dome()
    generate_cloud_puff_atlas()
    generate_godrays()
    generate_horizon_mist()
    print("Generating 128px labPBR meadow turf, windswept grass, and power pylon textures...")
    generate_block_assets()
    generate_models_and_states()
    print("Done! Remember to run: py -I tools/make_level_block_drops.py")


if __name__ == "__main__":
    main()
