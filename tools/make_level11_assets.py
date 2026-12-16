"""Level 11's block materials (docs/5-樓層/018-Level11-無盡城市.md 二.4, 三; docs/6-畫面規範/風格規範.md).

For every L11.Mat (src/main/java/dev/noclip/backrooms/level11/L11.java) this writes the 128px labPBR texture (mod +
realistic pack, _n/_s), the models, the blockstate, the item and a self-drop table when there is none (then
make_level_block_drops.py turns it into materials). Photo grain only from the cached ambientCG CC0 sets
(tools/.cache/ambientcg). The props have their own tool, make_level11_props.py.

Run from the repository root (rerunnable, deterministic, touches only l11_ files):
  py -I tools/make_level11_assets.py
"""
import json
import re
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
from make_level6_seamless import pfbm, ridge  # noqa: E402

ROOT = l7.ROOT
ASSETS = l7.ASSETS
MODELS = ASSETS / "models/block/level11"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
l7.TEX_BASE = ASSETS / "textures/block/level11"
l7.TEX_REAL = l7.REAL / "textures/block/level11"
S = l7.S
X, Y = l7.X, l7.Y
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}
JAVA = ROOT / "src/main/java/dev/noclip/backrooms/level11/L11.java"


def tex(name):
    return f"noclip_backrooms:block/level11/{name}"


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    for attempt in range(5):  # Windows sometimes refuses a write (Errno 22)
        try:
            path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
            return
        except OSError:
            if attempt == 4:
                raise


def mats():
    """(NAME, Shape) in L11.Mat's order, read from the Java source so the two cannot drift."""
    src = JAVA.read_text(encoding="utf-8")
    body = src[src.index("public enum Mat {"):src.index("public final Shape shape;")]
    return re.findall(r"([A-Z_0-9]+)\(Shape\.([A-Z]+)\)", body)


# ------------------------------------------------------------------ fields: (rgb, height, smooth, f0, porosity)

def grain(set_, seed):
    return l7.photo(set_, seed)


def plain(seed, base, low, set_="Concrete019", amount=0.35, smooth=0.2, por=0.4, noise=0.5):
    g = grain(set_, seed)
    n = pfbm(S, seed + 1, 4)
    return l7.tint(base, low, n * noise) * (1.0 + g[..., None] * amount), 0.5 + g * 0.4, smooth + n * 0.08, 0.04, por


def dirty(fields, seed, colour=(70, 68, 60), amount=0.5):
    d = np.clip(l7.stain(seed) * amount + l7.streaks(seed + 1) * amount * 0.4, 0, 1)
    return l7.with_dirt(fields, d, colour)


def joints(fields, every, width=1.5, dark=0.55, offset=0, rows=None, stagger=False):
    rgb, h, sm, f0, por = fields
    rows = rows or every
    yy = Y + offset
    xx = X + ((yy // rows) % 2) * (every / 2) if stagger else X + offset
    j = ((xx % every) < width) | ((yy % rows) < width)
    return np.where(j[..., None], rgb * dark, rgb), np.where(j, h - 0.3, h), sm, f0, por


def asphalt(seed, cracks=False, paint=None, dead=False):
    g = grain("Gravel022", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    base, low = ((74, 74, 72), (52, 52, 52)) if dead else ((62, 63, 66), (40, 41, 44))
    rgb = l7.tint(base, low, n) * (1.0 + g[..., None] * 0.5)
    h = 0.5 + g * 0.5
    if cracks:
        c = ridge(pfbm(S, seed + 2, 4, grids=(4, 8, 16, 32)), 0.018) * (n > 0.45)
        rgb = rgb * (1.0 - c[..., None] * 0.6)
        h = h - c * 0.3
    if paint is not None:
        mask, colour = paint
        wear = np.clip((pfbm(S, seed + 5, 4, grids=(8, 16, 32, 64)) - 0.66) * 5.0, 0, 1)
        m = mask * (1.0 - wear)
        p = np.array(colour, np.float32) * (0.92 + grain("Concrete019", seed + 6)[..., None] * 0.15)
        rgb = rgb + (p - rgb) * m[..., None]
        h = h * (1 - m) + 0.6 * m
    return rgb, h, 0.3 + n * 0.1, 0.04, 0.2


def sidewalk(seed, base=(150, 150, 144)):
    f = plain(seed, base, (118, 118, 112), "Concrete019", 0.3, 0.25, 0.35)
    return joints(f, 64, 1.5, 0.6, 32)


def brick(seed, base, low, mortar=(150, 146, 136), raw=False):
    g = grain("Bricks075A", seed)
    n = pfbm(S, seed + 1, 4, grids=(8, 16, 32, 64))
    bw, bh = 32, 10.67
    row = (Y // bh).astype(int)
    xx = X + (row % 2) * (bw / 2)
    m = ((xx % bw) < 2.2) | ((Y % bh) < 2.0)
    per = pfbm(S, seed + 3, 2, grids=(4, 12))
    rgb = l7.tint(base, low, per * 0.7 + n * 0.3) * (1.0 + g[..., None] * 0.35)
    mc = np.array(mortar, np.float32) * (0.9 + n[..., None] * 0.2)
    rgb = np.where(m[..., None], mc, rgb)
    if raw:
        rgb = rgb * (0.85 + l7.streaks(seed + 4)[..., None] * -0.25)
    return rgb, np.where(m, 0.25, 0.6 + g * 0.3), 0.15, 0.04, 0.55


def tiles(seed, colour, grout, size, set_="Tiles107", gloss=0.55, jitter=0.08):
    g = grain(set_, seed)
    n = pfbm(S, seed + 1, 3)
    per = pfbm(S, seed + 2, 2, grids=(int(S / size), int(S / size) * 2))
    rgb = np.array(colour, np.float32) * (1.0 + (per[..., None] - 0.5) * jitter * 2 + g[..., None] * 0.12)
    j = ((X % size) < 1.6) | ((Y % size) < 1.6)
    rgb = np.where(j[..., None], np.array(grout, np.float32) * (0.9 + n[..., None] * 0.2), rgb)
    return rgb, np.where(j, 0.3, 0.6), np.where(j, 0.15, gloss), 0.04, np.where(j, 0.6, 0.1)


def wood_floor(seed, base, low, plank=21.33):
    g = grain("Wood051", seed)
    row = (Y // plank).astype(int)
    off = pfbm(S, seed + 3, 2, grids=(2, 6))
    tone = pfbm(S, seed + 4, 2, grids=(3, 9))
    rgb = l7.tint(base, low, tone * 0.6 + (g * 0.5 + 0.5) * 0.4) * (1.0 + g[..., None] * 0.25)
    j = (Y % plank) < 1.2
    butt = ((X + row * 37) % 64) < 1.2
    rgb = np.where((j | butt)[..., None], rgb * 0.55, rgb)
    return rgb, np.where(j | butt, 0.25, 0.55 + g * 0.2), 0.45 + off * 0.1, 0.04, 0.3


def glass(seed, colour, alpha, sky=True, frame=None):
    n = pfbm(S, seed + 1, 3)
    s = l7.streaks(seed + 2)
    grad = np.clip(1.0 - Y / S, 0, 1) if sky else np.zeros((S, S), np.float32)
    rgb = l7.tint(colour, (min(255, colour[0] + 60), min(255, colour[1] + 60), min(255, colour[2] + 60)), grad * 0.5 + s * 0.2 + n * 0.15)
    a = np.clip(alpha + s * 25 + n * 15, 40, 255)
    if frame is not None:
        border = (X < 3) | (X >= S - 3) | (Y < 3) | (Y >= S - 3)
        rgb = np.where(border[..., None], np.array(frame, np.float32), rgb)
        a = np.where(border, 255.0, a)
    return np.dstack([np.clip(rgb, 0, 255), a]), np.full((S, S), 0.3, np.float32), 0.92, 0.04, 0.0


def metal(seed, base, low, set_="Metal032", smooth=0.55, f0=0.9):
    g = grain(set_, seed)
    n = pfbm(S, seed + 1, 3)
    return l7.tint(base, low, n * 0.5) * (1.0 + g[..., None] * 0.3), 0.5 + g * 0.3, smooth, f0, 0.05


def painted(seed, base, low):
    g = grain("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 3)
    rust = np.clip((pfbm(S, seed + 2, 4) - 0.66) * 4.0, 0, 1)
    rgb = l7.tint(base, low, n * 0.5) * (1.0 + g[..., None] * 0.3)
    rgb = rgb + (np.array([96.0, 60.0, 38.0]) - rgb) * (rust[..., None] * 0.6)
    return rgb, 0.5 + g * 0.4, 0.4 - rust * 0.2, 0.2, 0.1


def grey(fields):
    """For tinted blocks: the texture carries light and shade only; the colour comes from the tint."""
    rgb, *rest = fields
    lum = (rgb[..., 0] * 0.3 + rgb[..., 1] * 0.55 + rgb[..., 2] * 0.15)
    lum = lum / max(float(lum.mean()), 1.0) * 200.0
    return (np.dstack([lum, lum, lum]), *rest)


def leaves_rgba(seed, base, low, holes=0.35):
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    leaf = pfbm(S, seed + 1, 2, grids=(32, 64))
    rgb = l7.tint(base, low, n * 0.7 + leaf * 0.3)
    a = np.where(leaf > holes, 255.0, 0.0)
    return np.dstack([rgb, a]), 0.5 + n * 0.3, 0.2, 0.04, 0.5


def plant_rgba(seed, base, low, dry=False):
    rng = np.random.default_rng(seed)
    a = np.zeros((S, S), np.float32)
    for _ in range(26 if not dry else 14):
        x0 = rng.uniform(16, S - 16)
        top = rng.uniform(10, 70)
        lean = rng.uniform(-0.35, 0.35)
        w = rng.uniform(1.5, 3.2)
        yy = np.arange(S)
        cx = x0 + (S - yy) * lean
        mask = (np.abs(X - cx[:, None]) < w * (0.4 + 0.6 * (yy[:, None] - top) / S)) & (Y > top)
        a = np.maximum(a, mask * 255.0)
    n = pfbm(S, seed + 3, 3)
    rgb = l7.tint(base, low, n * 0.6 + Y / S * 0.4)
    return np.dstack([rgb, a]), 0.5, 0.15, 0.04, 0.5


def light_panel(seed, on):
    n = pfbm(S, seed, 3)
    frame = (X < 8) | (X >= S - 8) | (Y < 8) | (Y >= S - 8)
    grid = ((X % 32) < 2) | ((Y % 32) < 2)
    if on:
        rgb = l7.tint((250, 248, 236), (226, 228, 222), n * 0.4)
        rgb = np.where((frame | grid)[..., None], np.array((190, 190, 184), np.float32), rgb)
        return rgb, 0.5, 0.6, 0.04, 0.0, np.where(frame | grid, 0.0, 1.0)
    rgb = l7.tint((168, 168, 160), (128, 128, 122), n * 0.6)
    rgb = np.where((frame | grid)[..., None], rgb * 0.75, rgb)
    return rgb, 0.5, 0.5, 0.04, 0.0


# ------------------------------------------------------------------ what each Mat looks like

def stripes(axis, period, width, offset=0):
    v = (X if axis == "x" else Y) + offset
    return ((v % period) < width).astype(np.float32)


def fields_for(name, seed):
    """Texture fields for one Mat (lower-case name)."""
    match name:
        case "foundation":
            return plain(seed, (118, 116, 110), (88, 86, 82), "Concrete034", 0.35)
        case "asphalt":
            return asphalt(seed)
        case "asphalt_cracked":
            return asphalt(seed, cracks=True, dead=True)
        case "lane_white":
            return asphalt(seed, paint=(((X >= 40) & (X < 88)).astype(np.float32), (214, 214, 206)))
        case "lane_yellow":
            return asphalt(seed, paint=((((X >= 24) & (X < 56)) | ((X >= 72) & (X < 104))).astype(np.float32), (222, 178, 56)))
        case "crosswalk":
            return asphalt(seed, paint=(np.ones((S, S), np.float32), (218, 218, 210)))
        case "road_mark":
            arrow = ((np.abs(X - 64) < 10) & (Y > 40)) | ((np.abs(X - 64) < (48 - Y) * 0.9) & (Y <= 48) & (Y > 8))
            return asphalt(seed, paint=(arrow.astype(np.float32), (214, 214, 206)))
        case "sidewalk":
            return sidewalk(seed)
        case "curb":
            f = plain(seed, (168, 166, 158), (128, 126, 120), "Concrete034", 0.3, 0.2)
            return joints(f, 128, 1.5, 0.7, 0, rows=64)
        case "pavers":
            return tiles(seed, (156, 140, 124), (96, 90, 84), 32, "Bricks075A", 0.2, 0.15)
        case "grass":
            n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
            g = grain("Ground054", seed)
            return l7.tint((92, 128, 58), (62, 92, 40), n) * (1.0 + g[..., None] * 0.3), 0.5 + g * 0.3, 0.1, 0.04, 0.7
        case "dead_grass":
            n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
            g = grain("Ground054", seed)
            return l7.tint((140, 124, 82), (98, 88, 62), n) * (1.0 + g[..., None] * 0.3), 0.5 + g * 0.3, 0.1, 0.04, 0.7
        case "soil":
            return plain(seed, (104, 82, 60), (74, 58, 44), "Ground054", 0.45, 0.1, 0.8)
        case "gravel":
            return plain(seed, (132, 128, 120), (92, 90, 86), "Gravel022", 0.6, 0.15, 0.6, 0.7)
        case "canal_stone":
            f = plain(seed, (124, 120, 110), (90, 88, 82), "Rock030", 0.4, 0.25)
            return joints(f, 64, 2.0, 0.6, 0, rows=32, stagger=True)
        case "tree_log":
            g = grain("Wood049", seed)
            n = pfbm(S, seed + 1, 3, grids=(4, 8, 32))
            bark = np.sin(X * 0.35 + n * 8.0) * 0.5 + 0.5
            return l7.tint((96, 80, 64), (54, 44, 36), bark * 0.7 + n * 0.3) * (1.0 + g[..., None] * 0.2), 0.4 + bark * 0.4, 0.1, 0.04, 0.6
        case "dead_log":
            g = grain("Wood049", seed)
            n = pfbm(S, seed + 1, 3, grids=(4, 8, 32))
            bark = np.sin(X * 0.35 + n * 8.0) * 0.5 + 0.5
            return l7.tint((128, 120, 108), (82, 76, 70), bark * 0.7 + n * 0.3) * (1.0 + g[..., None] * 0.2), 0.4 + bark * 0.4, 0.1, 0.04, 0.6
        case "concrete":
            return dirty(plain(seed, (170, 168, 160), (138, 136, 130), "Concrete034", 0.3, 0.18), seed + 9, amount=0.3)
        case "concrete_dark":
            return dirty(plain(seed, (110, 110, 108), (82, 82, 82), "Concrete034", 0.35, 0.18), seed + 9, amount=0.3)
        case "concrete_raw":
            f = plain(seed, (150, 148, 140), (112, 110, 104), "Concrete019", 0.45, 0.12, 0.6)
            ties = (np.hypot((X % 64) - 16, (Y % 64) - 16) < 2.5)
            rgb, h, sm, f0, por = joints(f, 64, 1.2, 0.7)
            return np.where(ties[..., None], rgb * 0.5, rgb), np.where(ties, 0.2, h), sm, f0, por
        case "cliff":
            return dirty(plain(seed, (146, 144, 138), (106, 106, 102), "Concrete034", 0.45, 0.15), seed + 9, amount=0.6)
        case "mirror":
            rgba, *rest = glass(seed, (150, 164, 178), 255, frame=(70, 72, 74))
            return rgba[..., :3], 0.3, 0.95, 0.9, 0.0
        case "spandrel":
            return metal(seed, (64, 70, 78), (48, 52, 58), "PaintedMetal004", 0.5, 0.25)
        case "mullion":
            return metal(seed, (120, 124, 128), (88, 92, 96), "Metal032", 0.6, 0.9)
        case "brick_red":
            return brick(seed, (148, 72, 54), (110, 52, 42))
        case "brick_brown":
            return brick(seed, (120, 92, 72), (86, 66, 52))
        case "brick_raw":
            return brick(seed, (128, 80, 62), (86, 56, 46), (120, 116, 108), raw=True)
        case "stone_beige":
            f = plain(seed, (196, 182, 156), (164, 150, 128), "Rock023", 0.3, 0.2)
            return joints(f, 64, 1.5, 0.75, 0, rows=32, stagger=True)
        case "stone_grey":
            f = plain(seed, (164, 164, 160), (128, 128, 126), "Rock035", 0.3, 0.22)
            return joints(f, 64, 1.5, 0.75, 0, rows=32, stagger=True)
        case "stucco":
            return dirty(plain(seed, (214, 206, 188), (180, 172, 156), "PaintedPlaster017", 0.25, 0.12), seed + 9, amount=0.35)
        case "plaster_old":
            f = plain(seed, (176, 166, 148), (128, 120, 108), "PaintedPlaster017", 0.4, 0.1, 0.6)
            c = ridge(pfbm(S, seed + 3, 3, grids=(8, 16, 32)), 0.02)
            rgb, h, sm, f0, por = dirty(f, seed + 9, amount=0.8)
            return rgb * (1 - c[..., None] * 0.4), h - c * 0.3, sm, f0, por
        case "panel_grey":
            f = plain(seed, (170, 170, 166), (140, 140, 136), "Concrete019", 0.3, 0.2)
            return dirty(joints(f, 128, 2.0, 0.55, 0, rows=64), seed + 9, amount=0.45)
        case "facade_tile":
            return grey(tiles(seed, (200, 200, 200), (150, 150, 150), 16, "Tiles107", 0.35, 0.1))
        case "panel_colour":
            return grey(joints(plain(seed, (200, 200, 200), (180, 180, 180), "Concrete019", 0.2, 0.25), 128, 2.0, 0.6, 0, rows=64))
        case "tile_tan":
            return tiles(seed, (186, 160, 120), (120, 110, 96), 16, gloss=0.4)
        case "tile_white":
            return tiles(seed, (222, 222, 216), (150, 150, 146), 32)
        case "metal_panel":
            return joints(metal(seed, (150, 154, 156), (112, 116, 118), "Metal049A", 0.45, 0.8), 64, 1.5, 0.6)
        case "cornice":
            f = plain(seed, (176, 172, 164), (140, 136, 130), "Concrete034", 0.3, 0.2)
            band = ((Y % 64) < 8).astype(np.float32)
            rgb, h, sm, f0, por = f
            return rgb * (1 - band[..., None] * 0.25), h + band * 0.2, sm, f0, por
        case "awning":
            st = stripes("x", 32, 16)
            rgb = np.where(st[..., None] > 0, 230.0, 160.0) * np.ones((S, S, 3), np.float32)
            g = grain("Fabric030", seed)
            return rgb * (1.0 + g[..., None] * 0.25), 0.5 + g * 0.3, 0.1, 0.04, 0.7
        case "storefront":
            return glass(seed, (80, 96, 104), 110, frame=(54, 56, 58))
        case "shutter":
            ribs = ((Y % 8) < 2).astype(np.float32)
            rgb, h, sm, f0, por = metal(seed, (150, 150, 146), (112, 112, 108), "Metal049A", 0.4, 0.7)
            return rgb * (1 - ribs[..., None] * 0.35), h - ribs * 0.3, sm, f0, por
        case "parapet":
            return dirty(plain(seed, (158, 156, 150), (120, 118, 114), "Concrete034", 0.35, 0.15), seed + 9, amount=0.6)
        case "slab_concrete":
            return plain(seed, (150, 148, 142), (122, 120, 116), "Concrete019", 0.3, 0.3, 0.4)
        case "carpet":
            g = grain("Carpet016", seed)
            pile = pfbm(S, seed + 3, 2, grids=(64, 128))
            return grey((l7.tint((200, 200, 200), (170, 170, 170), pile) * (1.0 + g[..., None] * 0.3), 0.5 + g * 0.3, 0.1, 0.04, 0.9))
        case "floor_tile":
            return tiles(seed, (198, 194, 184), (140, 136, 128), 64, gloss=0.6)
        case "floor_wood":
            return wood_floor(seed, (170, 128, 86), (128, 92, 60))
        case "floor_dark_wood":
            return wood_floor(seed, (104, 70, 46), (70, 46, 32))
        case "floor_vinyl":
            return tiles(seed, (190, 186, 176), (168, 164, 156), 64, "Plastic006", 0.45, 0.12)
        case "floor_terrazzo":
            g = grain("Rock023", seed)
            chips = pfbm(S, seed + 2, 2, grids=(64, 128))
            rgb = l7.tint((214, 206, 194), (176, 168, 156), chips) * (1.0 + g[..., None] * 0.2)
            dots = chips > 0.72
            rgb = np.where(dots[..., None], np.array((96, 90, 84), np.float32), rgb)
            return joints((rgb, 0.55, 0.7, 0.04, 0.1), 128, 2.0, 0.7)
        case "drywall":
            return grey(plain(seed, (220, 220, 214), (204, 204, 198), "PaintedPlaster017", 0.12, 0.15, 0.4))
        case "wallpaper":
            g = grain("Wallpaper002A", seed)
            motif = (np.sin(X / S * np.pi * 8) * np.sin(Y / S * np.pi * 8) > 0.55).astype(np.float32)
            st = stripes("x", 16, 2)
            rgb = 190.0 + motif * -30.0 + st * -14.0 + g * 40.0
            return grey((np.dstack([rgb, rgb, rgb]), 0.5 + g * 0.2, 0.15, 0.04, 0.5))
        case "wall_tile":
            return tiles(seed, (214, 220, 216), (160, 164, 160), 21.33, gloss=0.7)
        case "wall_wood":
            g = grain("Wood066", seed)
            pan = ((X % 32) < 1.5).astype(np.float32)
            rgb = l7.tint((150, 108, 70), (110, 76, 50), pfbm(S, seed + 2, 3)) * (1.0 + g[..., None] * 0.25)
            return rgb * (1 - pan[..., None] * 0.4), 0.5 + g * 0.2 - pan * 0.2, 0.4, 0.04, 0.3
        case "ceiling_tile":
            f = plain(seed, (218, 216, 206), (196, 194, 186), "Paper001", 0.2, 0.08, 0.7)
            pits = (pfbm(S, seed + 4, 2, grids=(64, 128)) > 0.7).astype(np.float32)
            rgb, h, sm, f0, por = joints(f, 64, 2.0, 0.65)
            return rgb * (1 - pits[..., None] * 0.15), h - pits * 0.1, sm, f0, por
        case "ceiling_raw":
            return plain(seed, (140, 140, 134), (112, 112, 108), "Concrete019", 0.35, 0.15, 0.5)
        case "core_wall":
            return dirty(plain(seed, (184, 182, 172), (156, 154, 146), "PaintedPlaster017", 0.2, 0.2), seed + 9, amount=0.25)
        case "partition_glass":
            return glass(seed, (196, 206, 210), 70, sky=False, frame=(120, 122, 124))
        case "column":
            return plain(seed, (176, 174, 166), (146, 144, 138), "Concrete034", 0.3, 0.2)
        case "stair_landing" | "stairs_concrete":
            f = plain(seed, (156, 154, 148), (126, 124, 118), "Concrete019", 0.3, 0.25)
            nose = ((Y % 128) < 6).astype(np.float32)
            rgb, h, sm, f0, por = f
            return rgb * (1 - nose[..., None] * 0.3), h, sm, f0, por
        case "window":
            return glass(seed, (110, 130, 140), 120, frame=(200, 198, 190))
        case "window_old":
            rgba, *rest = glass(seed, (70, 74, 70), 200, sky=False, frame=(96, 90, 80))
            d = l7.stain(seed + 5)
            rgba[..., :3] = rgba[..., :3] * (1 - d[..., None] * 0.4)
            return (rgba, *rest)
        case "curtain_blue":
            return glass(seed, (78, 112, 150), 205, frame=(58, 64, 72))
        case "curtain_green":
            return glass(seed, (80, 128, 120), 205, frame=(58, 64, 72))
        case "curtain_grey":
            return glass(seed, (110, 118, 126), 205, frame=(70, 74, 78))
        case "door_office_bottom" | "door_office_top":
            g = grain("Wood066", seed)
            rgb = l7.tint((170, 130, 92), (132, 98, 68), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.2)
            if name.endswith("bottom"):
                knob = np.hypot(X - 108, Y - 8) < 5
                rgb = np.where(knob[..., None], np.array((196, 196, 190), np.float32), rgb)
            return rgb, 0.5 + g * 0.2, 0.35, 0.04, 0.3
        case "door_apartment_bottom" | "door_apartment_top":
            rgb, h, sm, f0, por = painted(seed, (120, 92, 76), (96, 72, 60))
            inset = (X > 18) & (X < 110) & (((Y > 12) & (Y < 60)) | ((Y > 68) & (Y < 118)))
            rgb = np.where(inset[..., None], rgb * 0.88, rgb)
            if name.endswith("top"):
                hole = np.hypot(X - 64, Y - 36) < 3
                rgb = np.where(hole[..., None], np.array((180, 160, 90), np.float32), rgb)
            return rgb, np.where(inset, 0.4, 0.6), sm, f0, por
        case "door_fire_bottom" | "door_fire_top":
            rgb, h, sm, f0, por = painted(seed, (150, 60, 52), (118, 46, 40))
            if name.endswith("bottom"):
                bar = (Y > 100) & (Y < 108) & (X > 16) & (X < 112)
                rgb = np.where(bar[..., None], np.array((180, 180, 176), np.float32), rgb)
            else:
                win = (X > 44) & (X < 84) & (Y > 20) & (Y < 70)
                rgb = np.where(win[..., None], np.array((60, 70, 74), np.float32), rgb)
            return rgb, h, sm, f0, por
        case "door_glass_bottom" | "door_glass_top":
            rgba, *rest = glass(seed, (110, 130, 140), 120, frame=(64, 66, 68))
            frame = (X < 10) | (X >= S - 10) | ((Y > 118) if name.endswith("bottom") else (Y < 10))
            rgba = np.where(frame[..., None], np.array((64, 66, 68, 255), np.float32), rgba)
            return (rgba, *rest)
        case "elevator_door":
            rgb, h, sm, f0, por = metal(seed, (176, 178, 178), (140, 142, 142), "Metal032", 0.75, 0.9)
            seam = (np.abs(X - 64) < 1.5) | (X < 4) | (X >= S - 4)
            return np.where(seam[..., None], rgb * 0.4, rgb), np.where(seam, 0.2, h), sm, f0, por
        case "elevator_panel":
            rgb, h, sm, f0, por = metal(seed, (170, 170, 168), (140, 140, 138), "Metal032", 0.7, 0.9)
            btn = (np.hypot(X - 64, Y - 44) < 10) | (np.hypot(X - 64, Y - 84) < 10)
            return np.where(btn[..., None], np.array((240, 210, 120), np.float32), rgb), h, sm, f0, por
        case "shaft":
            return plain(seed, (96, 96, 94), (70, 70, 70), "Concrete034", 0.3, 0.1)
        case "light_panel" | "light_panel_glow":
            return light_panel(seed, True)
        case "light_tube_dark":
            return light_panel(seed, False)
        case "street_lamp_pole" | "traffic_pole" | "bollard" | "railing" | "fence_metal" | "scaffold" | "ladder":
            base = {"street_lamp_pole": (70, 74, 72), "traffic_pole": (86, 86, 82), "bollard": (58, 60, 62), "railing": (90, 94, 96),
                    "fence_metal": (130, 132, 130), "scaffold": (150, 124, 60), "ladder": (110, 110, 106)}[name]
            return painted(seed, base, tuple(int(c * 0.75) for c in base))
        case "street_lamp_head":
            n = pfbm(S, seed, 3)
            mid = 1.0 - np.clip(np.hypot(X - 64, Y - 64) / 70, 0, 1)
            return l7.tint((236, 214, 160), (255, 240, 200), mid + n * 0.1), 0.5, 0.9, 0.04, 0.0, 1.0
        case "traffic_light":
            rgb, h, sm, f0, por = painted(seed, (44, 46, 44), (30, 32, 30))
            for cy, col in ((24, (200, 40, 30)), (64, (60, 50, 20)), (104, (30, 60, 40))):
                lamp = np.hypot(X - 64, Y - cy) < 14
                rgb = np.where(lamp[..., None], np.array(col, np.float32), rgb)
            em = (np.hypot(X - 64, Y - 24) < 14).astype(np.float32)
            return rgb, h, sm, f0, por, em
        case "rail_track":
            f = plain(seed, (96, 86, 74), (70, 62, 54), "Gravel022", 0.5, 0.1)
            rgb, h, sm, f0, por = f
            ties = ((Y % 32) < 10).astype(np.float32)
            rails = ((np.abs(X - 30) < 4) | (np.abs(X - 98) < 4)).astype(np.float32)
            rgb = rgb * (1 - ties[..., None] * 0.3) + ties[..., None] * np.array((90, 70, 52), np.float32) * 0.3
            rgb = np.where(rails[..., None] > 0, np.array((130, 120, 112), np.float32), rgb)
            return rgb, h, sm, f0, por
        case "roof_gravel":
            return plain(seed, (128, 124, 116), (96, 92, 86), "Gravel022", 0.6, 0.1, 0.7, 0.6)
        case "roof_tar":
            return plain(seed, (58, 58, 58), (40, 40, 42), "Concrete019", 0.3, 0.35, 0.2)
        case "water_tank":
            g = grain("Wood049", seed)
            st = ((X % 16) < 1.5).astype(np.float32)
            hoop = ((Y % 42) < 3).astype(np.float32)
            rgb = l7.tint((116, 92, 66), (84, 66, 48), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.2)
            rgb = rgb * (1 - st[..., None] * 0.35)
            rgb = np.where(hoop[..., None] > 0, np.array((60, 58, 56), np.float32), rgb)
            return rgb, 0.5, 0.2, 0.04, 0.4
        case "ac_unit":
            rgb, h, sm, f0, por = metal(seed, (184, 182, 174), (150, 148, 142), "PaintedMetal004", 0.4, 0.3)
            fan = np.hypot(X - 64, Y - 64) < 44
            blades = fan & (np.sin(np.arctan2(Y - 64, X - 64) * 5) > 0.3)
            rgb = np.where(fan[..., None], rgb * 0.45, rgb)
            return np.where(blades[..., None], rgb * 1.6, rgb), h, sm, f0, por
        case "vent":
            rgb, h, sm, f0, por = metal(seed, (150, 150, 146), (116, 116, 112), "Metal049A", 0.4, 0.8)
            slat = ((Y % 12) < 4).astype(np.float32)
            return rgb * (1 - slat[..., None] * 0.5), h - slat * 0.3, sm, f0, por
        case "manhole":
            rgb, h, sm, f0, por = metal(seed, (70, 66, 62), (50, 48, 46), "Rust004", 0.3, 0.6)
            r = np.hypot(X - 64, Y - 64)
            lid = r < 60
            pat = lid & ((np.abs((X - 64) % 16) < 3) | (np.abs((Y - 64) % 16) < 3))
            out = asphalt(seed)[0]
            rgb = np.where(lid[..., None], rgb, out)
            return np.where(pat[..., None], rgb * 0.7, rgb), np.where(pat, 0.3, 0.6), sm, f0, por
        case "neon":
            n = pfbm(S, seed, 3)
            tube = (np.abs((Y % 32) - 16) < 4).astype(np.float32)
            rgb = l7.tint((255, 90, 170), (255, 160, 210), n * 0.3) * tube[..., None] + (1 - tube[..., None]) * 30
            return rgb, 0.5, 0.8, 0.04, 0.0, tube
        case "exit_button":
            rgb, h, sm, f0, por = metal(seed, (150, 152, 150), (118, 120, 118), "Metal032", 0.6, 0.9)
            btn = np.hypot(X - 64, Y - 32) < 12
            return np.where(btn[..., None], np.array((220, 60, 50), np.float32), rgb), h, sm, f0, por
        case "exit_arcade":
            rgb, h, sm, f0, por = painted(seed, (40, 36, 60), (26, 24, 40))
            screen = (X > 20) & (X < 108) & (Y > 16) & (Y < 70)
            band = ((X // 16) % 2 == 0) & (Y > 96)
            rgb = np.where(band[..., None], np.array((200, 60, 140), np.float32), rgb)
            rgb = np.where(screen[..., None], np.array((90, 200, 170), np.float32), rgb)
            return rgb, h, sm, f0, por, screen.astype(np.float32)
        case "exit_poster":
            n = pfbm(S, seed, 3)
            rgb = l7.tint((222, 210, 180), (196, 184, 156), n)
            band = (Y > 10) & (Y < 34)
            star = np.hypot(X - 64, Y - 76) < 26
            rgb = np.where(band[..., None], np.array((150, 40, 36), np.float32), rgb)
            rgb = np.where(star[..., None], np.array((40, 56, 100), np.float32), rgb)
            return rgb, 0.5, 0.2, 0.04, 0.5
        case "exit_sign":
            rgb, h, sm, f0, por = painted(seed, (40, 96, 62), (30, 72, 48))
            arrow = (np.abs(Y - 64) < 10) & (X > 20) & (X < 90) | ((X >= 90) & (np.abs(Y - 64) < (118 - X)))
            return np.where(arrow[..., None], np.array((236, 236, 226), np.float32), rgb), h, sm, f0, por
        case "exit_timetable":
            rgb, h, sm, f0, por = painted(seed, (220, 222, 218), (190, 192, 188))
            grid = ((X % 21) < 2) | ((Y % 16) < 2)
            marks = (((X % 21) - 11) ** 2 + ((Y % 16) - 9) ** 2) < 9
            rgb = np.where(grid[..., None], rgb * 0.6, rgb)
            return np.where(marks[..., None], np.array((40, 40, 44), np.float32), rgb), h, sm, f0, por
        case "exit_valve":
            return painted(seed, (176, 44, 36), (130, 30, 26))
        case "exit_bus":
            rgb, h, sm, f0, por = painted(seed, (36, 84, 160), (26, 62, 120))
            bus = (X > 30) & (X < 98) & (Y > 40) & (Y < 80)
            return np.where(bus[..., None], np.array((236, 236, 226), np.float32), rgb), h, sm, f0, por
        case "billboard":
            n = pfbm(S, seed, 3, grids=(2, 4, 8))
            bands = (Y // 32).astype(int) % 3
            cols = np.array([(206, 72, 58), (236, 220, 196), (60, 92, 150)], np.float32)
            rgb = cols[bands] * (0.8 + n[..., None] * 0.3)
            fade = l7.streaks(seed + 3)
            return rgb * (1 - fade[..., None] * 0.3) + fade[..., None] * 40, 0.5, 0.3, 0.04, 0.3
        case "billboard_alt":
            n = pfbm(S, seed, 3, grids=(2, 4, 8))
            diag = (((X + Y) // 24).astype(int)) % 3
            cols = np.array([(46, 130, 128), (234, 192, 92), (44, 52, 74)], np.float32)
            rgb = cols[diag] * (0.82 + n[..., None] * 0.25)
            box = (X > 18) & (X < 110) & (Y > 24) & (Y < 104)
            rgb = np.where(box[..., None], np.array((244, 238, 224), np.float32) * (0.85 + n[..., None] * 0.2), rgb)
            stripe = box & (Y > 54) & (Y < 72)
            return np.where(stripe[..., None], np.array((196, 62, 54), np.float32), rgb), 0.5, 0.35, 0.04, 0.2
        case "billboard_glitch":
            rng = np.random.default_rng(seed)
            strips = rng.integers(0, 4, (S // 8, S // 16))
            cols = np.array([(26, 26, 30), (190, 210, 200), (150, 40, 120), (60, 180, 170)], np.float32)
            rgb = np.repeat(np.repeat(cols[strips], 8, axis=0), 16, axis=1)
            rgb = rgb * (0.75 + pfbm(S, seed + 2, 3)[..., None] * 0.4)
            return rgb, 0.5, 0.4, 0.04, 0.2
        case "painting_1790":
            # An original wash study of a desert tomb city (after the W10 reference's layout, redrawn): a pale sky over
            # most of the canvas, a slender minaret left of centre, a big ribbed dome beside it, low ruined walls along
            # the horizon, small domes far off right, light sand with a few dark figures, a thin dark frame
            n = pfbm(S, seed, 4, grids=(4, 8, 16, 32))
            sky = l7.tint((222, 222, 214), (196, 198, 192), Y / S * 1.2) * (0.97 + n[..., None] * 0.06)
            sand = l7.tint((226, 210, 176), (196, 176, 138), n * 0.8 + (Y - 92) / 64)
            stone = l7.tint((196, 166, 124), (150, 120, 86), n)
            shade = l7.tint((150, 124, 94), (112, 90, 66), n)
            horizon = 92 + np.sin(X * 0.11) * 1.5
            rgb = np.where((Y > horizon)[..., None], sand, sky)
            # ruined walls left and right along the horizon, broken tops
            wall_top = 84 + ((X * 7 // 9) % 5) - np.where((X % 23) < 4, 6, 0)
            walls = ((X < 34) | (X > 74)) & (Y > wall_top) & (Y <= horizon + 1)
            rgb = np.where(walls[..., None], stone, rgb)
            # the mosque: a block, the big dome over it, the minaret beside
            body = (X > 34) & (X < 70) & (Y > 70) & (Y <= horizon + 1)
            dome = (np.hypot((X - 52) / 13.0, (Y - 70) / 15.0) < 1) & (Y <= 70)
            drum = (X > 40) & (X < 64) & (Y > 66) & (Y <= 72)
            ribs = dome & ((X % 3) == 0)
            tower = (np.abs(X - 28) <= 2 + (Y > 60)) & (Y > 18) & (Y <= horizon)
            balcony = (np.abs(X - 28) <= 4) & ((np.abs(Y - 40) <= 1) | (np.abs(Y - 58) <= 1))
            cap = (np.hypot(X - 28, Y - 18) < 3) | ((np.abs(X - 28) < 1) & (Y > 11) & (Y < 18))
            for m in (body, drum, dome, tower, balcony, cap):
                rgb = np.where(m[..., None], stone, rgb)
            rgb = np.where((ribs | ((X > 34) & (X < 70) & (Y > 70) & ((X % 9) < 2) & (Y < 86)))[..., None], shade, rgb)
            # far tombs: small domes right, washed out
            for cx, r in ((90, 5), (101, 4), (112, 6)):
                far = (np.hypot(X - cx, (Y - 86) * 1.2) < r) & (Y <= 88)
                rgb = np.where(far[..., None], l7.tint((206, 192, 168), (186, 172, 150), n), rgb)
            # a few figures on the sand
            for fx, fy in ((70, 104), (74, 105), (96, 110)):
                fig = (np.abs(X - fx) <= 1) & (Y >= fy - 3) & (Y <= fy)
                rgb = np.where(fig[..., None], np.array((70, 56, 46), np.float32), rgb)
            frame = (X < 4) | (X >= S - 4) | (Y < 4) | (Y >= S - 4)
            rgb = np.where(frame[..., None], np.array((60, 46, 32), np.float32) * (0.85 + n[..., None] * 0.3), rgb)
            return rgb, np.where(frame, 0.8, 0.45), 0.25, 0.04, 0.4
        case "car_sedan":
            return painted(seed, (66, 86, 114), (48, 62, 84))
        case "car_taxi":
            rgb, h, sm, f0, por = painted(seed, (214, 168, 46), (172, 130, 32))
            chk = (np.abs(Y - 64) < 8) & (((X // 8 + Y // 8) % 2) == 0)
            return np.where(chk[..., None], np.array((24, 24, 26), np.float32), rgb), h, sm, f0, por
        case "car_van":
            return painted(seed, (212, 210, 202), (176, 174, 166))
        case "car_wheel":
            r = np.hypot(X - 64, Y - 64)
            tire = (r < 54) & (r > 24)
            rim = r <= 24
            rgb = np.full((S, S, 3), 30.0, np.float32)
            rgb = np.where(tire[..., None], np.array((24, 24, 26), np.float32), rgb)
            rgb = np.where(rim[..., None], np.array((168, 170, 174), np.float32), rgb)
            return rgb, 0.5, 0.3, 0.04, 0.2
        case "car_glass":
            n = pfbm(S, seed, 3)
            return l7.tint((42, 54, 64), (24, 32, 40), n), 0.5, 0.92, 0.04, 0.0
        case "cobble":
            return tiles(seed, (130, 126, 118), (80, 78, 72), 21.33, "Rock030", 0.2, 0.25)
        case "unrendered":
            n = pfbm(S, seed, 2, grids=(4, 8))
            return l7.tint((128, 128, 128), (122, 122, 122), n * 0.2), 0.5, 0.0, 0.04, 0.0
        case "sand":
            return plain(seed, (196, 178, 138), (160, 144, 110), "Ground054", 0.3, 0.1, 0.8)
        case "pillar_end":
            return plain(seed, (170, 168, 160), (140, 138, 132), "Concrete034", 0.3, 0.2)
    raise KeyError(name)


# ------------------------------------------------------------------ writing

def save(name, fields):
    rgb, h, sm, f0, por, *em = fields
    em = em[0] if em else 0.0
    h = np.broadcast_to(np.asarray(h, np.float32), (S, S))
    if rgb.shape[-1] == 4:
        l7.save_pbr_rgba(name, rgb, h, sm, f0, por, em)
    else:
        l7.save_pbr(name, rgb, h, sm, f0, por, em)


def item(name, model=None):
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": model or tex(name)}})


def item_tinted(name, model=None):
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": model or tex(name),
                                            "tints": [{"type": "minecraft:constant", "value": -6250336}]}})


def self_drop(name, half=False):
    table = LOOT / f"{name}.json"
    if table.exists():
        return
    cond = [{"condition": "minecraft:survives_explosion"}]
    if half:
        cond.append({"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}", "properties": {"half": "lower"}})
    dump(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
                                                       "conditions": cond}], "random_sequence": f"noclip_backrooms:blocks/{name}"})


def face_box(lo, hi, texture="#all", tint=False, faces=("north", "south", "east", "west", "up", "down")):
    f = {}
    for side in faces:
        d = {"texture": texture, "cullface": side} if _on_edge(lo, hi, side) else {"texture": texture}
        if tint:
            d["tintindex"] = 0
        f[side] = d
    return {"from": lo, "to": hi, "faces": f}


def _on_edge(lo, hi, side):
    return {"north": lo[2] == 0, "south": hi[2] == 16, "west": lo[0] == 0, "east": hi[0] == 16, "down": lo[1] == 0, "up": hi[1] == 16}[side]


def model(name, textures_, elements, render=None, parent="minecraft:block/block"):
    m = {"parent": parent, "textures": textures_, "elements": elements}
    if render:
        m["render_type"] = render
    dump(MODELS / f"{name}.json", m)


def facing_states(name, mdl, extra=""):
    variants = {}
    for facing, y in FACING_Y.items():
        v = {"model": tex(mdl)}
        if y:
            v["y"] = y
        variants[f"facing={facing}{extra}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})


def cube(name, render=None):
    m = {"parent": "minecraft:block/cube_all", "textures": {"all": tex(name)}}
    if render:
        m["render_type"] = render
    dump(MODELS / f"{name}.json", m)
    dump(STATES / f"{name}.json", {"variants": {"": {"model": tex(name)}}})
    item(name)


def tinted(name):
    t = tex(name)
    model(name, {"all": t, "particle": t}, [face_box([0, 0, 0], [16, 16, 16], tint=True)])
    dump(STATES / f"{name}.json", {"variants": {"": {"model": tex(name)}}})
    item_tinted(name)


def pillar(name, side, end):
    dump(MODELS / f"{name}.json", {"parent": "minecraft:block/cube_column", "textures": {"side": tex(side), "end": tex(end)}})
    dump(MODELS / f"{name}_horizontal.json", {"parent": "minecraft:block/cube_column_horizontal", "textures": {"side": tex(side), "end": tex(end)}})
    dump(STATES / f"{name}.json", {"variants": {
        "axis=y": {"model": tex(name)}, "axis=z": {"model": tex(name + "_horizontal"), "x": 90},
        "axis=x": {"model": tex(name + "_horizontal"), "x": 90, "y": 90}}})
    item(name)


def plant(name):
    dump(MODELS / f"{name}.json", {"parent": "minecraft:block/cross", "textures": {"cross": tex(name)}, "render_type": "minecraft:cutout"})
    dump(STATES / f"{name}.json", {"variants": {"": {"model": tex(name)}}})
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": "minecraft:item/generated"}})
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": tex(name)}})


def stairs(name, texture):
    t = {"bottom": tex(texture), "top": tex(texture), "side": tex(texture)}
    for kind in ("", "_inner", "_outer"):
        dump(MODELS / f"{name}{kind}.json", {"parent": f"minecraft:block/{kind[1:] + '_' if kind else ''}stairs", "textures": t})
    rot = {"east": 0, "south": 90, "west": 180, "north": 270}
    variants = {}
    for facing, y in rot.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                mdl = name + ("_inner" if shape.startswith("inner") else "_outer" if shape.startswith("outer") else "")
                yy = y
                if half == "bottom" and shape.endswith("left"):
                    yy -= 90
                if half == "top" and shape.endswith("right"):
                    yy += 90
                v = {"model": tex(mdl)}
                if half == "top":
                    v["x"] = 180
                if yy % 360:
                    v["y"] = yy % 360
                if half == "top" or yy % 360:
                    v["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})
    item(name)


def door(name, render):
    for half in ("bottom", "top"):
        for side in ("left", "right"):
            for op in ("", "_open"):
                m = {"parent": f"minecraft:block/door_{half}_{side}{op}",
                     "textures": {"bottom": tex(name + "_bottom"), "top": tex(name + "_top")}}
                if render:
                    m["render_type"] = render
                dump(MODELS / f"{name}_{half}_{side}{op}.json", m)
    closed = {"east": 0, "south": 90, "west": 180, "north": 270}
    open_l = {"east": 90, "south": 180, "west": 270, "north": 0}
    open_r = {"east": 270, "south": 0, "west": 90, "north": 180}
    variants = {}
    for facing in closed:
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for op in ("false", "true"):
                    v = {"model": tex(f"{name}_{part}_{hinge}{'_open' if op == 'true' else ''}")}
                    r = (open_l if hinge == "left" else open_r)[facing] if op == "true" else closed[facing]
                    if r:
                        v["y"] = r
                    variants[f"facing={facing},half={half},hinge={hinge},open={op}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})
    item(name, tex(f"{name}_bottom_left"))


# shapes of the facing/rail/light blocks, north-facing boxes: [(from, to)]
SHAPES = {
    # Level 11's exit things (Level11ExitBlock), drawn facing north
    "exit_button": [([7, 0, 7], [9, 10, 9]), ([5, 10, 6], [11, 16, 10])],
    "exit_arcade": [([2, 0, 3], [14, 16, 15]), ([3, 9, 2], [13, 15, 3])],
    "exit_poster": [([1, 3, 13], [15, 16, 15]), ([2, 0, 13.5], [3, 3, 14.5]), ([13, 0, 13.5], [14, 3, 14.5])],
    "exit_sign": [([7, 0, 7], [9, 16, 9]), ([2, 10, 6.5], [14, 15, 7])],
    "exit_timetable": [([5, 0, 10], [11, 16, 13])],
    "exit_valve": [([6, 0, 6], [10, 9, 10]), ([3, 9, 7], [13, 10, 9]), ([7.5, 5, 3], [8.5, 13, 7]), ([4, 8.5, 4], [12, 9.5, 5])],
    "exit_bus": [([7, 0, 7], [9, 16, 9]), ([4, 11, 6.5], [12, 16, 7])],
    "railing": [([0, 0, 0], [2, 16, 2]), ([14, 0, 0], [16, 16, 2]), ([0, 14, 0], [16, 16, 2]), ([0, 7, 0.5], [16, 8, 1.5])],
    "fence_metal": [([0, 0, 0], [2, 16, 2]), ([14, 0, 0], [16, 16, 2]), ([2, 1, 0.75], [14, 15, 1.25])],
    "scaffold": [([0, 0, 0], [2, 16, 2]), ([14, 0, 0], [16, 16, 2]), ([0, 0, 14], [2, 16, 16]), ([14, 0, 14], [16, 16, 16]),
                 ([0, 14, 0], [16, 16, 16])],
    "bollard": [([5.5, 0, 5.5], [10.5, 12, 10.5])],
    "street_lamp_pole": [([6, 0, 6], [10, 16, 10])],
    "traffic_pole": [([6, 0, 6], [10, 16, 10])],
    "street_lamp_head": [([3, 8, 3], [13, 11, 13]), ([4, 11, 4], [12, 14, 12]), ([6, 14, 6], [10, 16, 10]), ([7, 0, 7], [9, 8, 9])],
    "traffic_light": [([4, 0, 4], [12, 16, 12]), ([3, 0, 3], [13, 0.5, 13])],
    "rail_track": [([0, 0, 0], [16, 2, 16])],
    "ladder": [([1, 0, 14], [15, 16, 15.5])],
    "billboard": [([0, 0, 14], [16, 16, 16])],
    "billboard_alt": [([0, 0, 14], [16, 16, 16])],
    "billboard_glitch": [([0, 0, 14], [16, 16, 16])],
    "painting_1790": [([0, 0, 14], [16, 16, 16])],
    "elevator_panel": [([4, 3, 15], [12, 13, 16])],
    "light_panel": [([2, 15, 2], [14, 16, 14])],
    "light_panel_glow": [([2, 15, 2], [14, 16, 14])],
}


def shaped(name, render=None, emissive=False):
    els = []
    for lo, hi in SHAPES[name[4:]]:
        e = face_box(lo, hi, "#all")
        if emissive:
            e["light_emission"] = 15
        els.append(e)
    model(name, {"all": tex(name), "particle": tex(name)}, els, render)
    facing_states(name, name)
    item(name)


ROAD = {"l11_lane_white", "l11_lane_yellow", "l11_crosswalk", "l11_road_mark"}


def road_cube(name):
    """Paint on top (drawn running north-south, turned by facing), plain asphalt round the sides."""
    faces = {s: {"texture": "#side", "cullface": s} for s in ("north", "south", "east", "west", "down")}
    faces["up"] = {"texture": "#top", "cullface": "up"}
    model(name, {"top": tex(name), "side": tex("l11_asphalt"), "particle": tex(name)},
          [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}])
    facing_states(name, name)
    item(name)


def facing_cube(name, front=None):
    t = {"all": tex(name), "front": tex(front or name), "particle": tex(name)}
    faces = {s: {"texture": "#front" if s == "north" else "#all", "cullface": s} for s in ("north", "south", "east", "west", "up", "down")}
    model(name, t, [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}])
    facing_states(name, name)
    item(name)


def car(name, van=False):
    """2x3x2 BigPropBlock vehicle (12 parts, north-facing): wheels, chassis, glass cabin, hood/trunk."""
    t = {"body": tex(name), "wheel": tex("car_wheel"), "glass": tex("car_glass"), "particle": tex(name)}
    for p in range(12):
        x = p % 2
        z = (p // 2) % 3
        y = p // 6
        x0, x1 = (2, 16) if x == 0 else (0, 14)
        z0 = 1 if z == 0 else 0
        z1 = 15 if z == 2 else 16
        els = []
        if y == 0:
            # wheel in outer corner of front (z=0) and rear (z=2)
            if z in (0, 2):
                wx0, wx1 = (1, 4) if x == 0 else (12, 15)
                wz0, wz1 = (3, 13)
                els.append(face_box([wx0, 0, wz0], [wx1, 7, wz1], "#wheel"))
            els.append(face_box([x0, 3, z0], [x1, 16, z1], "#body"))
        else:
            if z == 1:
                # cabin windows + roof
                els.append(face_box([x0 + 1, 0, 0], [x1 - 1, 10, 16], "#glass"))
                els.append(face_box([x0, 10, 0], [x1, 12, 16], "#body"))
            elif van:
                if z == 0:
                    els.append(face_box([x0, 0, 2], [x1, 10, 16], "#glass"))
                    els.append(face_box([x0, 10, 4], [x1, 12, 16], "#body"))
                else:
                    els.append(face_box([x0, 0, 0], [x1, 12, 15], "#body"))
            else:
                els.append(face_box([x0, 0, z0], [x1, 3, z1], "#body"))
        model(f"{name}_p{p}", t, els)
    variants = {}
    for facing, rot in FACING_Y.items():
        for p in range(12):
            v = {"model": tex(f"{name}_p{p}")}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},part={p}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})
    item(name, tex(f"{name}_p8"))


def main():
    names = []
    save("car_wheel", fields_for("car_wheel", 11901))
    save("car_glass", fields_for("car_glass", 11902))
    for i, (mat, shape) in enumerate(mats()):
        n = mat.lower()
        if shape in ("AIR", "WATER", "BED", "OUTPOST") or n == "bedrock":
            continue  # beds: tools/make_level11_props.py and tools/make_long_beds.py
        name = "l11_" + n
        seed = 11000 + i * 17
        names.append(name)
        if shape == "CAR":
            save(name, fields_for(n, seed))
            car(name, van=(n == "car_van"))
            self_drop(name)
            continue
        if shape == "DOOR":
            for half in ("bottom", "top"):
                save(name + "_" + half, fields_for(f"{n}_{half}", seed + (half == "top")))
            door(name, "minecraft:translucent" if n == "door_glass" else "minecraft:cutout")
            self_drop(name, half=True)
            continue
        if shape == "STAIRS":
            save(name, fields_for(n, seed))
            stairs(name, name)
            self_drop(name)
            continue
        if shape == "LEAVES":
            dead = n == "dead_leaves"
            save(name, leaves_rgba(seed, (120, 104, 76) if dead else (70, 110, 50), (84, 72, 56) if dead else (42, 74, 34), 0.5 if dead else 0.35))
            cube(name, "minecraft:cutout")
            self_drop(name)
            continue
        if shape == "PLANT":
            col = {"shrub": ((70, 110, 50), (40, 70, 30)), "dry_shrub": ((150, 128, 90), (106, 90, 64)),
                   "tall_grass": ((96, 136, 60), (60, 96, 40))}[n]
            save(name, plant_rgba(seed, *col, dry=n == "dry_shrub"))
            plant(name)
            self_drop(name)
            continue
        f = fields_for(n, seed)
        save(name, f)
        if shape == "TINTED":
            tinted(name)
        elif shape == "PILLAR":
            save(name + "_end", fields_for("pillar_end", seed + 3))
            pillar(name, name, name + "_end")
        elif shape == "GLASS":
            cube(name, "minecraft:translucent")
        elif shape in ("RAIL",):
            if n in SHAPES:
                shaped(name, "minecraft:cutout")
            else:
                facing_cube(name)
        elif shape == "LIGHT":
            if n in SHAPES:
                shaped(name, None, emissive=True)
            else:
                facing_cube(name)
        elif shape == "EXIT":
            shaped(name, "minecraft:cutout")
            (ITEMS / f"{name}.json").unlink(missing_ok=True)  # no item and no drop: part of the city
            (LOOT / f"{name}.json").unlink(missing_ok=True)
            continue
        elif shape == "FACING":
            if name in ROAD:
                road_cube(name)
            elif n in SHAPES:
                shaped(name, "minecraft:cutout")
            else:
                facing_cube(name)
            if n == "elevator_panel":  # no item and no drop: it is part of the lift
                (ITEMS / f"{name}.json").unlink(missing_ok=True)
                (LOOT / f"{name}.json").unlink(missing_ok=True)
                continue
        else:
            cube(name)
        self_drop(name)
    write_flat_items()
    print(f"{len(names)} Level 11 blocks written")


def write_flat_items():
    """64x64 procedural sprites, item models, and client item defs for B26 non-block items."""
    from PIL import Image, ImageDraw
    tex_dir = ASSETS / "textures/item"
    model_dir = ASSETS / "models/item"
    tex_dir.mkdir(parents=True, exist_ok=True)
    model_dir.mkdir(parents=True, exist_ok=True)

    # 1) l11_outpost_receipt: cream stamped slip with red stamp & blue lines
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle([12, 8, 52, 56], fill=(238, 232, 212, 255), outline=(92, 84, 70, 255), width=2)
    for y in (16, 22, 28, 34):
        d.line([18, y, 46, y], fill=(70, 102, 148, 255), width=2)
    d.ellipse([28, 36, 48, 52], outline=(182, 46, 46, 255), width=3)
    d.line([31, 44, 45, 44], fill=(182, 46, 46, 255), width=2)
    im.save(tex_dir / "l11_outpost_receipt.png")

    # 2) l11_stamped_coin: yellow plastic token with notched rim & '11'
    im2 = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d2 = ImageDraw.Draw(im2)
    d2.ellipse([10, 10, 54, 54], fill=(224, 178, 52, 255), outline=(140, 102, 22, 255), width=3)
    d2.ellipse([16, 16, 48, 48], outline=(248, 216, 104, 255), width=2)
    d2.rectangle([25, 22, 29, 42], fill=(116, 78, 16, 255))
    d2.rectangle([35, 22, 39, 42], fill=(116, 78, 16, 255))
    im2.save(tex_dir / "l11_stamped_coin.png")

    for name in ("l11_outpost_receipt", "l11_stamped_coin"):
        dump(model_dir / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"noclip_backrooms:item/{name}"}})
        dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}})


if __name__ == "__main__":
    main()
