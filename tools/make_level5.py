"""Generates all Level 5 ("Terror Hotel") Phase 1 textures (128x128 surfaces, 64x64 props),
labPBR _n/_s maps, realistic resource pack variants (compositing CC0 ambientCG substrates),
blockstates, 3D block models, item definitions, and base loot tables.

Run from repository root:
    py -I tools/make_level5.py
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REALISTIC = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
DATA = ROOT / "src/main/resources/data/noclip_backrooms"
CACHE = Path(__file__).resolve().parent / ".cache/ambientcg"

TEX_MAIN = ASSETS / "textures/block/level5"
TEX_REAL = REALISTIC / "textures/block/level5"
ITEM_TEX_MAIN = ASSETS / "textures/item/level5"
MODELS = ASSETS / "models/block/level5"
ITEM_MODELS = ASSETS / "models/item/level5"
BLOCKSTATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
LOOT = DATA / "loot_table/blocks"

NS = "noclip_backrooms:block/level5/"
INS = "noclip_backrooms:item/level5/"
SURF = 128
PROP = 64


# ---------------------------------------------------------------------------- Material & Noise Helpers

class Mat:
    def __init__(self, size, color, smooth=0.2, f0=10, porosity=0, glow=0.0):
        self.size = size
        self.color = np.ones((size, size, 3), dtype=np.float32) * np.array(color, dtype=np.float32)
        self.height = np.zeros((size, size), dtype=np.float32)
        self.smooth = np.full((size, size), float(smooth), dtype=np.float32)
        self.f0 = np.full((size, size), float(f0), dtype=np.float32)
        self.porosity = np.full((size, size), float(porosity), dtype=np.float32)
        self.glow = np.full((size, size), float(glow), dtype=np.float32)

    def copy(self):
        c = Mat(self.size, (0, 0, 0))
        c.color = self.color.copy()
        c.height = self.height.copy()
        c.smooth = self.smooth.copy()
        c.f0 = self.f0.copy()
        c.porosity = self.porosity.copy()
        c.glow = self.glow.copy()
        return c


def grid_xy(size):
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    return x, y


def vnoise(size, seed, cells_x, cells_y=None):
    cells_y = cells_y or cells_x
    x, y = grid_xy(size)
    grid = np.random.default_rng(seed).uniform(-1.0, 1.0, (cells_y, cells_x)).astype(np.float32)
    gx, gy = x * cells_x / size, y * cells_y / size
    x0, y0 = gx.astype(int), gy.astype(int)
    tx, ty = gx - x0, gy - y0
    tx, ty = tx * tx * (3.0 - 2.0 * tx), ty * ty * (3.0 - 2.0 * ty)
    x1, y1 = (x0 + 1) % cells_x, (y0 + 1) % cells_y
    top = grid[y0, x0] * (1.0 - tx) + grid[y0, x1] * tx
    bot = grid[y1, x0] * (1.0 - tx) + grid[y1, x1] * tx
    return top * (1.0 - ty) + bot * ty


def fbm(size, seed, base_cells=4):
    acc = np.zeros((size, size), dtype=np.float32)
    w = 1.0
    norm = 0.0
    for i in range(4):
        acc += vnoise(size, seed + i * 7, min(size, base_cells * (2 ** i))) * w
        norm += w
        w *= 0.5
    return acc / norm


def sstep(lo, hi, val):
    t = np.clip((val - lo) / max(1e-5, hi - lo), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def inside_mask(size):
    x, y = grid_xy(size)
    edge = np.minimum.reduce([x, y, size - 1 - x, size - 1 - y])
    return sstep(1.0, size * 0.16, edge)


def paint(m, mask, color=None, height=None, smooth=None, f0=None, porosity=None, glow=None):
    if color is not None:
        m.color += (np.array(color, dtype=np.float32) - m.color) * mask[..., None]
    for attr, val in (("height", height), ("smooth", smooth), ("f0", f0), ("porosity", porosity), ("glow", glow)):
        if val is not None:
            arr = getattr(m, attr)
            arr += (val - arr) * mask


def tint(m, mask, mult):
    m.color *= 1.0 + (np.array(mult, dtype=np.float32) - 1.0) * mask[..., None]


def cached_substrate(asset, size, strength=0.4):
    folder = CACHE / asset
    if not folder.exists():
        return None
    files = list(folder.rglob("*_Color.jpg")) + list(folder.rglob("*_Color.png"))
    if not files:
        return None
    img = Image.open(files[0]).convert("L").resize((size, size), Image.Resampling.LANCZOS)
    g = np.asarray(img, dtype=np.float32) / 255.0
    delta = (g - float(g.mean())) * strength
    return delta


def apply_substrate(m, asset, seed, strength=0.25, height_scale=0.6):
    delta = cached_substrate(asset, m.size, strength)
    if delta is None:
        delta = fbm(m.size, seed, 8) * (strength * 0.35)
    m.color *= np.clip(1.0 + delta[..., None], 0.65, 1.35)
    m.height += delta * height_scale


# ---------------------------------------------------------------------------- Surface Textures (128x128)

def make_damask(base_col, motif_col, line_col, seed, variant=0):
    m = Mat(SURF, base_col, smooth=0.24, f0=10, porosity=16)
    x, y = grid_xy(SURF)
    weave = vnoise(SURF, seed, 64, 128) * 0.03 + vnoise(SURF, seed + 1, 128, 32) * 0.02
    m.color *= (1.0 + weave)[..., None]
    m.height += weave * 1.4

    # Vertical satin stripes + Art Deco / Victorian damask diamond medallions (seamless mod 32)
    col = x % 32.0
    stripe = sstep(0.0, 1.0, col) * (1.0 - sstep(2.5, 3.5, col))
    paint(m, stripe * 0.45, line_col, height=-0.35, smooth=0.18)

    sheen_shift = (variant % 4) * 0.035
    cx = (x % 32.0) - 16.0
    cy = ((y + 16.0 * ((x // 32.0) % 2)) % 32.0) - 16.0
    diamond = np.abs(cx) * 0.9 + np.abs(cy) * 0.72
    outer = (1.0 - sstep(8.2, 9.4, diamond)) * sstep(5.8, 6.8, diamond)
    core = 1.0 - sstep(2.6, 3.8, np.hypot(cx, cy))
    scroll = (1.0 - sstep(1.0, 1.8, np.abs(np.abs(cx) - 4.5))) * (1.0 - sstep(6.0, 8.0, np.abs(cy)))
    motif = np.clip(outer + core + scroll * 0.6, 0.0, 1.0)
    paint(m, motif, motif_col, height=0.6, smooth=0.44 + sheen_shift)

    # Subtle clean fabric sheen differences for variants 1..3 (zero dirt!)
    if variant > 0:
        sheen = (0.5 + 0.5 * np.sin((x + variant * 11) * math.pi / 16.0)) * 0.045
        m.color *= (1.0 + sheen)[..., None]
    return m


def make_wainscot():
    m = Mat(SURF, (62, 31, 20), smooth=0.46, f0=14, porosity=12)
    x, y = grid_xy(SURF)
    grain = vnoise(SURF, 501, 16, 128) * 0.06
    m.color *= (1.0 + grain)[..., None]
    m.height += grain * 1.2
    # Top rail & bottom plinth
    top_rail = 1.0 - sstep(10.0, 14.0, y)
    bot_rail = sstep(112.0, 116.0, y)
    paint(m, np.maximum(top_rail, bot_rail), (76, 39, 25), height=0.9, smooth=0.52)
    # Two raised mahogany panels per block (period 64)
    px = x % 64.0
    panel = sstep(6.0, 9.0, px) * (1.0 - sstep(55.0, 58.0, px)) * sstep(22.0, 25.0, y) * (1.0 - sstep(103.0, 106.0, y))
    bevel = sstep(5.0, 7.0, px) * (1.0 - sstep(57.0, 59.0, px)) * sstep(21.0, 23.0, y) * (1.0 - sstep(105.0, 107.0, y)) - panel
    paint(m, np.clip(bevel, 0, 1), (42, 20, 13), height=-0.8)
    paint(m, panel, (72, 37, 23), height=0.65, smooth=0.50)
    return m


def make_wood_panel():
    m = Mat(SURF, (68, 35, 22), smooth=0.48, f0=14, porosity=10)
    x, y = grid_xy(SURF)
    grain = vnoise(SURF, 502, 16, 128) * 0.07 + vnoise(SURF, 503, 32, 128) * 0.03
    m.color *= (1.0 + grain)[..., None]
    m.height += grain * 1.5
    seam = ((x % 32.0) < 1.5).astype(np.float32)
    paint(m, seam, (42, 21, 13), height=-0.7)
    return m


def make_gilded_molding():
    m = Mat(SURF, (96, 36, 26), smooth=0.42, f0=22, porosity=10)
    x, y = grid_xy(SURF)
    # Ornate gold cornice strips at top and bottom of molding block
    gold1 = sstep(8.0, 11.0, y) * (1.0 - sstep(24.0, 27.0, y))
    gold2 = sstep(96.0, 99.0, y) * (1.0 - sstep(112.0, 115.0, y))
    dentil = (((x % 16.0) < 9.0) & (y >= 28.0) & (y < 44.0)).astype(np.float32)
    gold = np.clip(gold1 + gold2 + dentil, 0.0, 1.0)
    paint(m, gold, (198, 162, 74), height=0.9, smooth=0.72, f0=225)
    trim = ((y >= 46) & (y < 94)).astype(np.float32)
    paint(m, trim, (118, 44, 30), height=0.2, smooth=0.35)
    return m


def make_marble(base_col, vein_col, seed, smooth=0.72, checker=False):
    m = Mat(SURF, base_col, smooth=smooth, f0=18, porosity=4)
    x, y = grid_xy(SURF)
    if checker:
        chk = (((x // 64).astype(int) + (y // 64).astype(int)) % 2 == 1).astype(np.float32)
        paint(m, chk, (42, 42, 46), smooth=smooth)
    n1 = fbm(SURF, seed, 4)
    n2 = fbm(SURF, seed + 19, 8)
    vein = 1.0 - sstep(0.0, 0.14, np.abs(np.sin((x + y) * 0.045 + n1 * 4.0 + n2 * 1.5)))
    paint(m, vein * 0.65, vein_col, height=-0.12)
    grout = (((x % 64.0) < 1.2) | ((y % 64.0) < 1.2)).astype(np.float32)
    paint(m, grout * 0.85, (110, 104, 96), height=-0.45, smooth=0.25)
    return m


def make_beverly_wall():
    m = Mat(SURF, (218, 206, 180), smooth=0.34, f0=14, porosity=14)
    x, y = grid_xy(SURF)
    m.color *= (1.0 + fbm(SURF, 520, 6) * 0.025)[..., None]
    frame = (
        sstep(10.0, 12.0, x) * (1.0 - sstep(116.0, 118.0, x))
        * sstep(10.0, 12.0, y) * (1.0 - sstep(116.0, 118.0, y))
        * (1.0 - sstep(14.0, 16.0, x) * (1.0 - sstep(112.0, 114.0, x))
           * sstep(14.0, 16.0, y) * (1.0 - sstep(112.0, 114.0, y)))
    )
    paint(m, frame, (206, 172, 86), height=0.85, smooth=0.74, f0=220)
    return m


def make_beverly_mirror():
    m = Mat(SURF, (164, 174, 178), smooth=0.90, f0=235, porosity=0)
    x, y = grid_xy(SURF)
    tarnish = sstep(0.25, 0.65, fbm(SURF, 530, 5)) * 0.35
    paint(m, tarnish, (108, 110, 102), smooth=0.45, f0=120)
    border = ((x < 8) | (x >= 120) | (y < 8) | (y >= 120)).astype(np.float32)
    paint(m, border, (148, 120, 58), height=0.9, smooth=0.65, f0=210)
    return m


def make_carpet(base_col, accent_col, border_col, seed, style="scarlet"):
    m = Mat(SURF, base_col, smooth=0.06, f0=8, porosity=210)
    x, y = grid_xy(SURF)
    pile = vnoise(SURF, seed, 128) * 0.06 + vnoise(SURF, seed + 1, 64) * 0.04
    m.color *= (1.0 + pile)[..., None]
    m.height += pile * 0.6
    if style == "scarlet":
        # Classic Art Deco repeating gold diamond trellis
        d1 = np.abs(((x + y) % 32.0) - 16.0)
        d2 = np.abs(((x - y) % 32.0) - 16.0)
        trellis = (1.0 - sstep(0.8, 1.8, np.minimum(d1, d2)))
        dot = 1.0 - sstep(1.8, 3.0, np.hypot((x % 32.0) - 16.0, (y % 32.0) - 16.0))
        paint(m, trellis * 0.7, accent_col, height=0.2)
        paint(m, dot * 0.8, border_col, height=0.25)
    elif style == "border":
        band = (sstep(10.0, 12.0, x) * (1.0 - sstep(22.0, 24.0, x))
                + sstep(104.0, 106.0, x) * (1.0 - sstep(116.0, 118.0, x)))
        paint(m, np.clip(band, 0.0, 1.0), accent_col, height=0.25)
    elif style == "sage":
        # Sage green floral hotel lobby carpet (from Main Hall photo)
        cx = (x % 32.0) - 16.0
        cy = (y % 32.0) - 16.0
        petal = 1.0 - sstep(2.5, 4.2, np.hypot(cx, cy))
        ring = (1.0 - sstep(0.9, 1.9, np.abs(np.hypot(cx, cy) - 9.0)))
        paint(m, ring * 0.75, accent_col, height=0.2)
        paint(m, petal * 0.85, border_col, height=0.25)
    return m


def make_walnut_floor():
    m = Mat(SURF, (64, 34, 21), smooth=0.68, f0=18, porosity=8)
    x, y = grid_xy(SURF)
    plank = (y // 16).astype(int)
    shift = (plank % 2) * 64
    grain = vnoise(SURF, 540, 128, 32) * 0.07 + vnoise(SURF, 541, 64, 16) * 0.04
    m.color *= (1.0 + grain + ((plank % 3) - 1) * 0.03)[..., None]
    m.height += grain * 1.1
    seam_y = ((y % 16.0) < 1.1).astype(np.float32)
    seam_x = (((x + shift) % 64.0) < 1.1).astype(np.float32)
    paint(m, np.maximum(seam_y, seam_x), (32, 16, 10), height=-0.6, smooth=0.25)
    return m


def make_beverly_dancefloor():
    m = Mat(SURF, (132, 84, 42), smooth=0.72, f0=20, porosity=6)
    x, y = grid_xy(SURF)
    cx, cy = x - 64.0, y - 64.0
    ang = np.arctan2(cy, cx)
    rays = 0.5 + 0.5 * np.sin(ang * 12.0)
    ring = (1.0 - sstep(0.8, 1.8, np.abs(np.hypot(cx, cy) - 44.0)))
    paint(m, rays * 0.25, (168, 114, 58), height=0.15)
    paint(m, ring, (206, 168, 78), height=0.45, smooth=0.78, f0=210)
    return m


def make_ceiling_ochre():
    m = Mat(SURF, (194, 148, 86), smooth=0.18, f0=10, porosity=28)
    x, y = grid_xy(SURF)
    m.color *= (1.0 + fbm(SURF, 550, 6) * 0.03)[..., None]
    border = ((x < 4) | (x >= 124) | (y < 4) | (y >= 124)).astype(np.float32)
    paint(m, border, (148, 104, 52), height=-0.4)
    return m


def make_beam_painted():
    m = Mat(SURF, (62, 30, 18), smooth=0.44, f0=14, porosity=12)
    x, y = grid_xy(SURF)
    gold_line = (sstep(14.0, 16.0, y) * (1.0 - sstep(22.0, 24.0, y))
                 + sstep(104.0, 106.0, y) * (1.0 - sstep(112.0, 114.0, y)))
    diamond = (1.0 - sstep(1.2, 2.2, np.abs(((x % 32.0) - 16.0)) + np.abs(y - 64.0) - 16.0))
    paint(m, np.clip(gold_line + diamond * 0.85, 0.0, 1.0), (206, 168, 76), height=0.6, smooth=0.72, f0=220)
    return m


def make_beverly_ceiling_gold():
    m = Mat(SURF, (186, 146, 62), smooth=0.66, f0=215, porosity=6)
    x, y = grid_xy(SURF)
    coffer = ((x % 32.0) < 2.0) | ((y % 32.0) < 2.0)
    paint(m, coffer.astype(np.float32), (126, 92, 34), height=-0.7, smooth=0.42)
    return m


def make_boiler_brick(variant=0):
    m = Mat(SURF, (112, 54, 42), smooth=0.12, f0=10, porosity=90)
    x, y = grid_xy(SURF)
    row = (y // 16).astype(int)
    shift = (row % 2) * 16
    mortar = ((y % 16.0) < 2.2) | (((x + shift) % 32.0) < 2.2)
    brick_var = vnoise(SURF, 600, 8, 8) * 0.09 + fbm(SURF, 601, 8) * 0.08
    m.color *= (1.0 + brick_var)[..., None]
    m.height += brick_var * 2.5
    paint(m, mortar.astype(np.float32), (76, 70, 64), height=-1.2, smooth=0.08, porosity=130)
    if variant > 0:
        apply_dirty_variant(m, variant, 610 + variant * 13)
    return m


def make_boiler_concrete(variant=0):
    m = Mat(SURF, (86, 84, 80), smooth=0.14, f0=10, porosity=110)
    m.color *= (1.0 + fbm(SURF, 650, 6) * 0.09)[..., None]
    m.height += fbm(SURF, 651, 8) * 1.4
    if variant > 0:
        apply_dirty_variant(m, variant, 660 + variant * 13)
    return m


def apply_dirty_variant(m, variant, seed):
    """Standard 1..9 wear/grime variants (風格規範.md) for Boiler Room surfaces."""
    x, y = grid_xy(SURF)
    mask_in = inside_mask(SURF)
    n = fbm(SURF, seed, 5)
    if variant == 1:  # water stain
        w = sstep(0.05, 0.35, n) * mask_in
        tint(m, w, (0.68, 0.66, 0.62))
        paint(m, w, smooth=0.42, porosity=40)
    elif variant == 2:  # short drip
        drip = sstep(0.25, 0.65, vnoise(SURF, seed, 24, 4)) * (1.0 - sstep(40.0, 96.0, y)) * mask_in
        tint(m, drip, (0.58, 0.54, 0.48))
    elif variant == 3:  # long streak
        streak = sstep(0.3, 0.7, vnoise(SURF, seed, 32, 2)) * mask_in
        tint(m, streak, (0.52, 0.48, 0.42))
    elif variant == 4:  # smudge
        sm = sstep(0.18, 0.5, n) * mask_in
        tint(m, sm, (0.55, 0.50, 0.45))
    elif variant == 5:  # patch
        p = ((x > 34) & (x < 92) & (y > 38) & (y < 90)).astype(np.float32) * mask_in
        paint(m, p, (94, 88, 80), height=0.5, smooth=0.18)
    elif variant == 6:  # blister / rust bubble
        b = sstep(0.32, 0.6, n) * mask_in
        paint(m, b, (92, 62, 46), height=0.8)
    elif variant == 7:  # pit / spall
        pit = sstep(0.35, 0.65, n) * mask_in
        paint(m, pit, (48, 44, 42), height=-1.4)
    elif variant == 8:  # mold / soot
        mold = sstep(0.2, 0.55, n) * mask_in
        paint(m, mold, (42, 46, 38), smooth=0.05)
    elif variant == 9:  # oil/soot spots
        spots = sstep(0.42, 0.72, vnoise(SURF, seed, 16, 16)) * mask_in
        paint(m, spots, (32, 28, 26), smooth=0.55)


def make_boiler_riveted_plate():
    m = Mat(SURF, (68, 72, 76), smooth=0.46, f0=220, porosity=4)
    x, y = grid_xy(SURF)
    m.color *= (1.0 + fbm(SURF, 700, 6) * 0.08)[..., None]
    seam = ((x < 3) | (x >= 125) | (y < 3) | (y >= 125)).astype(np.float32)
    paint(m, seam, (42, 44, 48), height=-0.8)
    for rx in range(10, 128, 22):
        for ry in (10, 118):
            rivet = 1.0 - sstep(2.0, 3.2, np.hypot(x - rx, y - ry))
            paint(m, rivet, (102, 106, 110), height=0.9, smooth=0.6)
    return m


def make_boiler_green_walkway():
    m = Mat(SURF, (52, 88, 66), smooth=0.44, f0=160, porosity=12)
    x, y = grid_xy(SURF)
    # Diamond-plate raised lugs + worn metal edges
    dx = ((x % 16.0) - 8.0)
    dy = ((y % 16.0) - 8.0)
    lug = 1.0 - sstep(1.8, 3.0, np.abs(dx) * 0.5 + np.abs(dy))
    paint(m, lug, (72, 112, 86), height=0.65, smooth=0.55)
    wear = sstep(0.25, 0.6, fbm(SURF, 710, 6)) * 0.45
    paint(m, wear, (88, 92, 88), smooth=0.62, f0=210)
    return m


def make_boiler_ceiling_slab():
    m = Mat(SURF, (72, 72, 70), smooth=0.14, f0=10, porosity=100)
    x, y = grid_xy(SURF)
    m.color *= (1.0 + fbm(SURF, 720, 6) * 0.08)[..., None]
    joint = ((x % 64.0) < 2.0) | ((y % 64.0) < 2.0)
    paint(m, joint.astype(np.float32), (48, 48, 46), height=-0.7)
    return m


def make_hotel_arched_glass():
    m = Mat(SURF, (238, 226, 198), smooth=0.78, f0=30, porosity=0, glow=0.42)
    x, y = grid_xy(SURF)
    mullion = ((x < 8) | (x >= 120) | (y < 8) | (y >= 120) | (np.abs(x - 64) < 3) | (np.abs(y - 64) < 3)).astype(np.float32)
    paint(m, mullion, (62, 34, 22), height=0.8, smooth=0.45, f0=14, glow=0.0)
    return m


def make_parquet():
    m = Mat(SURF, (112, 68, 36), smooth=0.66, f0=18, porosity=8)
    x, y = grid_xy(SURF)
    cell = (((x // 32).astype(int) + (y // 32).astype(int)) % 2 == 0)
    grain_h = vnoise(SURF, 730, 128, 16) * 0.08
    grain_v = vnoise(SURF, 731, 16, 128) * 0.08
    grain = np.where(cell, grain_h, grain_v)
    m.color *= (1.0 + grain + np.where(cell, 0.04, -0.04))[..., None]
    m.height += grain * 1.2
    seam = ((x % 32.0) < 1.2) | ((y % 32.0) < 1.2)
    paint(m, seam.astype(np.float32), (56, 32, 16), height=-0.55, smooth=0.25)
    return m


def make_coffer():
    m = Mat(SURF, (92, 48, 26), smooth=0.48, f0=18, porosity=10)
    x, y = grid_xy(SURF)
    outer = ((x < 10) | (x >= 118) | (y < 10) | (y >= 118)).astype(np.float32)
    paint(m, outer, (64, 30, 18), height=0.9, smooth=0.52)
    trim = ((x >= 12) & (x < 116) & (y >= 12) & (y < 116)
            & ((x < 18) | (x >= 110) | (y < 18) | (y >= 110))).astype(np.float32)
    paint(m, trim, (198, 162, 74), height=1.1, smooth=0.74, f0=225)
    inner = ((x >= 22) & (x < 106) & (y >= 22) & (y < 106)).astype(np.float32)
    paint(m, inner, (152, 110, 56), height=-0.7, smooth=0.35)
    return m


def make_beverly_skylight():
    m = Mat(SURF, (238, 218, 168), smooth=0.80, f0=36, porosity=0, glow=0.78)
    x, y = grid_xy(SURF)
    amber = sstep(0.0, 0.5, np.sin(x * 0.09) * np.cos(y * 0.09)) * 0.55
    paint(m, amber, (242, 178, 84), smooth=0.82, glow=0.84)
    lead = ((x < 6) | (x >= 122) | (y < 6) | (y >= 122)
            | (np.abs(x - 64) < 2.2) | (np.abs(y - 64) < 2.2)
            | (np.abs((x + y) - 128) < 2.0) | (np.abs((x - y)) < 2.0)).astype(np.float32)
    paint(m, lead, (48, 36, 28), height=0.7, smooth=0.50, f0=180, glow=0.0)
    return m


def make_boiler_moth_nest():
    m = Mat(SURF, (124, 96, 54), smooth=0.14, f0=10, porosity=175)
    x, y = grid_xy(SURF)
    n1 = fbm(SURF, 742, 6)
    m.color *= (1.0 + n1 * 0.22)[..., None]
    m.height += n1 * 3.0
    web = sstep(0.12, 0.45, np.abs(np.sin(x * 0.22 + n1 * 4.0) * np.cos(y * 0.22 - n1 * 3.0)))
    paint(m, web * 0.65, (182, 154, 102), height=0.8, smooth=0.22, porosity=140)
    spots = sstep(0.45, 0.72, vnoise(SURF, 745, 16, 16))
    paint(m, spots, (68, 48, 28), height=-0.9, smooth=0.45)
    return m


def make_door_tex(wood=True, top=False):
    m = Mat(SURF, (74, 38, 24) if wood else (82, 86, 90), smooth=0.48 if wood else 0.44, f0=14 if wood else 220, porosity=10)
    x, y = grid_xy(SURF)
    if wood:
        m.color *= (1.0 + vnoise(SURF, 750, 16, 128) * 0.06)[..., None]
        panel = sstep(18, 20, x) * (1 - sstep(108, 110, x)) * sstep(16, 18, y) * (1 - sstep(110, 112, y))
        paint(m, panel, (58, 28, 18), height=-0.5)
        if top:
            # Brass room-number plaque
            plaque = ((x >= 44) & (x < 84) & (y >= 34) & (y < 54)).astype(np.float32)
            paint(m, plaque, (204, 166, 72), height=0.8, smooth=0.76, f0=225)
        else:
            knob = 1.0 - sstep(4.5, 6.0, np.hypot(x - 104, y - 16))
            paint(m, knob, (212, 174, 78), height=1.2, smooth=0.80, f0=230)
    else:
        m.color *= (1.0 + fbm(SURF, 755, 6) * 0.07)[..., None]
        frame = ((x < 10) | (x >= 118) | (y < 10) | (y >= 118)).astype(np.float32)
        paint(m, frame, (58, 60, 64), height=0.7)
        if top:
            window = ((x >= 46) & (x < 82) & (y >= 26) & (y < 68)).astype(np.float32)
            paint(m, window, (148, 162, 168), height=-0.4, smooth=0.85, f0=40)
        else:
            bar = ((x >= 20) & (x < 108) & (y >= 10) & (y < 24)).astype(np.float32)
            paint(m, bar, (146, 150, 154), height=1.0, smooth=0.72)
    return m


def make_exit_tex(kind, top=False):
    if kind == "stairs":
        m = make_door_tex(wood=True, top=top)
        x, y = grid_xy(SURF)
        if top:
            sign = ((x >= 38) & (x < 90) & (y >= 28) & (y < 64)).astype(np.float32)
            paint(m, sign, (206, 168, 72), height=0.9, smooth=0.75, f0=225)
            # Draw bold dark "4" on the brass plaque
            img = Image.fromarray(np.clip(m.color, 0, 255).astype("uint8"), "RGB")
            d = ImageDraw.Draw(img)
            d.line([(68, 36), (52, 50), (74, 50)], fill=(48, 22, 14), width=4)
            d.line([(68, 36), (68, 58)], fill=(48, 22, 14), width=4)
            m.color = np.asarray(img, dtype=np.float32)
        return m
    # Vintage brass grille elevator
    m = Mat(SURF, (56, 46, 36), smooth=0.48, f0=180, porosity=6)
    x, y = grid_xy(SURF)
    brass = ((x < 12) | (x >= 116) | (y < 10) | (y >= 118) | (np.abs((x % 22.0) - 11.0) < 2.2)
             | (np.abs((x + y) % 28.0 - 14.0) < 1.8) | (np.abs((x - y) % 28.0 - 14.0) < 1.8)).astype(np.float32)
    paint(m, brass, (196, 158, 68), height=0.9, smooth=0.78, f0=225)
    if top:
        dial = (1.0 - sstep(16.0, 18.0, np.hypot(x - 64.0, y - 34.0)))
        paint(m, dial, (238, 226, 186), height=1.1, smooth=0.7, glow=0.55)
        img = Image.fromarray(np.clip(m.color, 0, 255).astype("uint8"), "RGB")
        d = ImageDraw.Draw(img)
        d.arc([55, 24, 73, 35], 220, 90, fill=(40, 24, 14), width=3)
        d.arc([55, 33, 73, 44], 270, 140, fill=(40, 24, 14), width=3)
        m.color = np.asarray(img, dtype=np.float32)
    return m


# ---------------------------------------------------------------------------- Prop Textures (64x64)

def make_prop_metal(color, smooth=0.65, f0=225, rust=False, seed=800):
    m = Mat(PROP, color, smooth=smooth, f0=f0, porosity=4)
    m.color *= (1.0 + fbm(PROP, seed, 5) * 0.08)[..., None]
    if rust:
        r = sstep(0.15, 0.55, fbm(PROP, seed + 5, 6))
        paint(m, r * 0.65, (132, 68, 36), height=0.4, smooth=0.18, f0=40)
    return m


def make_lagged_pipe():
    m = Mat(PROP, (212, 202, 180), smooth=0.18, f0=10, porosity=45)
    x, y = grid_xy(PROP)
    wrap = np.abs(np.sin((y / 8.0) * math.pi)) * 0.06
    m.color *= (1.0 - wrap)[..., None]
    m.height -= wrap * 6.0
    band = ((y < 4) | (y >= 60) | ((y >= 30) & (y < 34))).astype(np.float32)
    paint(m, band, (84, 86, 90), height=0.7, smooth=0.55, f0=210)
    return m


def make_prop_wood(color, smooth=0.52, seed=820):
    m = Mat(PROP, color, smooth=smooth, f0=14, porosity=10)
    m.color *= (1.0 + vnoise(PROP, seed, 8, 64) * 0.08)[..., None]
    return m


def make_prop_velvet(color, seed=830):
    m = Mat(PROP, color, smooth=0.08, f0=8, porosity=190)
    x, y = grid_xy(PROP)
    tuft = 1.0 - sstep(2.0, 4.0, np.hypot((x % 16.0) - 8.0, (y % 16.0) - 8.0))
    paint(m, tuft * 0.4, (color[0] * 0.65, color[1] * 0.65, color[2] * 0.65), height=-0.6)
    return m


def make_mahjong_top():
    m = Mat(PROP, (34, 96, 56), smooth=0.14, f0=10, porosity=150)
    x, y = grid_xy(PROP)
    border = ((x < 5) | (x >= 59) | (y < 5) | (y >= 59)).astype(np.float32)
    paint(m, border, (72, 36, 22), height=0.6, smooth=0.52)
    # Scattered ivory mahjong tiles in center
    for tx, ty in ((18, 16), (24, 16), (30, 16), (36, 16), (16, 44), (22, 44), (28, 44), (44, 24), (44, 30)):
        tile = ((x >= tx) & (x < tx + 4) & (y >= ty) & (y < ty + 5)).astype(np.float32)
        paint(m, tile, (238, 232, 212), height=0.5, smooth=0.72)
    return m


def make_clock_face():
    m = Mat(PROP, (242, 234, 208), smooth=0.72, f0=22, porosity=0, glow=0.45)
    x, y = grid_xy(PROP)
    rim = (1.0 - sstep(24.0, 26.0, np.hypot(x - 32.0, y - 32.0))) * sstep(21.0, 23.0, np.hypot(x - 32.0, y - 32.0))
    paint(m, rim, (186, 148, 62), height=0.6, glow=0.0)
    hands = (((np.abs(x - 32) < 1.5) & (y >= 16) & (y <= 33)) | ((np.abs(y - 32) < 1.5) & (x >= 32) & (x <= 46))).astype(np.float32)
    paint(m, hands, (28, 22, 18), glow=0.0)
    return m


def make_portrait_tex():
    m = Mat(PROP, (46, 36, 32), smooth=0.28, f0=12, porosity=20)
    x, y = grid_xy(PROP)
    frame = ((x < 7) | (x >= 57) | (y < 7) | (y >= 57)).astype(np.float32)
    paint(m, frame, (196, 158, 66), height=0.9, smooth=0.76, f0=225)
    head = 1.0 - sstep(9.0, 11.0, np.hypot(x - 32.0, y - 24.0))
    torso = (1.0 - sstep(14.0, 16.0, np.abs(x - 32.0))) * sstep(32.0, 35.0, y) * (1.0 - sstep(56.0, 58.0, y))
    paint(m, torso, (28, 24, 24))
    paint(m, head, (188, 166, 144))
    eyes = (1.0 - sstep(1.2, 2.0, np.hypot(x - 28.5, y - 22.5))) + (1.0 - sstep(1.2, 2.0, np.hypot(x - 35.5, y - 22.5)))
    paint(m, np.clip(eyes, 0.0, 1.0), (22, 18, 18), glow=0.18)
    return m


def make_furnace_front():
    m = Mat(PROP, (48, 50, 54), smooth=0.40, f0=200, porosity=8)
    x, y = grid_xy(PROP)
    grate = ((x >= 16) & (x < 48) & (y >= 26) & (y < 52)).astype(np.float32)
    bars = ((x % 8.0) < 2.5).astype(np.float32)
    coals = grate * (1.0 - bars)
    paint(m, coals, (255, 136, 34), height=-0.6, glow=0.92)
    paint(m, grate * bars, (30, 30, 34), height=0.5, glow=0.0)
    return m


def make_boiler_tank_front():
    m = Mat(PROP, (76, 98, 112), smooth=0.44, f0=210, porosity=6)
    x, y = grid_xy(PROP)
    m.color *= (1.0 + fbm(PROP, 840, 5) * 0.08)[..., None]
    gauge = 1.0 - sstep(9.0, 11.0, np.hypot(x - 32.0, y - 24.0))
    paint(m, gauge, (232, 226, 208), height=0.6, smooth=0.7)
    rim = (1.0 - sstep(11.0, 12.5, np.hypot(x - 32.0, y - 24.0))) * sstep(9.0, 10.5, np.hypot(x - 32.0, y - 24.0))
    paint(m, rim, (196, 158, 66), height=0.8, f0=225)
    return m


def make_leaky_pipe_tex():
    m = make_prop_metal((142, 72, 40), smooth=0.34, f0=140, rust=True, seed=845)
    x, y = grid_xy(PROP)
    leak = sstep(0.15, 0.5, fbm(PROP, 846, 6)) * ((x > 16) & (x < 48)).astype(np.float32)
    paint(m, leak * 0.75, (198, 178, 114), smooth=0.82, f0=24)
    return m


def make_bookcase_front():
    m = Mat(PROP, (68, 34, 20), smooth=0.50, f0=14, porosity=12)
    x, y = grid_xy(PROP)
    for row_top in (6, 24, 42):
        shelf = ((x >= 4) & (x < 60) & (y >= row_top) & (y < row_top + 14)).astype(np.float32)
        paint(m, shelf, (24, 14, 10), height=-1.0, smooth=0.18)
        for bx in range(5, 58, 4):
            h = 10 + ((bx * 7 + row_top) % 4)
            col_choices = ((124, 34, 30), (36, 78, 48), (44, 58, 104), (118, 88, 40), (78, 42, 26))
            col = col_choices[(bx + row_top) % len(col_choices)]
            book = ((x >= bx) & (x < bx + 3) & (y >= row_top + 14 - h) & (y < row_top + 14)).astype(np.float32)
            paint(m, book, col, height=0.5, smooth=0.40)
            spine = ((x >= bx) & (x < bx + 3) & (np.abs(y - (row_top + 14 - h + 3)) < 1.0)).astype(np.float32)
            paint(m, spine, (198, 166, 74), height=0.65, smooth=0.72, f0=210)
    return m


def make_linen_white():
    m = Mat(PROP, (236, 232, 224), smooth=0.14, f0=10, porosity=140)
    x, y = grid_xy(PROP)
    m.color *= (1.0 + vnoise(PROP, 860, 32, 32) * 0.04)[..., None]
    trim = ((y >= 54) & (y < 59)).astype(np.float32)
    paint(m, trim, (198, 166, 86), height=0.2, smooth=0.45)
    return m


def make_palm_leaf():
    m = Mat(PROP, (48, 106, 52), smooth=0.38, f0=18, porosity=35)
    x, y = grid_xy(PROP)
    vein = (1.0 - sstep(0.8, 2.0, np.abs((y % 12.0) - 6.0))) * 0.55
    paint(m, vein, (74, 134, 68), height=0.35, smooth=0.44)
    return m


def make_leather_tex():
    m = Mat(PROP, (104, 62, 34), smooth=0.38, f0=14, porosity=20)
    x, y = grid_xy(PROP)
    m.color *= (1.0 + fbm(PROP, 870, 6) * 0.08)[..., None]
    strap = ((np.abs(x - 16) < 2.2) | (np.abs(x - 48) < 2.2)).astype(np.float32)
    paint(m, strap, (58, 34, 18), height=0.6, smooth=0.42)
    brass = (((np.abs(x - 16) < 2.4) | (np.abs(x - 48) < 2.4)) & (np.abs(y - 32) < 2.8)).astype(np.float32)
    paint(m, brass, (198, 162, 68), height=1.0, smooth=0.78, f0=225)
    return m


def make_green_shade():
    m = Mat(PROP, (34, 144, 72), smooth=0.76, f0=28, porosity=0, glow=0.72)
    x, y = grid_xy(PROP)
    rim = ((y < 6) | (y >= 58)).astype(np.float32)
    paint(m, rim, (186, 152, 64), height=0.4, smooth=0.75, f0=220, glow=0.0)
    return m


def make_map_top():
    m = Mat(PROP, (218, 202, 166), smooth=0.22, f0=10, porosity=45)
    x, y = grid_xy(PROP)
    grid = (((x % 12.0) < 1.0) | ((y % 12.0) < 1.0)).astype(np.float32)
    paint(m, grid * 0.55, (144, 122, 92), height=-0.1)
    ink = (((x >= 18) & (x < 46) & ((np.abs(y - 22) < 1.2) | (np.abs(y - 42) < 1.2)))
           | ((y >= 16) & (y < 48) & (np.abs(x - 32) < 1.2))).astype(np.float32)
    paint(m, ink, (124, 34, 28), height=0.1)
    return m


def make_safe_front():
    m = Mat(PROP, (54, 58, 62), smooth=0.52, f0=220, porosity=4)
    x, y = grid_xy(PROP)
    frame = ((x < 7) | (x >= 57) | (y < 7) | (y >= 57)).astype(np.float32)
    paint(m, frame, (36, 38, 42), height=0.6)
    dial = 1.0 - sstep(6.0, 7.5, np.hypot(x - 32.0, y - 30.0))
    paint(m, dial, (204, 166, 70), height=1.1, smooth=0.80, f0=230)
    return m


def make_locker_front():
    m = Mat(PROP, (84, 90, 96), smooth=0.44, f0=205, porosity=6)
    x, y = grid_xy(PROP)
    louver = ((x >= 16) & (x < 48) & (y >= 10) & (y < 22) & ((y % 4.0) < 1.8)).astype(np.float32)
    paint(m, louver, (34, 38, 42), height=-0.7)
    handle = ((x >= 44) & (x < 49) & (y >= 28) & (y < 38)).astype(np.float32)
    paint(m, handle, (176, 178, 182), height=0.8, smooth=0.65)
    return m


def write_facing_model(name, elements, textures):
    tex = {"particle": next(iter(textures.values()))}
    tex.update(textures)
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": tex,
        "elements": elements,
    })
    write_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "facing=north": {"model": NS + name},
            "facing=east": {"model": NS + name, "y": 90},
            "facing=south": {"model": NS + name, "y": 180},
            "facing=west": {"model": NS + name, "y": 270},
        }
    })
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_big(name, width, depth, boxes, textures):
    """Multi-cell furniture (Level5BigBlock): one model per cell, part = (y * depth + z) * width + x, front at -Z for
    facing=north, plus a whole-piece item model. boxes: x0, y0, z0, x1, y1, z1, texture key over the whole footprint."""
    tex = {"particle": NS + next(iter(textures.values()))}
    tex.update({k: NS + v for k, v in textures.items()})
    height = int(max(b[4] for b in boxes) + 15) // 16
    count = width * depth * height
    write_json(MODELS / "big_empty.json", {"textures": {"particle": NS + "hotel_mahogany"}, "elements": []})
    variants = {}
    for part in range(6):
        model = "big_empty"
        if part < count:
            model = f"{name}_{part}"
            ox, oz, oy = part % width * 16, part // width % depth * 16, part // (width * depth) * 16
            write_json(MODELS / f"{model}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [
                box_el(max(x0 - ox, 0), max(y0 - oy, 0), max(z0 - oz, 0), min(x1 - ox, 16), min(y1 - oy, 16), min(z1 - oz, 16), "#" + t)
                for x0, y0, z0, x1, y1, z1, t in boxes
                if x0 < ox + 16 and x1 > ox and y0 < oy + 16 and y1 > oy and z0 < oz + 16 and z1 > oz]})
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variants[f"facing={facing},part={part}"] = {"model": NS + model, **({"y": y} if y else {})}
    write_json(BLOCKSTATES / f"{name}.json", {"variants": variants})
    # Centred on the block for the item: model coordinates may run from -16 to 32.
    dx, dy, dz = width * 8 - 8, max(height * 8 - 8, 0), depth * 8 - 8
    scale = round(0.8 / max(width, depth, height, 1.4), 3)
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": tex,
        "elements": [box_el(x0 - dx, y0 - dy, z0 - dz, x1 - dx, y1 - dy, z1 - dz, "#" + t) for x0, y0, z0, x1, y1, z1, t in boxes],
        "display": {
            "gui": {"rotation": [30, 225, 0], "scale": [scale] * 3},
            "ground": {"translation": [0, 3, 0], "scale": [scale * 0.55] * 3},
            "fixed": {"scale": [scale * 1.1] * 3},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [scale * 0.67] * 3},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [scale * 0.74] * 3},
        },
    })
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})
    # Only part 0 drops, or breaking one piece would drop once per cell. The drops tool keeps this condition.
    loot = LOOT / f"{name}.json"
    table = json.loads(loot.read_text(encoding="utf-8")) if loot.exists() else {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}],
        "random_sequence": f"noclip_backrooms:blocks/{name}"}
    first = {"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}", "properties": {"part": "0"}}
    for pool in table["pools"]:
        if first not in pool.setdefault("conditions", []):
            pool["conditions"].append(first)
    write_json(loot, table)


def write_big_furniture():
    boxes = [  # x0, y0, z0, x1, y1, z1 over the whole 32 x 48 footprint
        (2, 3, 2, 30, 6, 46, "frame"),
        (2, 6, 2, 30, 9, 46, "velvet"),
        (4, 9, 35, 15, 11.5, 43, "pillow"),
        (17, 9, 35, 28, 11.5, 43, "pillow"),
        (1, 0, 46, 3, 19, 48, "brass"),  # headboard posts, rails and spindles
        (29, 0, 46, 31, 19, 48, "brass"),
        (3, 16.5, 46.4, 29, 18, 47.6, "brass"),
        (3, 10, 46.4, 29, 11, 47.6, "brass"),
        *[(x, 11, 46.6, x + 1, 16.5, 47.4, "brass") for x in (7, 12, 19, 24)],
        (1, 0, 0, 3, 13, 2, "brass"),  # footboard
        (29, 0, 0, 31, 13, 2, "brass"),
        (3, 10.5, 0.4, 29, 12, 1.6, "brass"),
        (3, 5, 0.4, 29, 6, 1.6, "brass"),
        *[(x, 6, 0.6, x + 1, 10.5, 1.4, "brass") for x in (7, 12, 19, 24)],
    ]
    write_big("hotel_brass_bed", 2, 3, boxes, {"velvet": "hotel_velvet_crimson", "pillow": "beverly_wall",
                                              "brass": "hotel_brass", "frame": "hotel_mahogany"})

    wood, brass = "hotel_mahogany", "hotel_brass"
    write_big("hotel_chesterfield", 3, 1, [
        (1, 2, 2, 47, 7.5, 14, "velvet"), (1, 7.5, 11, 47, 15, 14.5, "velvet"),
        (0, 2, 2, 5, 11.5, 14.5, "velvet"), (43, 2, 2, 48, 11.5, 14.5, "velvet"),
        (5.2, 7.5, 3, 17.6, 9, 11, "velvet"), (17.9, 7.5, 3, 30.1, 9, 11, "velvet"), (30.4, 7.5, 3, 42.8, 9, 11, "velvet"),
        *[(x, 0, z, x + 2, 2, z + 2, "wood") for x in (1, 23, 45) for z in (2.5, 12)],
    ], {"velvet": "hotel_velvet_crimson", "wood": wood})

    write_big("hotel_wardrobe", 2, 1, [
        (1, 2, 2, 31, 29, 15, "wood"), (0.5, 29, 1.5, 31.5, 32, 15.5, "wood"),
        (2, 3.5, 1.4, 15.3, 27.5, 2, "wood"), (16.7, 3.5, 1.4, 30, 27.5, 2, "wood"),
        (13.5, 13, 0.8, 14.5, 18, 1.4, "brass"), (17.5, 13, 0.8, 18.5, 18, 1.4, "brass"),
        *[(x, 0, z, x + 2, 2, z + 2, "wood") for x in (1, 29) for z in (2, 13)],
    ], {"wood": wood, "brass": brass})

    write_big("hotel_front_desk", 3, 1, [
        (0, 0, 3, 48, 13, 15, "wood"), (0, 13, 1, 48, 15, 15.5, "wood"), (0, 1.5, 1.4, 48, 2.5, 2.2, "brass"),
        *[(x, 3, 2.2, x + 11, 11.5, 3, "wood") for x in (3, 18.5, 34)],
    ], {"wood": wood, "brass": brass})

    write_big("hotel_luggage_cart", 1, 2, [
        *[(x, 0, z, x + 2.5, 3, z + 2.5, "iron") for x in (1.5, 12) for z in (2, 27.5)],
        (1.2, 3, 1.2, 14.8, 5, 30.8, "carpet"),
        *[(x, 5, z, x + 1.2, 29, z + 1.2, "brass") for x in (1.5, 13.3) for z in (1.5, 29.3)],
        (1.5, 29, 1.5, 2.7, 30.5, 30.5, "brass"), (13.3, 29, 1.5, 14.5, 30.5, 30.5, "brass"),
        (2.7, 30.5, 15, 13.3, 31.5, 17, "brass"),
        (2.5, 5, 3, 13.5, 12, 17, "wood"), (3.5, 12, 4, 12.5, 17, 15, "leather"), (3, 5, 19, 13, 14, 28, "leather"),
    ], {"iron": "boiler_iron", "carpet": "hotel_carpet_scarlet", "brass": brass, "wood": wood, "leather": "hotel_leather"})

    write_big("hotel_grandfather_clock", 1, 1, [
        (2.5, 0, 3.5, 13.5, 5, 12.5, "wood"), (3.5, 5, 4.5, 12.5, 21, 11.5, "wood"), (2.5, 21, 3.5, 13.5, 30, 12.5, "wood"),
        (3.5, 30, 4, 12.5, 32, 12, "brass"), (4.5, 22, 3, 11.5, 29, 3.6, "face"), (6, 7, 3.9, 10, 19, 4.5, "brass"),
    ], {"wood": wood, "face": "hotel_clock_face", "brass": brass})

    write_big("hotel_potted_palm", 1, 1, [
        (4.5, 0, 4.5, 11.5, 8, 11.5, "brass"), (3.8, 7, 3.8, 12.2, 9, 12.2, "brass"), (7.2, 9, 7.2, 8.8, 27, 8.8, "wood"),
        (0.5, 25, 6.2, 15.5, 27.5, 9.8, "leaf"), (6.2, 25, 0.5, 9.8, 27.5, 15.5, "leaf"),
        (2.5, 28, 7, 13.5, 30, 9, "leaf"), (7, 28, 2.5, 9, 30, 13.5, "leaf"), (4.5, 30, 4.5, 11.5, 32, 11.5, "leaf"),
    ], {"brass": brass, "wood": wood, "leaf": "hotel_palm_leaf"})

    write_big("hotel_dining_table", 2, 2, [
        (11, 0, 11, 21, 1.5, 21, "wood"), (14.5, 1.5, 14.5, 17.5, 11.2, 17.5, "wood"), (2, 11.2, 2, 30, 13.2, 30, "linen"),
        (2.5, 7.5, 2.5, 29.5, 11.2, 3, "linen"), (2.5, 7.5, 29, 29.5, 11.2, 29.5, "linen"),
        (2.5, 7.5, 3, 3, 11.2, 29, "linen"), (29, 7.5, 3, 29.5, 11.2, 29, "linen"),
    ], {"wood": wood, "linen": "hotel_linen_white"})

    write_big("hotel_map_table", 2, 1, [
        (1, 0, 2, 3, 12, 14, "wood"), (29, 0, 2, 31, 12, 14, "wood"), (3, 3, 7, 29, 5, 9, "wood"),
        (0, 12, 1, 32, 13.5, 15, "wood"), (1.5, 13.5, 2.5, 30.5, 14, 13.5, "map"),
    ], {"wood": wood, "map": "hotel_map_top"})

    write_big("boiler_toolbench", 2, 1, [
        (0.5, 0, 2, 3, 13, 14, "iron"), (29, 0, 2, 31.5, 13, 14, "iron"), (3, 4, 3, 29, 5, 13, "iron"),
        (0, 13, 1, 32, 15, 15, "wood"),
    ], {"iron": "boiler_iron", "wood": wood})


def write_simple_prop_model(name, elements, textures):
    tex = {"particle": next(iter(textures.values()))}
    tex.update(textures)
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": tex,
        "elements": elements,
    })
    write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": NS + name}}})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def make_item_icons():
    ITEM_TEX_MAIN.mkdir(parents=True, exist_ok=True)
    ITEM_MODELS.mkdir(parents=True, exist_ok=True)

    def save_icon(name, fn):
        img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        fn(d)
        img.save(ITEM_TEX_MAIN / f"{name}.png", optimize=True)
        write_json(ITEM_MODELS / f"{name}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": INS + name},
        })
        write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": INS + name}})

    def key_icon(d, col, hi, tag=True):
        d.ellipse([10, 22, 28, 40], outline=col, width=4)
        d.ellipse([15, 27, 23, 35], outline=hi, width=2)
        d.line([27, 31, 52, 31], fill=col, width=4)
        d.rectangle([42, 32, 46, 40], fill=col)
        d.rectangle([49, 32, 53, 42], fill=col)
        if tag:
            d.polygon([(14, 42), (24, 52), (14, 58), (4, 52)], fill=(140, 32, 28), outline=hi)

    save_icon("hotel_room_key", lambda d: key_icon(d, (206, 168, 72, 255), (244, 214, 122, 255), True))
    save_icon("hotel_master_key", lambda d: key_icon(d, (176, 128, 56, 255), (236, 198, 108, 255), False))
    save_icon("hotel_brass_token", lambda d: (
        d.ellipse([12, 12, 52, 52], fill=(196, 158, 66, 255), outline=(120, 88, 28, 255), width=3),
        d.ellipse([18, 18, 46, 46], outline=(242, 210, 118, 255), width=2),
        d.line([32, 20, 32, 44], fill=(92, 64, 18, 255), width=3),
    ))
    save_icon("hotel_hand_bell", lambda d: (
        d.rectangle([29, 34, 35, 56], fill=(96, 46, 26, 255)),
        d.polygon([(16, 34), (48, 34), (40, 14), (24, 14)], fill=(210, 170, 74, 255), outline=(136, 98, 32, 255)),
        d.ellipse([28, 10, 36, 16], fill=(242, 210, 118, 255)),
    ))
    save_icon("hotel_ear_plugs", lambda d: (
        d.rounded_rectangle([14, 24, 26, 44], radius=5, fill=(238, 228, 206, 255), outline=(172, 160, 140, 255), width=2),
        d.rounded_rectangle([38, 24, 50, 44], radius=5, fill=(238, 228, 206, 255), outline=(172, 160, 140, 255), width=2),
    ))
    save_icon("hotel_smelling_salts", lambda d: (
        d.rectangle([22, 22, 42, 52], fill=(186, 222, 232, 220), outline=(92, 134, 152, 255), width=2),
        d.rectangle([26, 14, 38, 22], fill=(124, 78, 44, 255)),
        d.rectangle([24, 32, 40, 46], fill=(232, 238, 242, 255)),
    ))
    save_icon("boiler_heat_gloves", lambda d: (
        d.rounded_rectangle([12, 18, 30, 50], radius=5, fill=(178, 172, 160, 255), outline=(88, 84, 78, 255), width=2),
        d.rounded_rectangle([34, 18, 52, 50], radius=5, fill=(178, 172, 160, 255), outline=(88, 84, 78, 255), width=2),
        d.rectangle([12, 40, 30, 50], fill=(134, 54, 32, 255)),
        d.rectangle([34, 40, 52, 50], fill=(134, 54, 32, 255)),
    ))
    save_icon("beverly_mahjong_tile", lambda d: (
        d.rounded_rectangle([18, 12, 46, 52], radius=4, fill=(242, 236, 214, 255), outline=(72, 120, 82, 255), width=3),
        d.ellipse([26, 20, 38, 32], outline=(168, 38, 34, 255), width=3),
        d.ellipse([26, 34, 38, 46], outline=(38, 118, 66, 255), width=3),
    ))
    save_icon("hotel_silverware", lambda d: (
        d.line([22, 14, 22, 52], fill=(214, 220, 226, 255), width=3),
        d.line([18, 14, 18, 24], fill=(214, 220, 226, 255), width=2),
        d.line([26, 14, 26, 24], fill=(214, 220, 226, 255), width=2),
        d.line([42, 14, 42, 52], fill=(192, 198, 206, 255), width=3),
        d.ellipse([38, 12, 46, 24], fill=(224, 230, 236, 255)),
    ))


def make_bulb_tex(state="lit", warm=True):
    if state == "broken":
        return Mat(PROP, (44, 44, 48), smooth=0.45, f0=20, porosity=0, glow=0.0)
    if state == "dim":
        col = (196, 146, 72) if warm else (188, 152, 86)
        return Mat(PROP, col, smooth=0.6, f0=20, porosity=0, glow=0.45)
    col = (255, 236, 178) if warm else (255, 224, 150)
    return Mat(PROP, col, smooth=0.7, f0=20, porosity=0, glow=0.96)


# ---------------------------------------------------------------------------- Writers

def save_mat(out_dir, name, m):
    out_dir.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(np.rint(m.color), 0, 255).astype("uint8"), "RGB").save(out_dir / f"{name}.png", optimize=True)
    h = m.height
    around = [np.roll(h, shift, axis) for axis in (0, 1) for shift in (-1, 1)]
    down, up, right, left = around
    nx, ny = -(right - left) * 0.55, -(down - up) * 0.55
    length = np.sqrt(nx * nx + ny * ny + 1.0)
    crevice = np.clip(1.0 - np.maximum(sum(around) / 4.0 - h, 0.0) * 0.35, 0.55, 1.0)
    depth = np.clip(255.0 - (h.max() - h) * 3.5, 225.0, 255.0)
    n_rgba = np.dstack([(nx / length + 1.0) * 127.5, (ny / length + 1.0) * 127.5, crevice * 255.0, depth])
    Image.fromarray(np.clip(np.rint(n_rgba), 0, 255).astype("uint8"), "RGBA").save(out_dir / f"{name}_n.png", optimize=True)
    glow = np.where(m.glow > 0.01, np.minimum(m.glow * 254.0, 254.0), 255.0)
    s_rgba = np.dstack([m.smooth * 255.0, m.f0, m.porosity, glow])
    Image.fromarray(np.clip(np.rint(s_rgba), 0, 255).astype("uint8"), "RGBA").save(out_dir / f"{name}_s.png", optimize=True)


def save_flicker_strip(out_dir, name, warm=True):
    lit = make_bulb_tex("lit", warm)
    dim = make_bulb_tex("dim", warm)
    off = make_bulb_tex("broken", warm)
    frames = [lit, dim, off]
    for suffix, fn in (
        ("", lambda m: np.clip(np.rint(m.color), 0, 255).astype("uint8")),
        ("_n", lambda m: np.full((PROP, PROP, 4), (128, 128, 255, 255), dtype="uint8")),
        ("_s", lambda m: np.clip(np.rint(np.dstack([
            m.smooth * 255.0, m.f0, m.porosity,
            np.where(m.glow > 0.01, np.minimum(m.glow * 254.0, 254.0), 255.0)
        ])), 0, 255).astype("uint8")),
    ):
        strip = np.vstack([fn(f) for f in frames])
        mode = "RGB" if suffix == "" else "RGBA"
        Image.fromarray(strip, mode).save(out_dir / f"{name}{suffix}.png", optimize=True)
    mcmeta = {"animation": {"frametime": 3, "frames": [{"index": 0, "time": 20}, 1, 2, 0, {"index": 2, "time": 9}, 1, 0, 2]}}
    (out_dir / f"{name}.png.mcmeta").write_text(json.dumps(mcmeta, indent=2) + "\n", encoding="utf-8")


def write_json(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def box_el(x0, y0, z0, x1, y1, z1, tex_map):
    if isinstance(tex_map, str):
        faces = {f: {"uv": [0, 0, 16, 16], "texture": tex_map} for f in ("north", "south", "east", "west", "up", "down")}
    else:
        faces = {f: {"uv": [0, 0, 16, 16], "texture": tex_map[f]} for f in tex_map}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def write_cube_block(name, tex_name=None, variants=None, axis_only=False):
    tex = tex_name or name
    if axis_only:
        write_json(MODELS / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + tex}})
        write_json(BLOCKSTATES / f"{name}.json", {
            "variants": {
                "axis=x": {"model": NS + name},
                "axis=z": {"model": NS + name, "y": 90},
            }
        })
    elif variants:
        bs = []
        for idx, (vname, weight) in enumerate(variants):
            write_json(MODELS / f"{vname}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + vname}})
            bs.append({"model": NS + vname, "weight": weight})
        write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": bs}})
    else:
        write_json(MODELS / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + tex}})
        write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": NS + name}}})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_pipe_block(name, radius, uses_prop=False):
    lo, hi = 8 - radius, 8 + radius
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + name, "pipe": NS + name},
        "elements": [
            box_el(lo, 0, lo, hi, 16, hi, "#pipe"),
            box_el(lo - 0.8, 0, lo - 0.8, hi + 0.8, 1.5, hi + 0.8, "#pipe"),
            box_el(lo - 0.8, 14.5, lo - 0.8, hi + 0.8, 16, hi + 0.8, "#pipe"),
        ],
    })
    if uses_prop:
        variants = {}
        for u in (0, 1, 2):
            variants[f"axis=y,uses={u}"] = {"model": NS + name}
            variants[f"axis=z,uses={u}"] = {"model": NS + name, "x": 90}
            variants[f"axis=x,uses={u}"] = {"model": NS + name, "x": 90, "y": 90}
        write_json(BLOCKSTATES / f"{name}.json", {"variants": variants})
    else:
        write_json(BLOCKSTATES / f"{name}.json", {
            "variants": {
                "axis=y": {"model": NS + name},
                "axis=z": {"model": NS + name, "x": 90},
                "axis=x": {"model": NS + name, "x": 90, "y": 90},
            }
        })
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_bars_block(name, tex):
    post = f"{name}_post"
    side = f"{name}_side"
    side_alt = f"{name}_side_alt"
    write_json(MODELS / f"{post}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + tex, "bar": NS + tex},
        "elements": [box_el(7, 0, 7, 9, 16, 9, "#bar")],
    })
    write_json(MODELS / f"{side}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + tex, "bar": NS + tex},
        "elements": [
            box_el(7, 13, 0, 9, 15, 8, "#bar"),
            box_el(7, 2, 0, 9, 4, 8, "#bar"),
            box_el(7.25, 0, 2, 8.75, 16, 4, "#bar"),
        ],
    })
    write_json(MODELS / f"{side_alt}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + tex, "bar": NS + tex},
        "elements": [
            box_el(7, 13, 8, 9, 15, 16, "#bar"),
            box_el(7, 2, 8, 9, 4, 16, "#bar"),
            box_el(7.25, 0, 12, 8.75, 16, 14, "#bar"),
        ],
    })
    write_json(BLOCKSTATES / f"{name}.json", {
        "multipart": [
            {"apply": {"model": NS + post}},
            {"when": {"north": "true"}, "apply": {"model": NS + side}},
            {"when": {"east": "true"}, "apply": {"model": NS + side, "y": 90}},
            {"when": {"south": "true"}, "apply": {"model": NS + side_alt}},
            {"when": {"west": "true"}, "apply": {"model": NS + side_alt, "y": 90}},
        ]
    })
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + side}})


def write_grate_block(name, tex):
    els = [
        box_el(0, 13.5, 0, 16, 16, 2, "#grate"),
        box_el(0, 13.5, 14, 16, 16, 16, "#grate"),
        box_el(0, 13.5, 2, 2, 16, 14, "#grate"),
        box_el(14, 13.5, 2, 16, 16, 14, "#grate"),
    ]
    for p in (5, 8, 11):
        els.append(box_el(p - 0.5, 14, 2, p + 0.5, 15.8, 14, "#grate"))
        els.append(box_el(2, 14, p - 0.5, 14, 15.8, p + 0.5, "#grate"))
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + tex, "grate": NS + tex},
        "elements": els,
    })
    write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": NS + name}}})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_door_block(name, tex_bottom, tex_top, has_locked=False):
    parts = {
        "bottom_left": "minecraft:block/door_bottom_left",
        "bottom_left_open": "minecraft:block/door_bottom_left_open",
        "bottom_right": "minecraft:block/door_bottom_right",
        "bottom_right_open": "minecraft:block/door_bottom_right_open",
        "top_left": "minecraft:block/door_top_left",
        "top_left_open": "minecraft:block/door_top_left_open",
        "top_right": "minecraft:block/door_top_right",
        "top_right_open": "minecraft:block/door_top_right_open",
    }
    for suffix, parent in parts.items():
        write_json(MODELS / f"{name}_{suffix}.json", {
            "parent": parent,
            "textures": {"bottom": NS + tex_bottom, "top": NS + tex_top},
        })
    variants = {}
    rot_closed = {"east": 0, "south": 90, "west": 180, "north": 270}
    rot_open_l = {"east": 90, "south": 180, "west": 270, "north": 0}
    rot_open_r = {"east": 270, "south": 0, "west": 90, "north": 180}
    locked_vals = ("false", "true") if has_locked else (None,)
    for facing in ("east", "south", "west", "north"):
        for half in ("lower", "upper"):
            half_name = "bottom" if half == "lower" else "top"
            for hinge in ("left", "right"):
                for lck in locked_vals:
                    for op in ("false", "true"):
                        if lck is not None:
                            key = f"facing={facing},half={half},hinge={hinge},locked={lck},open={op}"
                        else:
                            key = f"facing={facing},half={half},hinge={hinge},open={op}"
                        suf = f"{half_name}_{hinge}" + ("_open" if op == "true" else "")
                        y = rot_closed[facing] if op == "false" else (rot_open_l[facing] if hinge == "left" else rot_open_r[facing])
                        entry = {"model": f"{NS}{name}_{suf}"}
                        if y != 0:
                            entry["y"] = y
                        variants[key] = entry
    write_json(BLOCKSTATES / f"{name}.json", {"variants": variants})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}{name}_bottom_left"}})


def write_exit_block(name, tex_bot, tex_top):
    for part, tex in ((0, tex_bot), (1, tex_top)):
        write_json(MODELS / f"{name}_{part}.json", {
            "parent": "minecraft:block/orientable",
            "textures": {"front": NS + tex, "side": NS + "hotel_wood_panel", "top": NS + "hotel_wood_panel"},
        })
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for part in (0, 1):
            entry = {"model": f"{NS}{name}_{part}"}
            if y:
                entry["y"] = y
            variants[f"facing={facing},part={part}"] = entry
    write_json(BLOCKSTATES / f"{name}.json", {"variants": variants})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}{name}_1"}})


def write_sconce(state):
    name = f"hotel_sconce_{state}"
    bulb_tex = f"hotel_bulb_{state}"
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + "hotel_brass", "brass": NS + "hotel_brass", "bulb": NS + bulb_tex},
        "elements": [
            box_el(6, 3.5, 14.5, 10, 10.5, 16, "#brass"),
            box_el(7.2, 5.5, 11.5, 8.8, 7.0, 14.5, "#brass"),
            box_el(6.5, 7.0, 10.8, 9.5, 8.2, 13.8, "#brass"),
            box_el(7.0, 8.2, 11.2, 9.0, 12.2, 13.2, "#bulb"),
        ],
    })
    write_json(BLOCKSTATES / f"{name}.json", {
        "variants": {
            "facing=north": {"model": NS + name},
            "facing=east": {"model": NS + name, "y": 90},
            "facing=south": {"model": NS + name, "y": 180},
            "facing=west": {"model": NS + name, "y": 270},
        }
    })
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_chandelier(state):
    name = f"hotel_chandelier_iron_{state}"
    bulb_tex = f"hotel_bulb_{state}"
    els = [
        box_el(7.2, 8, 7.2, 8.8, 16, 8.8, "#iron"),
        box_el(2, 6, 2, 14, 7.5, 3.5, "#iron"),
        box_el(2, 6, 12.5, 14, 7.5, 14, "#iron"),
        box_el(2, 6, 3.5, 3.5, 7.5, 12.5, "#iron"),
        box_el(12.5, 6, 3.5, 14, 7.5, 12.5, "#iron"),
        box_el(3.5, 7.5, 7.5, 12.5, 8.5, 8.5, "#iron"),
        box_el(7.5, 7.5, 3.5, 8.5, 8.5, 12.5, "#iron"),
    ]
    for cx, cz in ((3, 3), (13, 3), (3, 13), (13, 13)):
        els.append(box_el(cx - 1.2, 7.5, cz - 1.2, cx + 1.2, 8.8, cz + 1.2, "#brass"))
        els.append(box_el(cx - 0.9, 8.8, cz - 0.9, cx + 0.9, 12.2, cz + 0.9, "#bulb"))
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + "boiler_iron", "iron": NS + "boiler_iron", "brass": NS + "hotel_brass", "bulb": NS + bulb_tex},
        "elements": els,
    })
    write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": NS + name}}})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_cage_lamp(state):
    name = f"boiler_cage_lamp_{state}"
    bulb_tex = f"boiler_bulb_{state}"
    write_json(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": NS + "boiler_iron", "iron": NS + "boiler_iron", "bulb": NS + bulb_tex},
        "elements": [
            box_el(5.5, 14, 5.5, 10.5, 16, 10.5, "#iron"),
            box_el(6.3, 10.5, 6.3, 9.7, 14, 9.7, "#bulb"),
            box_el(5.2, 9.4, 5.2, 10.8, 10.2, 10.8, "#iron"),
            box_el(5.2, 10.2, 5.2, 5.8, 14, 5.8, "#iron"),
            box_el(10.2, 10.2, 5.2, 10.8, 14, 5.8, "#iron"),
            box_el(5.2, 10.2, 10.2, 5.8, 14, 10.8, "#iron"),
            box_el(10.2, 10.2, 10.2, 10.8, 14, 10.8, "#iron"),
        ],
    })
    write_json(BLOCKSTATES / f"{name}.json", {"variants": {"": {"model": NS + name}}})
    write_json(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})


def write_self_loot(name, door=False):
    conds = [{"condition": "minecraft:survives_explosion"}]
    if door:
        conds.append({"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}", "properties": {"half": "lower"}})
    write_json(LOOT / f"{name}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}], "conditions": conds}],
        "random_sequence": f"noclip_backrooms:blocks/{name}",
    })


# ---------------------------------------------------------------------------- Main Generation

def main():
    TEX_MAIN.mkdir(parents=True, exist_ok=True)
    TEX_REAL.mkdir(parents=True, exist_ok=True)
    MODELS.mkdir(parents=True, exist_ok=True)

    surfaces = {}
    for v in range(4):
        key = "hotel_damask_red" if v == 0 else f"hotel_damask_red_{v}"
        surfaces[key] = (make_damask((108, 28, 26), (168, 128, 54), (82, 20, 18), 510 + v * 3, v), "Wallpaper002A", 0.16)
    surfaces["hotel_damask_cream"] = (make_damask((204, 188, 152), (176, 142, 72), (172, 156, 120), 518, 0), "Wallpaper002B", 0.14)
    surfaces["hotel_damask_green"] = (make_damask((32, 74, 52), (186, 152, 68), (22, 54, 38), 519, 0), "Wallpaper002A", 0.15)
    surfaces["hotel_wainscot"] = (make_wainscot(), "Wood051", 0.22)
    surfaces["hotel_wood_panel"] = (make_wood_panel(), "Wood051", 0.22)
    surfaces["hotel_gilded_molding"] = (make_gilded_molding(), None, 0.0)
    surfaces["hotel_marble_red"] = (make_marble((96, 30, 32), (192, 164, 148), 522, 0.74), "Tiles107", 0.12)
    surfaces["hotel_marble_white_wall"] = (make_marble((224, 218, 208), (156, 150, 142), 524, 0.74), "Tiles107", 0.10)
    surfaces["beverly_wall"] = (make_beverly_wall(), "PaintedPlaster017", 0.10)
    surfaces["beverly_mirror_panel"] = (make_beverly_mirror(), None, 0.0)

    surfaces["boiler_brick"] = (make_boiler_brick(0), "Bricks075A", 0.28)
    for v in range(1, 10):
        surfaces[f"boiler_brick_{v}"] = (make_boiler_brick(v), "Bricks075A", 0.28)
    surfaces["boiler_riveted_plate"] = (make_boiler_riveted_plate(), "Metal049A", 0.22)

    surfaces["hotel_carpet_scarlet"] = (make_carpet((116, 26, 24), (174, 134, 58), (206, 166, 72), 530, "scarlet"), "Carpet016", 0.25)
    surfaces["hotel_carpet_border"] = (make_carpet((96, 22, 20), (186, 144, 62), (96, 22, 20), 532, "border"), "Carpet016", 0.25)
    surfaces["hotel_carpet_sage"] = (make_carpet((136, 148, 122), (124, 40, 34), (184, 148, 74), 534, "sage"), "Carpet016", 0.24)
    surfaces["hotel_walnut_floor"] = (make_walnut_floor(), "Wood051", 0.24)
    surfaces["hotel_parquet"] = (make_parquet(), "Wood051", 0.22)
    surfaces["hotel_coffer"] = (make_coffer(), "Wood051", 0.20)
    surfaces["beverly_skylight"] = (make_beverly_skylight(), None, 0.0)
    surfaces["boiler_moth_nest"] = (make_boiler_moth_nest(), None, 0.0)
    surfaces["hotel_marble_white"] = (make_marble((228, 224, 216), (144, 138, 130), 536, 0.76), "Tiles107", 0.10)
    surfaces["hotel_marble_checker"] = (make_marble((222, 218, 208), (144, 140, 136), 538, 0.72, checker=True), "Tiles107", 0.10)
    surfaces["beverly_dancefloor"] = (make_beverly_dancefloor(), "Wood051", 0.20)
    surfaces["boiler_concrete"] = (make_boiler_concrete(0), "Concrete019", 0.26)
    for v in range(1, 10):
        surfaces[f"boiler_concrete_{v}"] = (make_boiler_concrete(v), "Concrete019", 0.26)
    surfaces["boiler_green_walkway"] = (make_boiler_green_walkway(), "PaintedMetal004", 0.22)

    surfaces["hotel_ceiling_ochre"] = (make_ceiling_ochre(), "PaintedPlaster017", 0.12)
    surfaces["hotel_beam_painted"] = (make_beam_painted(), "Wood051", 0.18)
    surfaces["beverly_ceiling_gold"] = (make_beverly_ceiling_gold(), None, 0.0)
    surfaces["boiler_ceiling_slab"] = (make_boiler_ceiling_slab(), "Concrete019", 0.24)
    surfaces["hotel_arched_glass"] = (make_hotel_arched_glass(), None, 0.0)

    surfaces["hotel_room_door_bottom"] = (make_door_tex(wood=True, top=False), "Wood051", 0.18)
    surfaces["hotel_room_door_top"] = (make_door_tex(wood=True, top=True), "Wood051", 0.18)
    surfaces["boiler_iron_door_bottom"] = (make_door_tex(wood=False, top=False), "Metal049A", 0.22)
    surfaces["boiler_iron_door_top"] = (make_door_tex(wood=False, top=True), "Metal049A", 0.22)
    surfaces["hotel_stairwell_4_bottom"] = (make_exit_tex("stairs", top=False), "Wood051", 0.18)
    surfaces["hotel_stairwell_4_top"] = (make_exit_tex("stairs", top=True), "Wood051", 0.18)
    surfaces["hotel_elevator_3_bottom"] = (make_exit_tex("elevator", top=False), "Metal049A", 0.16)
    surfaces["hotel_elevator_3_top"] = (make_exit_tex("elevator", top=True), "Metal049A", 0.16)

    for idx, (name, (mat, sub_asset, sub_str)) in enumerate(surfaces.items()):
        save_mat(TEX_MAIN, name, mat)
        rmat = mat.copy()
        if sub_asset:
            apply_substrate(rmat, sub_asset, 900 + idx, sub_str)
        save_mat(TEX_REAL, name, rmat)

    props = {
        "boiler_pipe_lagged": (make_lagged_pipe(), "Fabric028", 0.18),
        "boiler_pipe_rust": (make_prop_metal((148, 74, 40), smooth=0.28, f0=140, rust=True, seed=802), "Rust004", 0.26),
        "boiler_pipe_gas": (make_prop_metal((194, 152, 42), smooth=0.48, f0=170, rust=False, seed=804), "PaintedMetal004", 0.18),
        "boiler_iron": (make_prop_metal((48, 50, 54), smooth=0.42, f0=210, rust=True, seed=806), "Metal049A", 0.20),
        "hotel_brass": (make_prop_metal((196, 158, 66), smooth=0.78, f0=228, rust=False, seed=808), "Metal049A", 0.12),
        "hotel_bulb_lit": (make_bulb_tex("lit", warm=True), None, 0.0),
        "hotel_bulb_dim": (make_bulb_tex("dim", warm=True), None, 0.0),
        "hotel_bulb_broken": (make_bulb_tex("broken", warm=True), None, 0.0),
        "boiler_bulb_lit": (make_bulb_tex("lit", warm=False), None, 0.0),
        "boiler_bulb_dim": (make_bulb_tex("dim", warm=False), None, 0.0),
        "boiler_bulb_broken": (make_bulb_tex("broken", warm=False), None, 0.0),
        "hotel_mahogany": (make_prop_wood((74, 36, 22), smooth=0.55, seed=821), "Wood051", 0.18),
        "hotel_velvet_crimson": (make_prop_velvet((118, 24, 28), seed=831), "Fabric028", 0.20),
        "hotel_mahjong_top": (make_mahjong_top(), "Wood051", 0.12),
        "hotel_clock_face": (make_clock_face(), None, 0.0),
        "hotel_portrait_tex": (make_portrait_tex(), None, 0.0),
        "boiler_furnace_front": (make_furnace_front(), "Metal049A", 0.18),
        "boiler_tank_front": (make_boiler_tank_front(), "Metal049A", 0.22),
        "boiler_pipe_leak": (make_leaky_pipe_tex(), "Rust004", 0.24),
        "hotel_bookcase_front": (make_bookcase_front(), "Wood051", 0.14),
        "hotel_linen_white": (make_linen_white(), "Fabric028", 0.16),
        "hotel_palm_leaf": (make_palm_leaf(), None, 0.0),
        "hotel_leather": (make_leather_tex(), "Fabric028", 0.14),
        "hotel_silver": (make_prop_metal((214, 218, 224), smooth=0.84, f0=236, rust=False, seed=872), "Metal049A", 0.10),
        "hotel_green_shade": (make_green_shade(), None, 0.0),
        "hotel_map_top": (make_map_top(), None, 0.0),
        "hotel_safe_front": (make_safe_front(), "Metal049A", 0.16),
        "boiler_locker_front": (make_locker_front(), "Metal049A", 0.20),
    }
    for idx, (name, (mat, sub_asset, sub_str)) in enumerate(props.items()):
        save_mat(TEX_MAIN, name, mat)
        rmat = mat.copy()
        if sub_asset:
            apply_substrate(rmat, sub_asset, 960 + idx, sub_str)
        save_mat(TEX_REAL, name, rmat)

    for out in (TEX_MAIN, TEX_REAL):
        save_flicker_strip(out, "hotel_bulb_flicker", warm=True)
        save_flicker_strip(out, "boiler_bulb_flicker", warm=False)

    # Blockstates, block models, item defs, loot tables
    write_cube_block("hotel_damask_red", variants=[
        ("hotel_damask_red", 5), ("hotel_damask_red_1", 3), ("hotel_damask_red_2", 3), ("hotel_damask_red_3", 2)
    ])
    for name in (
        "hotel_damask_cream", "hotel_wainscot", "hotel_wood_panel", "hotel_gilded_molding",
        "hotel_marble_red", "hotel_marble_white_wall", "beverly_wall", "beverly_mirror_panel",
        "boiler_riveted_plate", "hotel_carpet_scarlet", "hotel_carpet_border", "hotel_carpet_sage",
        "hotel_walnut_floor", "hotel_parquet", "hotel_marble_white", "hotel_marble_checker", "beverly_dancefloor",
        "boiler_green_walkway", "hotel_ceiling_ochre", "hotel_coffer", "beverly_ceiling_gold", "beverly_skylight",
        "boiler_ceiling_slab", "hotel_arched_glass", "hotel_damask_green", "boiler_moth_nest",
    ):
        write_cube_block(name)

    write_cube_block("hotel_beam_painted", axis_only=True)
    write_cube_block("boiler_brick", variants=[("boiler_brick", 12)] + [(f"boiler_brick_{v}", 1) for v in range(1, 10)])
    write_cube_block("boiler_concrete", variants=[("boiler_concrete", 12)] + [(f"boiler_concrete_{v}", 1) for v in range(1, 10)])

    write_pipe_block("boiler_pipe_lagged", 5.0)
    write_pipe_block("boiler_pipe_rust", 4.0)
    write_pipe_block("boiler_pipe_gas", 3.0)
    write_pipe_block("boiler_pipe_leak", 4.0, uses_prop=True)
    write_bars_block("boiler_railing", "boiler_iron")
    write_grate_block("boiler_floor_grate", "boiler_iron")
    write_bars_block("hotel_brass_gate", "hotel_brass")

    write_door_block("hotel_room_door", "hotel_room_door_bottom", "hotel_room_door_top", has_locked=True)
    write_door_block("boiler_iron_door", "boiler_iron_door_bottom", "boiler_iron_door_top")
    write_exit_block("hotel_stairwell_4", "hotel_stairwell_4_bottom", "hotel_stairwell_4_top")
    write_exit_block("hotel_elevator_3", "hotel_elevator_3_bottom", "hotel_elevator_3_top")

    # Phase 2 3D furniture & machinery models
    write_simple_prop_model("hotel_pedestal_table", [
        box_el(4, 0, 4, 12, 1.5, 12, "#wood"),
        box_el(6.8, 1.5, 6.8, 9.2, 11.5, 9.2, "#wood"),
        box_el(1, 11.5, 1, 15, 13, 15, "#wood"),
        box_el(6.5, 13, 6.5, 9.5, 15.5, 9.5, "#brass"),
    ], {"wood": NS + "hotel_mahogany", "brass": NS + "hotel_brass"})

    write_big_furniture()

    write_facing_model("hotel_writing_desk", [
        box_el(0.5, 0, 2.5, 3.5, 11, 13.5, "#wood"),
        box_el(12.5, 0, 2.5, 15.5, 11, 13.5, "#wood"),
        box_el(0, 11, 2, 16, 13, 14, "#wood"),
        box_el(1, 13, 9.5, 15, 15.5, 13.8, "#wood"),
        box_el(1.3, 5, 2, 2.7, 6, 2.5, "#brass"),
        box_el(13.3, 5, 2, 14.7, 6, 2.5, "#brass"),
    ], {"wood": NS + "hotel_mahogany", "brass": NS + "hotel_brass"})

    write_facing_model("hotel_phonograph", [
        box_el(3, 0, 3, 13, 5, 13, "#wood"),
        box_el(4.5, 5, 4.5, 11.5, 5.6, 11.5, "#iron"),
        box_el(7.2, 5, 10, 8.8, 10.5, 11.6, "#brass"),
        box_el(5, 9.5, 4, 11, 15, 10.2, "#brass"),
    ], {"wood": NS + "hotel_mahogany", "iron": NS + "boiler_iron", "brass": NS + "hotel_brass"})

    write_simple_prop_model("hotel_service_bell", [
        box_el(5.2, 0, 5.2, 10.8, 1.2, 10.8, "#wood"),
        box_el(5.8, 1.2, 5.8, 10.2, 4.0, 10.2, "#brass"),
        box_el(7.4, 4.0, 7.4, 8.6, 5.0, 8.6, "#brass"),
    ], {"wood": NS + "hotel_mahogany", "brass": NS + "hotel_brass"})

    write_facing_model("hotel_portrait", [
        box_el(1.5, 1.5, 14.8, 14.5, 14.5, 16, "#portrait"),
    ], {"portrait": NS + "hotel_portrait_tex"})

    write_simple_prop_model("beverly_mahjong_table", [
        box_el(1.5, 0, 1.5, 3.2, 11, 3.2, "#wood"),
        box_el(12.8, 0, 1.5, 14.5, 11, 3.2, "#wood"),
        box_el(1.5, 0, 12.8, 3.2, 11, 14.5, "#wood"),
        box_el(12.8, 0, 12.8, 14.5, 11, 14.5, "#wood"),
        box_el(1, 11, 1, 15, 13, 15, {
            "north": "#wood", "south": "#wood", "east": "#wood", "west": "#wood",
            "down": "#wood", "up": "#top",
        }),
    ], {"wood": NS + "hotel_mahogany", "top": NS + "hotel_mahjong_top"})

    write_facing_model("beverly_silver_plaque", [
        box_el(2, 5, 15, 14, 11, 16, "#silver"),
    ], {"silver": NS + "hotel_marble_white"})

    write_facing_model("boiler_horizontal", [
        box_el(1, 0, 1, 15, 3, 4, "#iron"),
        box_el(1, 0, 12, 15, 3, 15, "#iron"),
        box_el(1, 3, 0, 15, 15.5, 16, "#tank"),
        box_el(5, 12, -0.5, 11, 16, 0.5, "#brass"),
    ], {"iron": NS + "boiler_iron", "tank": NS + "boiler_tank_front", "brass": NS + "hotel_brass"})

    write_facing_model("boiler_furnace", [
        box_el(0, 0, 0, 16, 16, 16, {
            "north": "#front", "south": "#iron", "east": "#iron", "west": "#iron",
            "up": "#iron", "down": "#iron",
        }),
    ], {"front": NS + "boiler_furnace_front", "iron": NS + "boiler_iron"})

    write_facing_model("boiler_handwheel", [
        box_el(6.5, 6.5, 12, 9.5, 9.5, 20, "#iron"),  # past the face, to reach a pipe's surface
        box_el(3, 12, 11.5, 13, 13.5, 13, "#rust"),
        box_el(3, 2.5, 11.5, 13, 4, 13, "#rust"),
        box_el(3, 4, 11.5, 4.5, 12, 13, "#rust"),
        box_el(11.5, 4, 11.5, 13, 12, 13, "#rust"),
        box_el(7.3, 4, 11.6, 8.7, 12, 12.8, "#rust"),
        box_el(4.5, 7.3, 11.6, 11.5, 8.7, 12.8, "#rust"),
    ], {"iron": NS + "boiler_iron", "rust": NS + "boiler_pipe_rust"})

    # Phase 3 large-hall & boiler hive models
    write_facing_model("hotel_bookcase", [
        box_el(0, 0, 0, 16, 16, 16, {
            "north": "#front", "south": "#wood", "east": "#wood", "west": "#wood",
            "up": "#wood", "down": "#wood",
        }),
    ], {"front": NS + "hotel_bookcase_front", "wood": NS + "hotel_mahogany"})

    write_facing_model("hotel_dining_chair", [
        box_el(3.5, 0, 3.5, 4.8, 7.2, 4.8, "#wood"),
        box_el(11.2, 0, 3.5, 12.5, 7.2, 4.8, "#wood"),
        box_el(3.5, 0, 11.2, 4.8, 7.2, 12.5, "#wood"),
        box_el(11.2, 0, 11.2, 12.5, 7.2, 12.5, "#wood"),
        box_el(3, 7.2, 3, 13, 8.6, 13, "#velvet"),
        box_el(3.5, 8.6, 11.3, 12.5, 15, 12.6, "#wood"),
    ], {"wood": NS + "hotel_mahogany", "velvet": NS + "hotel_velvet_crimson"})

    write_facing_model("hotel_bar_counter", [
        box_el(0, 0, 2, 16, 13.2, 14, "#wood"),
        box_el(0, 13.2, 0.5, 16, 15.5, 14.5, "#wood"),
        box_el(0, 1.5, 1.0, 16, 2.5, 2.0, "#brass"),
    ], {"wood": NS + "hotel_mahogany", "brass": NS + "hotel_brass"})

    # Phase 4 POI fixtures & unbreakable safe
    write_facing_model("hotel_breakfast_cart", [
        box_el(1.5, 0, 1.5, 3, 2, 3, "#iron"),
        box_el(13, 0, 1.5, 14.5, 2, 3, "#iron"),
        box_el(1.5, 0, 13, 3, 2, 14.5, "#iron"),
        box_el(13, 0, 13, 14.5, 2, 14.5, "#iron"),
        box_el(1, 2, 1, 15, 9.5, 15, "#linen"),
        box_el(1, 9.5, 1, 15, 10.5, 15, "#silver"),
        box_el(5, 10.5, 5, 11, 13.5, 11, "#silver"),
        box_el(7.2, 13.5, 7.2, 8.8, 14.4, 8.8, "#brass"),
    ], {"iron": NS + "boiler_iron", "linen": NS + "hotel_linen_white", "silver": NS + "hotel_silver", "brass": NS + "hotel_brass"})

    write_facing_model("hotel_suitcase", [
        box_el(2, 0, 4, 14, 7.5, 12, "#leather"),
        box_el(6, 7.5, 7, 10, 8.8, 9, "#brass"),
    ], {"leather": NS + "hotel_leather", "brass": NS + "hotel_brass"})

    write_facing_model("hotel_rotary_phone", [
        box_el(4.5, 0, 4.5, 11.5, 4.5, 11.5, "#iron"),
        box_el(6.5, 1.5, 3.8, 9.5, 4.0, 4.8, "#brass"),
        box_el(4, 4.5, 6.8, 12, 7.5, 9.2, "#iron"),
    ], {"iron": NS + "boiler_iron", "brass": NS + "hotel_brass"})

    write_facing_model("hotel_room_safe", [
        box_el(2, 0, 2, 14, 14, 14, {
            "north": "#front", "south": "#iron", "east": "#iron", "west": "#iron",
            "up": "#iron", "down": "#iron",
        }),
    ], {"front": NS + "hotel_safe_front", "iron": NS + "boiler_iron"})

    write_facing_model("hotel_banker_lamp", [
        box_el(5, 0, 5, 11, 1.5, 11, "#brass"),
        box_el(7.2, 1.5, 7.2, 8.8, 7.5, 8.8, "#brass"),
        box_el(4.5, 7.5, 4.5, 11.5, 11, 11.5, "#shade"),
    ], {"brass": NS + "hotel_brass", "shade": NS + "hotel_green_shade"})

    write_facing_model("boiler_locker", [
        box_el(1, 0, 2, 15, 16, 15, {
            "north": "#front", "south": "#iron", "east": "#iron", "west": "#iron",
            "up": "#iron", "down": "#iron",
        }),
    ], {"front": NS + "boiler_locker_front", "iron": NS + "boiler_iron"})

    make_item_icons()

    for st in ("lit", "dim", "flicker", "broken"):
        write_sconce(st)
        write_chandelier(st)
        write_cage_lamp(st)

    breakable = [
        "hotel_damask_red", "hotel_damask_green", "hotel_damask_cream", "hotel_wainscot", "hotel_wood_panel", "hotel_gilded_molding",
        "hotel_marble_red", "hotel_marble_white_wall", "beverly_wall", "beverly_mirror_panel",
        "boiler_brick", "boiler_riveted_plate", "boiler_moth_nest",
        "hotel_carpet_scarlet", "hotel_carpet_border", "hotel_carpet_sage",
        "hotel_walnut_floor", "hotel_parquet", "hotel_marble_white", "hotel_marble_checker", "beverly_dancefloor",
        "boiler_concrete", "boiler_green_walkway", "hotel_ceiling_ochre", "hotel_beam_painted", "hotel_coffer",
        "beverly_ceiling_gold", "beverly_skylight", "boiler_ceiling_slab", "boiler_pipe_lagged", "boiler_pipe_rust",
        "boiler_pipe_gas", "boiler_pipe_leak", "boiler_railing", "boiler_floor_grate", "hotel_brass_gate", "hotel_arched_glass",
        "hotel_room_door", "boiler_iron_door",
        "hotel_pedestal_table", "hotel_writing_desk",
        "hotel_phonograph", "hotel_dining_chair",
        "hotel_suitcase", "hotel_rotary_phone", "hotel_banker_lamp", "boiler_locker",
        "hotel_service_bell",
        "hotel_portrait", "hotel_bookcase", "hotel_bar_counter", "hotel_breakfast_cart", "beverly_silver_plaque",
        "boiler_horizontal", "boiler_furnace", "boiler_handwheel",
        "hotel_sconce_lit", "hotel_sconce_dim", "hotel_sconce_flicker", "hotel_sconce_broken",
        "hotel_chandelier_iron_lit", "hotel_chandelier_iron_dim", "hotel_chandelier_iron_flicker", "hotel_chandelier_iron_broken",
        "boiler_cage_lamp_lit", "boiler_cage_lamp_dim", "boiler_cage_lamp_flicker", "boiler_cage_lamp_broken",
    ]
    for b in breakable:
        write_self_loot(b, door=b in ("hotel_room_door", "boiler_iron_door"))

    print(f"Level 5 assets generated: {len(surfaces)} surface textures, {len(props)} prop textures, {len(breakable) + 14} blocks")


if __name__ == "__main__":
    main()
