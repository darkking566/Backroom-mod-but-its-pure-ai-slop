"""Level 7 furniture and props drawn as block models (props.BigPropBlock: one model per cell, rotated by facing),
plus the four-state fluorescent lamp. Each batch adds its props to PROPS / TEXTURES here; rerunning rewrites only
the l7_ prop files listed below (and writes a self-drop loot table only where none exists, which
tools/make_level_block_drops.py then turns into material drops or keeps).

64px labPBR textures (style rules: props are 64). Run from repo root:
  ~/miniconda3/python tools/make_level7_props.py   (needs numpy + PIL)
"""
import copy
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
REAL = ROOT / "src/main/resources/resourcepacks/realistic/assets/noclip_backrooms"
TEX = ASSETS / "textures/block/level7"
TEX_REAL = REAL / "textures/block/level7"
MODELS = ASSETS / "models/block/level7"
ITEM_MODELS = ASSETS / "models/item"
SHAPES_JSON = ROOT / "src/main/resources/data/noclip_backrooms/l7_prop_shapes.json"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
P = 64
MIN_THICK = 1.0 / 16.0
PROP_SHAPES: dict[str, list[list[float]]] = {}


def write_json(path: Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def fbm(seed: int, octaves: int = 4) -> np.ndarray:
    """Tileable value noise in 0..1 (wraps, so neighbouring cells of a piece have no seam)."""
    rng = np.random.default_rng(seed)
    acc = np.zeros((P, P), np.float32)
    amp, norm = 0.5, 0.0
    for o in range(octaves):
        g = 4 << o
        base = rng.random((g, g)).astype(np.float32)
        yy, xx = np.mgrid[0:P, 0:P] * (g / P)
        x0, y0 = xx.astype(int) % g, yy.astype(int) % g
        fx, fy = xx - np.floor(xx), yy - np.floor(yy)
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        x1, y1 = (x0 + 1) % g, (y0 + 1) % g
        v = (base[y0, x0] * (1 - fx) + base[y0, x1] * fx) * (1 - fy) + (base[y1, x0] * (1 - fx) + base[y1, x1] * fx) * fy
        acc += v * amp
        norm += amp
        amp *= 0.5
    return acc / norm


def save(name: str, rgb: np.ndarray, height: np.ndarray, smooth: float | np.ndarray, f0: float, emissive=None, mode: str = "RGB") -> None:
    TEX.mkdir(parents=True, exist_ok=True)
    TEX_REAL.mkdir(parents=True, exist_ok=True)
    img = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), mode=mode)
    img.save(TEX / f"{name}.png")
    img.save(TEX_REAL / f"{name}.png")
    h = np.clip(height, 0, 1).astype(np.float32)
    dx = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * 2.4
    dy = (np.roll(h, -1, 0) - np.roll(h, 1, 0)) * 2.4
    inv = 1.0 / np.sqrt(dx * dx + dy * dy + 1.0)
    n = np.dstack([(-dx * inv * 0.5 + 0.5) * 255, (-dy * inv * 0.5 + 0.5) * 255, np.full((P, P), 230.0),
                   np.clip(h * 255, 1, 255)]).astype(np.uint8)
    Image.fromarray(n, mode="RGBA").save(TEX_REAL / f"{name}_n.png")
    sm = np.broadcast_to(np.asarray(smooth, np.float32), (P, P))
    em = np.zeros((P, P)) if emissive is None else emissive
    s = np.dstack([sm * 255, np.full((P, P), f0 * 255), np.full((P, P), 40.0), np.clip(em * 254, 0, 254)]).astype(np.uint8)
    Image.fromarray(s, mode="RGBA").save(TEX_REAL / f"{name}_s.png")


# ---------------------------------------------------------------- textures

def wood(name, seed, base, dark=0.55, wet=0.0):
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    grain = 0.5 + 0.5 * np.sin((xx * 0.18 + n * 9.0) * 2 * np.pi / 3.2)
    tone = 0.78 + 0.22 * grain + 0.18 * (n - 0.5)
    stain = np.clip((fbm(seed + 7, 3) - 0.55) * 3.0, 0, 1) * wet  # water marks creeping up
    rgb = np.dstack([base[c] * tone * (1 - 0.35 * stain) for c in range(3)])
    save(name, rgb, 0.45 + 0.3 * grain, 0.25 + 0.3 * stain, 0.02)


def book_spines(name, seed):
    """Rows of cloth-bound spines, 16 px tall shelves; the covers sag and bleed from the damp."""
    rng = np.random.default_rng(seed)
    rgb = np.zeros((P, P, 3), np.float32)
    height = np.zeros((P, P), np.float32)
    palette = [(92, 38, 34), (40, 56, 70), (58, 72, 48), (110, 92, 58), (70, 44, 64), (128, 118, 96), (36, 36, 40)]
    n = fbm(seed + 3)
    for row in range(4):
        y0 = row * 16
        x = 0
        while x < P:
            w = min(int(rng.integers(3, 7)), P - x)
            top = y0 + int(rng.integers(1, 5))
            c = np.array(palette[int(rng.integers(len(palette)))], np.float32)
            rgb[top:y0 + 14, x:x + w] = c * (0.8 + 0.2 * rng.random())
            rgb[top + 3:top + 5, x:x + w] = c * 0.55 + 40  # faded title band
            height[top:y0 + 14, x:x + w] = 0.6
            rgb[top:y0 + 14, x + w - 1] *= 0.6  # gap between books
            x += w
        rgb[y0 + 14:y0 + 16] = (52, 38, 28)  # shelf board
        height[y0 + 14:y0 + 16] = 0.8
    mould = np.clip((fbm(seed + 9, 3) - 0.6) * 4, 0, 1)
    rgb = rgb * (0.85 + 0.3 * n[..., None]) * (1 - 0.3 * mould[..., None]) + mould[..., None] * np.array([20, 28, 18])
    save(name, rgb, height, 0.2, 0.02)


def metal(name, seed, base, rust_col=(96, 52, 34), rust=0.4, sm=0.5):
    n = fbm(seed)
    r = np.clip((fbm(seed + 11, 3) - (1 - rust)) * 3.0, 0, 1)
    rgb = np.dstack([(base[c] * (1 - r) + rust_col[c] * r) * (0.85 + 0.3 * n) for c in range(3)])
    save(name, rgb, 0.5 + 0.3 * n, sm * (1 - 0.6 * r), 0.75 * (1 - r))


def fabric(name, seed, base):
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    weave = 0.9 + 0.1 * np.sin(xx * np.pi) * np.sin(yy * np.pi)
    n = fbm(seed)
    damp = np.clip((fbm(seed + 5, 3) - 0.5) * 2.5, 0, 1)
    rgb = np.dstack([base[c] * weave * (0.8 + 0.3 * n) * (1 - 0.3 * damp) for c in range(3)])
    save(name, rgb, 0.4 + 0.2 * weave, 0.1 + 0.3 * damp, 0.02)


def tube(name, col, glow):
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    band = 0.85 + 0.15 * np.cos((yy / P - 0.5) * np.pi)
    grime = fbm(4242, 3)
    rgb = np.dstack([col[c] * band * (0.92 + 0.12 * grime) for c in range(3)])
    save(name, rgb, np.full((P, P), 0.5), 0.8, 0.04, emissive=np.full((P, P), glow) * band)


TEXTURES = [
    lambda: wood("l7_prop_dark_wood", 801, (78, 56, 40), wet=0.8),
    lambda: wood("l7_prop_veneer", 802, (122, 96, 66), wet=0.5),
    lambda: book_spines("l7_prop_book_spines", 803),
    lambda: fabric("l7_prop_seat_fabric", 804, (96, 86, 62)),
    lambda: metal("l7_prop_lamp_housing", 805, (150, 154, 150), rust=0.25, sm=0.55),
    lambda: tube("l7_lamp_tube_lit", (226, 240, 232), 1.0),
    lambda: tube("l7_lamp_tube_dying", (214, 190, 126), 0.55),
    lambda: tube("l7_lamp_tube_off", (120, 126, 124), 0.0),
    # B09 metal cabin
    lambda: metal("l7_prop_bunk_steel", 806, (70, 74, 78), rust=0.55, sm=0.45),
    lambda: fabric("l7_prop_mattress", 807, (112, 104, 84)),
    lambda: wood("l7_prop_crate_plank", 808, (104, 86, 60), wet=0.9),
    lambda: hatch("l7_hull_hatch", 809),
    # B10 islands and fortress
    lambda: wood("l7_prop_driftwood", 810, (150, 146, 136), wet=0.3),
    lambda: tar("l7_prop_tar", 811),
    lambda: ash("l7_prop_ash", 812),
    lambda: fabric("l7_prop_tar_rag", 813, (52, 44, 36)),
    # B13 twilight bones
    lambda: bone("l7_prop_bone", 814, (214, 206, 182)),
    lambda: bone("l7_prop_bone_stained", 815, (150, 150, 118), bitten=True),
    # B14 midnight floor
    lambda: fabric("l7_prop_rotten_fiber", 816, (66, 90, 56)),
    # B15 exits
    lambda: metal("l7_prop_buoy_paint", 817, (196, 92, 36), rust=0.5, sm=0.4),
    lambda: metal("l7_prop_buoy_white", 837, (206, 200, 186), rust=0.45, sm=0.4),
    lambda: metal("l7_prop_car_paint", 818, (70, 88, 96), rust=0.75, sm=0.35),
    lambda: metal("l7_prop_brass", 830, (176, 140, 64), rust=0.2, sm=0.6),
    # wreck refit: velvet, container steel, crystal drops, emergency lenses, the crew's wet paper
    lambda: fabric("l7_prop_velvet", 831, (118, 26, 30)),
    lambda: corrugated("l7_prop_container", 832, (52, 84, 104)),
    lambda: tube("l7_prop_crystal", (214, 226, 230), 0.7),
    lambda: tube("l7_emergency_lens_green", (46, 196, 92), 1.0),
    lambda: tube("l7_emergency_lens_red", (214, 44, 32), 1.0),
    lambda: tube("l7_emergency_lens_dim_green", (34, 120, 62), 0.45),
    lambda: tube("l7_emergency_lens_dim_red", (130, 34, 26), 0.45),
    lambda: tube("l7_emergency_lens_off", (40, 44, 42), 0.0),
    lambda: fabric("l7_prop_wet_paper", 833, (196, 190, 168)),
    # Batch B shipwreck & exterior props
    lambda: barnacle_tex("l7_prop_barnacle", 834),
    lambda: porthole_glass_tex("l7_prop_porthole_glass", 835),
    lambda: metal("l7_prop_chrome", 836, (158, 164, 170), rust_col=(62, 46, 38), rust=0.22, sm=0.76),
    # Sideways rescue boat (matches l7_inflatable_raft palette)
    lambda: boat_orange("l7_prop_boat_orange", 841),
    lambda: fabric("l7_prop_boat_trim", 842, (32, 32, 34)),
]


def boat_orange(name, seed):
    """Faded rescue-orange inflatable rubber with seam lines and grey repair patches (matches l7_inflatable_raft)."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    rgb = np.dstack([196 * (0.80 + 0.25 * n), 92 * (0.80 + 0.25 * n), 42 * (0.80 + 0.25 * n)])
    seam = ((yy % 16) == 0) | ((yy % 16) == 15)
    rgb[seam] *= 0.78
    rng = np.random.default_rng(seed + 1)
    for _ in range(5):
        px, py = int(rng.integers(6, P - 10)), int(rng.integers(6, P - 8))
        patch = (np.abs(xx - px) <= 4) & (np.abs(yy - py) <= 2)
        rgb[patch] = (112, 112, 106)
    save(name, rgb, 0.50 + 0.20 * n - 0.12 * seam, 0.35, 0.04)


def barnacle_tex(name, seed):
    """Calcified pale grey-ochre barnacle shell with cold cyan bioluminescent tips."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    tip = np.clip((1.0 - yy / (P * 0.45)), 0, 1) * np.clip((fbm(seed + 1, 3) - 0.35) * 2.5, 0, 1)
    shell = np.dstack([166 - 40 * n + 20 * np.sin(xx * 0.8), 160 - 36 * n + 20 * np.sin(xx * 0.8), 146 - 30 * n])
    glow = np.array([96.0, 224.0, 196.0])
    rgb = shell * (1 - tip[..., None]) + glow * tip[..., None]
    save(name, rgb, 0.45 + 0.4 * n, 0.25 + 0.4 * tip, 0.04, emissive=tip * 0.85)


def porthole_glass_tex(name, seed):
    """Thick murky sea-tinted porthole glass with a salt-crust ring."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    r = np.hypot(xx - 31.5, yy - 31.5) / 31.5
    salt = np.clip((r - 0.68) * 3.0, 0, 1) * np.clip(n * 1.4, 0, 1)
    rgb = np.dstack([np.full((P, P), 42.0) + 110 * salt, np.full((P, P), 78.0) + 90 * salt, np.full((P, P), 88.0) + 80 * salt])
    alpha = np.clip(145 + 45 * salt + 18 * n, 120, 210)
    rgba = np.dstack([rgb, alpha])
    save(name, rgba, 0.4 + 0.3 * salt, 0.88 - 0.5 * salt, 0.04, mode="RGBA")


def corrugated(name, seed, base):
    """Shipping-container steel: vertical ribs every 4 px, paint gone to rust in runs from the top."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    rib = 0.5 + 0.5 * np.cos(xx * 2 * np.pi / 4)
    n = fbm(seed)
    run = np.clip((fbm(seed + 3, 3) * (1.2 - yy / P) - 0.45) * 3, 0, 1)
    rgb = np.dstack([(base[c] * (1 - run) + (110, 58, 32)[c] * run) * (0.8 + 0.2 * rib) * (0.9 + 0.2 * n) for c in range(3)])
    save(name, rgb, 0.4 + 0.4 * rib, 0.35 * (1 - run), 0.5 * (1 - run))


def tar(name, seed):
    """Glossy black tar with drips and trapped grit; very smooth (labPBR wet look)."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    drip = np.clip(np.sin(xx * 0.7 + n * 6) * 0.5 + 0.5, 0, 1) ** 6
    rgb = np.dstack([np.full((P, P), 14.0) + 16 * n + 10 * drip] * 3) * np.array([1.0, 1.02, 1.08])
    save(name, rgb, 0.4 + 0.4 * n + 0.2 * drip, 0.92 - 0.2 * n, 0.04)


def bone(name, seed, base, bitten=False):
    """Porous yellowed bone: pits, hairline cracks, and (bitten) deep gouges where something chewed it."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    rng = np.random.default_rng(seed)
    pits = rng.random((P, P)) > 0.97
    crack = np.clip(1 - np.abs(np.sin(xx * 0.35 + fbm(seed + 2, 3) * 9)) * 18, 0, 1)
    rgb = np.dstack([np.full((P, P), c, np.float32) for c in base]) * (0.82 + 0.3 * n[..., None])
    rgb *= 1 - 0.35 * crack[..., None]
    rgb[pits] *= 0.55
    height = 0.6 + 0.3 * n - 0.4 * crack - 0.3 * pits
    if bitten:
        gouge = np.clip(1 - np.abs(np.sin((xx + yy * 0.6) * 0.42)) * 7, 0, 1) * (fbm(seed + 4, 2) > 0.45)
        rgb *= 1 - 0.55 * gouge[..., None]
        height -= 0.5 * gouge
    save(name, rgb, height, 0.15 + 0.25 * n, 0.03)


def ash(name, seed):
    """Grey-white ash with charcoal stubs; a few embers still glow (emissive in _s)."""
    n = fbm(seed)
    rng = np.random.default_rng(seed)
    char = np.clip((fbm(seed + 1, 3) - 0.62) * 5, 0, 1)
    ember = (rng.random((P, P)) > 0.985) & (char > 0.3)
    rgb = np.dstack([150 - 80 * char, 146 - 80 * char, 140 - 80 * char]) * (0.8 + 0.3 * n[..., None])
    rgb[ember] = (230, 110, 40)
    save(name, rgb, 0.3 + 0.4 * char, 0.05, 0.02, emissive=ember.astype(np.float32))


def hatch(name, seed):
    """Round-cornered steel hatch with a hand wheel and a ring of rivets, rust bleeding from every rivet."""
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    n = fbm(seed)
    r = np.hypot(xx - 31.5, yy - 31.5)
    rust = np.clip((fbm(seed + 3, 3) - 0.45) * 3.0, 0, 1)
    base = np.dstack([(66 * (1 - rust) + 104 * rust) * (0.85 + 0.3 * n), (70 * (1 - rust) + 56 * rust) * (0.85 + 0.3 * n),
                      (72 * (1 - rust) + 38 * rust) * (0.85 + 0.3 * n)])
    height = 0.45 + 0.1 * n
    rim = (np.minimum(np.minimum(xx, 63 - xx), np.minimum(yy, 63 - yy)) < 4)
    base[rim] *= 0.7
    height = np.where(rim, 0.75, height)
    wheel = (np.abs(r - 15) < 2.2) | ((r < 15) & ((np.abs(xx - 31.5) < 1.6) | (np.abs(yy - 31.5) < 1.6)))
    base[wheel] = np.array([118, 40, 32]) * (0.8 + 0.3 * n[wheel, None])
    height = np.where(wheel, 0.95, height)
    for a in np.linspace(0, 2 * np.pi, 16, endpoint=False):
        cx, cy = 31.5 + 25 * np.cos(a), 31.5 + 25 * np.sin(a)
        dot = np.hypot(xx - cx, yy - cy) < 1.8
        base[dot] = (150, 146, 138)
        height = np.where(dot, 1.0, height)
        streak = (np.abs(xx - cx) < 1.2) & (yy > cy) & (yy < cy + 6)
        base[streak] = base[streak] * 0.6 + np.array([110, 52, 30]) * 0.4
    save(name, base, height, 0.4 * (1 - rust), 0.7)


# ---------------------------------------------------------------- models

def box(fr, to, tex, emit=0):
    e = {"from": fr, "to": to, "faces": {f: {"texture": f"#{tex}"} for f in ("north", "south", "east", "west", "up", "down")}}
    if emit:
        e["light_emission"] = emit
    return e


def tx(**names):
    t = {k: f"noclip_backrooms:block/level7/{v}" for k, v in names.items()}
    t.setdefault("particle", next(iter(t.values())))
    return t


def _snap(val: float, grid: float = 1.0 / 32.0) -> float:
    return round(round(val / grid) * grid, 4)


def _quantize_box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float,
                  grid: float = 1.0 / 32.0) -> tuple[float, float, float, float, float, float]:
    def fix_axis(a: float, b: float) -> tuple[float, float]:
        sa, sb = _snap(a, grid), _snap(b, grid)
        if sb < sa:
            sa, sb = sb, sa
        if sb - sa < MIN_THICK - 1e-6:
            mid = 0.5 * (sa + sb)
            sa = _snap(mid - 0.5 * MIN_THICK, grid)
            sb = _snap(sa + MIN_THICK, grid)
            if sb - sa < MIN_THICK - 1e-6:
                sb = round(sa + MIN_THICK, 4)
        return sa, sb

    nx0, nx1 = fix_axis(x0, x1)
    ny0, ny1 = fix_axis(y0, y1)
    nz0, nz1 = fix_axis(z0, z1)
    return (nx0, ny0, nz0, nx1, ny1, nz1)


def _rotate_point(pt: tuple[float, float, float], origin: tuple[float, float, float],
                  axis: str, angle_deg: float) -> tuple[float, float, float]:
    rad = math.radians(angle_deg)
    c, s = math.cos(rad), math.sin(rad)
    dx, dy, dz = pt[0] - origin[0], pt[1] - origin[1], pt[2] - origin[2]
    if axis == "x":
        rx, ry, rz = dx, dy * c - dz * s, dy * s + dz * c
    elif axis == "y":
        rx, ry, rz = dx * c + dz * s, dy, -dx * s + dz * c
    elif axis == "z":
        rx, ry, rz = dx * c - dy * s, dx * s + dy * c, dz
    else:
        rx, ry, rz = dx, dy, dz
    return (origin[0] + rx, origin[1] + ry, origin[2] + rz)


def _elem_aabb_px(elem: dict) -> tuple[float, float, float, float, float, float]:
    f, t = elem["from"], elem["to"]
    x0, y0, z0 = min(f[0], t[0]), min(f[1], t[1]), min(f[2], t[2])
    x1, y1, z1 = max(f[0], t[0]), max(f[1], t[1]), max(f[2], t[2])
    r = elem.get("rotation")
    if r and r.get("angle", 0) != 0:
        origin = tuple(r["origin"])
        axis, angle = r["axis"], float(r["angle"])
        corners = [_rotate_point((x, y, z), origin, axis, angle)
                   for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
        x0, y0, z0 = min(p[0] for p in corners), min(p[1] for p in corners), min(p[2] for p in corners)
        x1, y1, z1 = max(p[0] for p in corners), max(p[1] for p in corners), max(p[2] for p in corners)
    return (x0, y0, z0, x1, y1, z1)


def _extract_part_boxes(elems: list) -> list[list[float]]:
    raw = []
    for elem in elems:
        x0, y0, z0, x1, y1, z1 = (v / 16.0 for v in _elem_aabb_px(elem))
        raw.append(_quantize_box(x0, y0, z0, x1, y1, z1))
    unique = list(dict.fromkeys(raw))
    filtered = []
    for i, b in enumerate(unique):
        contained = False
        for j, other in enumerate(unique):
            if i == j:
                continue
            if (other[0] <= b[0] + 1e-6 and other[1] <= b[1] + 1e-6 and other[2] <= b[2] + 1e-6
                    and other[3] >= b[3] - 1e-6 and other[4] >= b[4] - 1e-6 and other[5] >= b[5] - 1e-6):
                contained = True
                break
        if not contained:
            filtered.append(b)
    if len(filtered) > 48:
        mn = [min(b[k] for b in filtered) for k in range(3)]
        mx = [max(b[k + 3] for b in filtered) for k in range(3)]
        filtered = [_quantize_box(mn[0], mn[1], mn[2], mx[0], mx[1], mx[2])]
    return [[round(v, 4) for v in b] for b in filtered] or [[0.0, 0.0, 0.0, 1.0, 1.0, 1.0]]


def _combined_item_elements(parts: list, size: tuple[int, int, int]) -> list:
    w, d, _ = size
    shifted = []
    for p, elems in enumerate(parts):
        gx, gz, gy = p % w, (p // w) % d, p // (w * d)
        off = (16 * gx, 16 * gy, 16 * gz)
        for elem in elems:
            el = copy.deepcopy(elem)
            el["from"] = [el["from"][i] + off[i] for i in range(3)]
            el["to"] = [el["to"][i] + off[i] for i in range(3)]
            if "rotation" in el:
                el["rotation"]["origin"] = [el["rotation"]["origin"][i] + off[i] for i in range(3)]
            shifted.append(el)
    bounds = [_elem_aabb_px(el) for el in shifted]
    mn = [min(b[i] for b in bounds) for i in range(3)]
    mx = [max(b[i + 3] for b in bounds) for i in range(3)]
    center = [(mn[i] + mx[i]) * 0.5 for i in range(3)]
    spans = [max(1e-3, mx[i] - mn[i]) for i in range(3)]
    scale = min(14.0 / spans[0], 14.0 / spans[1], 14.0 / spans[2], 1.0)
    def xform(pt):
        return [round(max(-16.0, min(32.0, 8.0 + (pt[i] - center[i]) * scale)), 3) for i in range(3)]
    for el in shifted:
        el["from"] = xform(el["from"])
        el["to"] = xform(el["to"])
        if "rotation" in el:
            el["rotation"]["origin"] = xform(el["rotation"]["origin"])
    return shifted


def big_prop(name: str, parts: list, textures: dict, keep: bool, size: tuple[int, int, int] = (1, 1, 1)) -> None:
    """One model per cell; multi-cell items get a combined scaled model. keep: the drop tool's KEEP list."""
    assert size[0] * size[1] * size[2] == len(parts), f"{name}: size {size} != {len(parts)} parts"
    variants = {}
    for p, elems in enumerate(parts):
        write_json(MODELS / f"{name}_p{p}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": elems})
        PROP_SHAPES[f"{name}_p{p}"] = _extract_part_boxes(elems)
    for p in range(12):  # BigPropBlock.PART runs 0..11; unused parts never exist but need a model
        for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            v = {"model": f"noclip_backrooms:block/level7/{name}_p{p if p < len(parts) else 0}"}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},part={p}"] = v
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": f"noclip_backrooms:block/level7/{name}_p0"})
    if len(parts) > 1:
        write_json(ITEM_MODELS / f"{name}.json",
                   {"parent": "minecraft:block/block", "textures": textures, "elements": _combined_item_elements(parts, size)})
        write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"}})
    else:
        write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}_p0"}})
    self_drop(name)


def self_drop(name: str) -> None:
    table = LOOT / f"{name}.json"
    if not table.exists():
        write_json(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{name}"})


def house_bookcase():
    """2x2x1 against the wall, front toward -Z when facing north; four shelves of solid paper 'books'."""
    t = tx(wood="l7_prop_dark_wood", books="l7_prop_book_spines")
    def cell(left, top):
        e = [box([0, 0, 8], [16, 16, 16], "wood"),  # back board
             box([0 if left else 15, 0, 2], [1 if left else 16, 16, 16], "wood"),  # outer side
             box([1 if left else 0, 1, 4], [16 if left else 15, 15, 8], "books"),  # book rows
             box([0, 0 if not top else 15, 2], [16, 1 if not top else 16, 16], "wood"),  # bottom / top board
             box([0, 7, 2], [16, 8, 16], "wood")]  # middle shelf
        if top:
            e.append(box([2 if left else 0, 15.5, 5], [5 if left else 3, 16, 7], "books"))  # a book left lying on top
        return e
    big_prop("l7_house_bookcase", [cell(True, False), cell(False, False), cell(True, True), cell(False, True)], t, keep=False, size=(2, 1, 2))


def coffee_table():
    """2x1x1 low table, veneer top with a swollen water ring, four legs."""
    t = tx(top="l7_prop_veneer", leg="l7_prop_dark_wood")
    def cell(left):
        lx = (1, 3) if left else (13, 15)
        return [box([0 if not left else 1, 6, 2], [16 if left else 15, 8, 14], "top"),
                box([lx[0], 0, 3], [lx[1], 6, 5], "leg"), box([lx[0], 0, 11], [lx[1], 6, 13], "leg"),
                box([0 if not left else 2, 2, 7], [16 if left else 14, 3, 9], "leg")]  # stretcher
    big_prop("l7_coffee_table", [cell(True), cell(False)], t, keep=True, size=(2, 1, 1))


def house_chair():
    """Wooden chair with a damp fabric seat; the back is on the +Z side, so a north-facing chair faces -Z."""
    t = tx(wood="l7_prop_dark_wood", seat="l7_prop_seat_fabric")
    e = [box([3, 0, 3], [5, 8, 5], "wood"), box([11, 0, 3], [13, 8, 5], "wood"),
         box([3, 0, 11], [5, 15, 13], "wood"), box([11, 0, 11], [13, 15, 13], "wood"),
         box([2.5, 8, 2.5], [13.5, 9.5, 13.5], "seat"),
         box([5, 10, 11.5], [11, 14.5, 12.5], "wood")]
    big_prop("l7_house_chair", [e], t, keep=True)


def fluorescent_lamp():
    """Two-tube ceiling fitting hanging on short chains; the tube faces glow (light_emission) by state."""
    name = "l7_fluorescent_lamp"
    housing = "noclip_backrooms:block/level7/l7_prop_lamp_housing"
    models = {}
    for key, tubetex, emit in (("lit", "l7_lamp_tube_lit", 15), ("dying", "l7_lamp_tube_dying", 9), ("off", "l7_lamp_tube_off", 0)):
        m = f"{name}_{key}"
        write_json(MODELS / f"{m}.json", {"parent": "minecraft:block/block",
                                          "textures": {"housing": housing, "tube": f"noclip_backrooms:block/level7/{tubetex}",
                                                       "particle": housing}, "elements": [
            box([1, 15, 5], [15, 16, 11], "housing"),
            box([2, 13.5, 5.5], [14, 15, 10.5], "housing"),
            box([2.5, 12.5, 6], [13.5, 13.5, 7.5], "tube", emit),
            box([2.5, 12.5, 8.5], [13.5, 13.5, 10], "tube", emit)]})
        models[key] = f"noclip_backrooms:block/level7/{m}"
    variants = {}
    for mode in ("lit", "broken", "flicker", "dying"):
        for on in ("true", "false"):
            key = {"lit": "lit", "dying": "dying", "broken": "off"}.get(mode, "lit" if on == "true" else "off")
            variants[f"mode={mode},on={on}"] = {"model": models[key]}
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": models["lit"]})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": models["lit"]}})
    self_drop(name)


def metal_bunk_bed():
    """One-cell model for tools/make_long_beds.py, which stretches it two long and cuts head and foot. Two decks
    in one cell (the cabin has three blocks of headroom); rusted angle-iron posts, stained mattresses."""
    t = tx(steel="l7_prop_bunk_steel", mat="l7_prop_mattress")
    e = [box([1, 0, 1], [3, 16, 3], "steel"), box([13, 0, 1], [15, 16, 3], "steel"),
         box([1, 0, 13], [3, 16, 15], "steel"), box([13, 0, 13], [15, 16, 15], "steel"),
         box([1, 3, 1], [15, 4, 15], "steel"), box([2, 4, 2], [14, 6, 14], "mat"),
         box([1, 10, 1], [15, 11, 15], "steel"), box([2, 11, 2], [14, 12.5, 14], "mat"),
         box([1, 14, 1], [2, 15, 15], "steel"), box([14, 14, 1], [15, 15, 15], "steel")]
    write_json(MODELS / "l7_metal_bunk_bed.json", {"parent": "minecraft:block/block", "textures": t, "elements": e})
    write_json(ASSETS / "items" / "l7_metal_bunk_bed.json",
               {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/level7/l7_metal_bunk_bed"}})
    self_drop("l7_metal_bunk_bed")


def folding_chair():
    """Steel folding chair, back on the +Z side; its seat sags."""
    t = tx(steel="l7_prop_bunk_steel", seat="l7_prop_mattress")
    e = [box([3, 0, 3], [4, 8, 4], "steel", ), box([12, 0, 3], [13, 8, 4], "steel"),
         box([3, 0, 12], [4, 14, 13], "steel"), box([12, 0, 12], [13, 14, 13], "steel"),
         box([3, 7, 3], [13, 8, 12], "seat"), box([3.5, 9.5, 12], [12.5, 13.5, 12.8], "steel"),
         box([3, 1, 7], [13, 1.8, 8], "steel")]
    big_prop("l7_folding_chair", [e], t, keep=True)


def cabin_bookshelf():
    """2x2x1 shelf knocked together from crate planks and steel angle; the same solid paper books."""
    t = tx(wood="l7_prop_crate_plank", steel="l7_prop_bunk_steel", books="l7_prop_book_spines")
    def cell(left, top):
        side = [0, 2] if left else [14, 16]
        e = [box([side[0], 0, 3], [side[1], 16, 5], "steel"), box([side[0], 0, 12], [side[1], 16, 14], "steel"),
             box([0, 0, 3], [16, 1.5, 14], "wood"), box([0, 7.5, 3], [16, 9, 14], "wood"),
             box([1 if left else 0, 1.5, 6], [16 if left else 15, 7.5, 11], "books"),
             box([1 if left else 0, 9, 6], [16 if left else 15, 14 if not top else 12, 11], "books")]
        if top:
            e.append(box([0, 14.5, 3], [16, 16, 14], "wood"))
        return e
    big_prop("l7_cabin_bookshelf", [cell(True, False), cell(False, False), cell(True, True), cell(False, True)], t, keep=False, size=(2, 1, 2))


def rickety_stairs():
    """Vanilla stair shapes in rusted hull plate (the 128 face texture)."""
    name, tex = "l7_rickety_stairs", "noclip_backrooms:block/level7/l7_rusted_hull_plate"
    for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        write_json(MODELS / f"{name}{suffix}.json", {"parent": f"minecraft:block/{parent}",
                                                     "textures": {"bottom": tex, "top": tex, "side": tex}})
    template = json.loads((ASSETS / "blockstates/station_stairs.json").read_text(encoding="utf-8"))
    text = json.dumps(template).replace("level0p1/station_stairs", f"level7/{name}")
    write_json(ASSETS / "blockstates" / f"{name}.json", json.loads(text))
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}"}})
    self_drop(name)


def hull_hatch():
    """Trapdoor shapes (minecraft template_trapdoor_*), turned by facing."""
    name = "l7_hull_hatch"
    tex = f"noclip_backrooms:block/level7/{name}"
    for part in ("bottom", "top", "open"):
        write_json(MODELS / f"{name}_{part}.json", {"parent": f"minecraft:block/template_trapdoor_{part}", "textures": {"texture": tex}})
    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for half in ("bottom", "top"):
            for opened in ("false", "true"):
                v = {"model": f"noclip_backrooms:block/level7/{name}_{'open' if opened == 'true' else half}"}
                if rot:
                    v["y"] = rot
                for powered in ("false", "true"):
                    for wl in ("false", "true"):
                        variants[f"facing={facing},half={half},open={opened},powered={powered},waterlogged={wl}"] = v
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}_bottom"}})
    self_drop(name)


def driftwood_pile():
    """Sea-bleached planks and a split oar heaped on the rock."""
    t = tx(wood="l7_prop_driftwood", dark="l7_prop_dark_wood")
    e = [box([1, 0, 3], [15, 2.5, 6], "wood", ), box([2, 0, 8], [14, 2, 11], "wood"),
         box([0, 2, 4], [13, 4, 6.5], "dark"), box([3, 2.5, 9], [16, 4.5, 11.5], "wood"),
         box([5, 4, 5], [7, 9, 7], "wood"), box([2, 4.5, 2], [10, 6, 3.5], "wood")]
    big_prop("l7_driftwood_pile", [e], t, keep=False)


def scrap_pile():
    """Rusted plates, a bent pipe and a buoy chain."""
    t = tx(steel="l7_prop_bunk_steel", plate="l7_prop_lamp_housing")
    e = [box([1, 0, 1], [11, 1.5, 10], "steel"), box([4, 1.5, 5], [15, 3, 14], "plate"),
         box([2, 1.5, 2], [5, 8, 5], "steel"), box([7, 3, 8], [9, 7, 15], "steel"),
         box([9, 0, 1], [15, 4, 4], "plate")]
    big_prop("l7_scrap_pile", [e], t, keep=False)


def campfire_ash():
    """A ring of blackened stones round grey ash and charred sticks; a few embers left."""
    t = tx(ash="l7_prop_ash", rock="l7_prop_tar", wood="l7_prop_dark_wood")
    e = [box([3, 0, 3], [13, 1, 13], "ash", 4),
         box([2, 0, 6], [4, 3, 10], "rock"), box([12, 0, 6], [14, 3, 10], "rock"),
         box([6, 0, 2], [10, 3, 4], "rock"), box([6, 0, 12], [10, 3, 14], "rock"),
         box([5, 1, 7], [11, 2.5, 8.5], "wood"), box([7, 1, 5], [8.5, 2.5, 11], "wood")]
    big_prop("l7_campfire_ash", [e], t, keep=False)


def stacked_wardrobe():
    """Two wardrobes stacked into the wall, doors nailed shut, tar in every seam."""
    t = tx(wood="l7_prop_dark_wood", tar="l7_prop_tar")
    low = [box([1, 0, 1], [15, 16, 15], "wood"), box([7.5, 1, 0.5], [8.5, 15, 1], "tar"), box([0.5, 15, 0.5], [15.5, 16, 15.5], "tar")]
    high = [box([2, 0, 2], [14, 15, 14], "wood"), box([7.5, 1, 1.5], [8.5, 14, 2], "tar"), box([1.5, 0, 1.5], [14.5, 1.5, 14.5], "tar")]
    big_prop("l7_stacked_wardrobe", [low, high], t, keep=False, size=(1, 1, 2))


def tar_bedframe():
    """2x1x1 iron-and-wood bedframe tipped onto its side, tarred to the floor."""
    t = tx(wood="l7_prop_dark_wood", tar="l7_prop_tar", steel="l7_prop_bunk_steel")
    def cell(left):
        return [box([0 if not left else 1, 0, 6], [16 if left else 15, 10, 9], "wood"),
                box([1 if left else 14, 0, 4], [2 if left else 15, 10, 11], "steel"),
                box([0 if not left else 1, 0, 3], [16 if left else 15, 1, 12], "tar")]
    big_prop("l7_tar_bedframe", [cell(True), cell(False)], t, keep=False, size=(2, 1, 1))


def gravity_water():
    """Animated, see-through sea water (8 frames of drifting ripples, alpha ~170), tinted in Level7Client; one cube
    model for every pull. Own texture rather than vanilla's, so the level's atlas needs nothing borrowed."""
    name = "l7_gravity_water"
    frames = []
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    base = fbm(820)
    for f in range(8):
        ph = f / 8 * 2 * np.pi
        rip = 0.5 + 0.25 * np.sin(xx * 2 * np.pi / 32 + ph + base * 4) + 0.25 * np.sin(yy * 2 * np.pi / 16 - ph + base * 3)
        g = 150 + 90 * rip
        frames.append(np.dstack([g, g, g, np.full((P, P), 168.0)]))
    sheet = np.clip(np.concatenate(frames, axis=0), 0, 255).astype(np.uint8)
    for d in (TEX, TEX_REAL):
        Image.fromarray(sheet, mode="RGBA").save(d / f"{name}.png")
        write_json(d / f"{name}.png.mcmeta", {"animation": {"frametime": 4, "interpolate": True}})
    tex = f"noclip_backrooms:block/level7/{name}"
    # cullface: the faces between two cells of it vanish (they drew a glass grid); no shade: from below it is water, not a black lid
    faces = {f: {"texture": "#water", "tintindex": 0, "cullface": f} for f in ("north", "south", "east", "west", "up", "down")}
    write_json(MODELS / f"{name}.json", {"textures": {"water": tex, "particle": tex},
                                         "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "faces": faces}]})
    write_json(ASSETS / "blockstates" / f"{name}.json",
               {"variants": {f"pull={d}": {"model": f"noclip_backrooms:block/level7/{name}"} for d in
                             ("down", "up", "north", "south", "west", "east")}})


def glitch_shard():
    """Shards of broken light (Fandom: glitch patterns, overlapping glowing triangles and angles). Three textures of a few
    large splintered triangles and four plane layouts, picked per block by the blockstate, so a seam never reads as a grid.
    Cutout, dim emission: they glint rather than glow."""
    name = "l7_glitch_shard"
    yy, xx = np.mgrid[0:P, 0:P].astype(np.float32)
    for v in range(3):
        rng = np.random.default_rng(821 + v)
        img = np.zeros((P, P, 4), np.float32)
        for _ in range(3 + v):
            c = rng.uniform(14, 50, 2)
            ang = rng.uniform(0, 2 * np.pi) + np.array([0, 2.3, 4.0]) + rng.uniform(-0.5, 0.5, 3)
            rad = rng.uniform(10, 26, 3)
            p = np.stack([c[0] + rad * np.cos(ang), c[1] + rad * np.sin(ang)], 1)
            def side(a, b):
                return (b[0] - a[0]) * (yy - a[1]) - (b[1] - a[1]) * (xx - a[0])
            s1, s2, s3 = side(p[0], p[1]), side(p[1], p[2]), side(p[2], p[0])
            inside = ((s1 >= 0) & (s2 >= 0) & (s3 >= 0)) | ((s1 <= 0) & (s2 <= 0) & (s3 <= 0))
            edge = inside & ~(np.roll(inside, 1, 0) & np.roll(inside, -1, 0) & np.roll(inside, 1, 1) & np.roll(inside, -1, 1))
            col = np.array(rng.choice([(168, 226, 230), (206, 232, 236), (128, 184, 214)]), np.float32)
            # a solid splinter of dark glass, banded along one direction, with a few bright streaks
            band = np.sin((xx * np.cos(ang[0]) + yy * np.sin(ang[0])) * 0.9 + rng.uniform(0, 6))
            fill = inside & ~edge
            shade = 0.34 + 0.12 * band + np.where(band > 0.85, 0.3, 0.0) + rng.uniform(-0.04, 0.04, (P, P))
            img[fill, :3] = col * shade[fill][:, None]
            img[fill, 3] = 255
            img[edge, :3] = col
            img[edge, 3] = 255
        u8 = img.astype(np.uint8)
        for d in (TEX, TEX_REAL):
            Image.fromarray(u8, mode="RGBA").save(d / f"{name}_{v}.png")
    for d in (TEX, TEX_REAL):
        (d / f"{name}.png").unlink(missing_ok=True)
    def plane(fr, to, rot, tex):
        return {"from": fr, "to": to, "rotation": rot, "light_emission": 9, "shade": False,
                "faces": {"north": {"texture": f"#{tex}"}, "south": {"texture": f"#{tex}"}}}
    textures = {f"s{v}": f"noclip_backrooms:block/level7/{name}_{v}" for v in range(3)}
    textures["particle"] = textures["s0"]
    layouts = [
        [plane([1, 3, 8], [15, 15, 8], {"origin": [8, 8, 8], "axis": "y", "angle": 22.5}, "s0"),
         plane([4, 0, 8], [12, 9, 8], {"origin": [8, 4, 8], "axis": "x", "angle": -45}, "s1")],
        [plane([0, 5, 8], [11, 16, 8], {"origin": [6, 10, 8], "axis": "z", "angle": 45}, "s1"),
         plane([6, 1, 8], [16, 10, 8], {"origin": [10, 6, 8], "axis": "y", "angle": -45}, "s2")],
        [plane([3, 2, 8], [16, 14, 8], {"origin": [9, 8, 8], "axis": "y", "angle": -22.5}, "s2")],
        [plane([2, 6, 8], [10, 14, 8], {"origin": [6, 10, 8], "axis": "x", "angle": 22.5}, "s0"),
         plane([7, 0, 8], [15, 8, 8], {"origin": [11, 4, 8], "axis": "z", "angle": -22.5}, "s2"),
         plane([4, 9, 8], [11, 16, 8], {"origin": [8, 12, 8], "axis": "y", "angle": 45}, "s1")],
    ]
    for i, els in enumerate(layouts):
        write_json(MODELS / f"{name}_{i}.json", {"textures": textures, "elements": els})
    (MODELS / f"{name}.json").unlink(missing_ok=True)
    pick = [{"model": f"noclip_backrooms:block/level7/{name}_{i}", **({"y": r} if r else {})}
            for i in range(len(layouts)) for r in (0, 90, 180, 270)]
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": {f"waterlogged={w}": pick for w in ("false", "true")}})


def rbox(fr, to, tex, origin, axis, angle):
    e = box(fr, to, tex)
    e["rotation"] = {"origin": origin, "axis": axis, "angle": angle}
    return e


def sideways_boat():
    """3x1x1: rescue-orange inflatable boat matching the player's l7_inflatable_raft, stuck sideways on the water wall."""
    t = tx(hull="l7_prop_boat_orange", trim="l7_prop_boat_trim", wood="l7_prop_veneer",
           dark="l7_prop_dark_wood", steel="l7_prop_bunk_steel")

    def cell(i):
        if i == 0:
            return [
                box([10, 0, 13], [16, 16, 16], "hull"),
                box([10, 16, 7], [16, 18, 16], "hull"),
                box([10, -2, 7], [16, 0, 16], "hull"),
                box([8, 0, 7], [10, 16, 16], "hull"),
                box([6.5, 2, 8], [8, 14, 15], "trim"),
                box([9.5, 17.6, 9.5], [16, 18.5, 11.5], "trim"),
                box([9.5, -2.5, 9.5], [16, -1.6, 11.5], "trim"),
                box([12, 0, 10], [15, 16, 11.5], "dark"),
            ]
        if i == 1:
            return [
                box([0, 0, 13], [16, 16, 16], "hull"),
                box([1, 1, 12], [15, 15, 13], "trim"),
                box([0, 16, 7], [16, 18, 16], "hull"),
                box([0, -2, 7], [16, 0, 16], "hull"),
                box([0, 17.6, 9.5], [16, 18.5, 11.5], "trim"),
                box([0, -2.5, 9.5], [16, -1.6, 11.5], "trim"),
                box([6, 0, 9.5], [10, 16, 11.5], "dark"),
                box([6.5, 16.5, 6.0], [9.5, 19.0, 8.0], "steel"),
                rbox([7.2, 13.0, 6.2], [8.8, 29.0, 7.8], "wood", [8.0, 17.5, 7.0], "z", 22.5),
                rbox([6.2, 24.0, 6.5], [9.8, 31.0, 7.5], "wood", [8.0, 17.5, 7.0], "z", 22.5),
                box([6.5, -3.0, 6.0], [9.5, -0.5, 8.0], "steel"),
                rbox([7.2, -13.0, 6.2], [8.8, 3.0, 7.8], "wood", [8.0, -1.5, 7.0], "z", -22.5),
                rbox([6.2, -15.0, 6.5], [9.8, -8.0, 7.5], "wood", [8.0, -1.5, 7.0], "z", -22.5),
            ]
        return [
            box([0, 0, 13], [6, 16, 16], "hull"),
            box([0, 16, 7], [6, 18, 16], "hull"),
            box([0, -2, 7], [6, 0, 16], "hull"),
            box([6, 0, 7], [8, 16, 16], "hull"),
            box([8, 1, 8], [9, 15, 15], "trim"),
            box([0, 17.6, 9.5], [6.5, 18.5, 11.5], "trim"),
            box([0, -2.5, 9.5], [6.5, -1.6, 11.5], "trim"),
        ]

    big_prop("l7_sideways_boat", [cell(0), cell(1), cell(2)], t, keep=False, size=(3, 1, 1))


def broken_skiff():
    """3x1x1 stove-in wooden skiff matching vanilla 32x20x9 px boat hull proportions, with one loose oar inside."""
    t = tx(hull="l7_prop_veneer", dark="l7_prop_dark_wood")

    def cell(i):
        if i == 0:
            return [
                box([10, 0, 0], [16, 3, 16], "hull"),
                box([10, 3, 16], [16, 9, 18], "hull"),
                box([10, 3, -2], [16, 9, 0], "hull"),
                box([8, 1, 0], [10, 9, 16], "hull"),
                box([6.5, 2, 2], [8, 8.5, 14], "dark"),
                box([12, 3, 0], [15, 5, 16], "dark"),
            ]
        if i == 1:
            return [
                box([0, 0, 0], [16, 3, 16], "hull"),
                box([0, 3, 16], [16, 9, 18], "hull"),
                box([0, 3, -2], [16, 5.5, 0], "hull"),
                box([6, 3, 0], [10, 5.5, 16], "dark"),
                rbox([2.0, 5.6, 5.5], [14.0, 6.8, 7.0], "hull", [8.0, 6.2, 6.5], "y", 22.5),
                rbox([10.5, 5.5, 4.5], [15.5, 6.9, 8.0], "dark", [8.0, 6.2, 6.5], "y", 22.5),
            ]
        return [
            box([0, 0, 0], [6, 3, 16], "hull"),
            box([0, 3, 16], [6, 9, 18], "hull"),
            box([0, 3, -2], [6, 9, 0], "hull"),
            box([6, 1, 0], [8, 9, 16], "dark"),
        ]

    big_prop("l7_broken_skiff", [cell(0), cell(1), cell(2)], t, keep=False, size=(3, 1, 1))

def wreck_crate():
    """Swollen shipping crate, its lid nailed down; opened by using it (core.Treasure), so no self-drop."""
    t = tx(wood="l7_prop_crate_plank", steel="l7_prop_bunk_steel")
    e = [box([1, 0, 1], [15, 13, 15], "wood"), box([0.5, 12, 0.5], [15.5, 14, 15.5], "wood"),
         box([0.5, 2, 0.5], [15.5, 3.5, 15.5], "steel"), box([0.5, 9, 0.5], [15.5, 10.5, 15.5], "steel")]
    big_prop("l7_wreck_crate", [e], t, keep=False)
    write_json(LOOT / "l7_wreck_crate.json", {"type": "minecraft:block", "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 2, "max": 4}, "entries": [
            {"type": "minecraft:item", "name": "noclip_backrooms:rotten_wood_strip", "weight": 5,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]},
            {"type": "minecraft:item", "name": "noclip_backrooms:rags", "weight": 4,
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]},
            {"type": "minecraft:item", "name": "noclip_backrooms:damp_paper_scrap", "weight": 3},
            {"type": "minecraft:item", "name": "noclip_backrooms:scrap_metal", "weight": 2},
            {"type": "minecraft:item", "name": "noclip_backrooms:l7_air_horn", "weight": 2},
            {"type": "minecraft:item", "name": "noclip_backrooms:l7_thermal_pack", "weight": 2},
            {"type": "minecraft:item", "name": "noclip_backrooms:l7_ballast_weight", "weight": 1}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:l7_wooden_raft"}],
         "conditions": [{"condition": "minecraft:random_chance", "chance": 0.35}]}],
        "random_sequence": "noclip_backrooms:blocks/l7_wreck_crate"})
    treasure_tags("l7_wreck_crate", open_on_use=False)


def treasure_tags(block, open_on_use=False):
    for tag in ("treasure", "treasure_open_on_use"):
        path = ROOT / f"src/main/resources/data/noclip_backrooms/tags/block/{tag}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        want = tag == "treasure" or open_on_use
        key = f"noclip_backrooms:{block}"
        if want and key not in data["values"]:
            data["values"].append(key)
            write_json(path, data)
        elif not want and key in data["values"]:
            data["values"] = [v for v in data["values"] if v != key]
            write_json(path, data)


def captain_safe():
    """B22 the captain's safe in the wreck's stern: dark steel, a brass dial; opened by using it (core.Treasure)."""
    t = tx(steel="l7_prop_bunk_steel", brass="l7_prop_brass")
    e = [box([1, 0, 2], [15, 14, 15], "steel"), box([4, 4, 1.5], [12, 12, 2], "steel"),
         box([6, 6, 1], [10, 10, 1.5], "brass"), box([7.5, 7.5, 0.5], [8.5, 9.5, 1], "brass"),
         box([12, 3, 1], [13, 11, 2], "brass"), box([1, 14, 2], [15, 15, 15], "steel")]
    big_prop("l7_captain_safe", [e], t, keep=False)
    count = lambda lo, hi: [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    write_json(LOOT / "l7_captain_safe.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:lost_coin", "functions": count(6, 14)}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:phosphor_flare", "functions": count(2, 3)}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:l7_air_horn"}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:l7_diving_helmet"}]},
        {"rolls": {"type": "minecraft:uniform", "min": 1, "max": 2}, "entries": [
            {"type": "minecraft:item", "name": "noclip_backrooms:l7_thermal_pack", "weight": 3, "functions": count(2, 3)},
            {"type": "minecraft:item", "name": "noclip_backrooms:l7_ballast_weight", "weight": 2},
            {"type": "minecraft:item", "name": "noclip_backrooms:scrap_metal", "weight": 3, "functions": count(2, 4)},
            {"type": "minecraft:item", "name": "noclip_backrooms:damp_paper_scrap", "weight": 2}]}],
        "random_sequence": "noclip_backrooms:blocks/l7_captain_safe"})
    treasure_tags("l7_captain_safe", open_on_use=False)


def drain_valve():
    """B22 micro-event #8: a rusted wheel valve on a stub of pipe, fixed to a bulkhead."""
    t = tx(steel="l7_prop_bunk_steel", brass="l7_prop_brass")
    e = [box([6, 6, 11], [10, 10, 16], "steel"), box([7, 7, 9], [9, 9, 11], "steel"),
         box([3, 7.5, 8.5], [13, 8.5, 9.5], "brass"), box([7.5, 3, 8.5], [8.5, 13, 9.5], "brass"),
         box([3, 3, 8.5], [13, 4, 9.5], "brass"), box([3, 12, 8.5], [13, 13, 9.5], "brass"),
         box([3, 4, 8.5], [4, 12, 9.5], "brass"), box([12, 4, 8.5], [13, 12, 9.5], "brass")]
    big_prop("l7_drain_valve", [e], t, keep=False)


def sculpt(name, size, boxes, textures, keep=False, loose=()):
    """A BigProp drawn as whole-piece boxes in pixels (x < 16*w, y < 16*h, z < 16*d), cut into one model per cell.
    loose: (cell, element) pairs added as they are (rotated elements, which cannot be cut)."""
    w, d, h = size
    parts = []
    for y in range(h):
        for z in range(d):
            for x in range(w):
                o = (16 * x, 16 * y, 16 * z)
                e = []
                for fr, to, tex in boxes:
                    a = [max(fr[i], o[i]) - o[i] for i in range(3)]
                    b = [min(to[i], o[i] + 16) - o[i] for i in range(3)]
                    if all(b[i] - a[i] > 0.01 for i in range(3)):
                        e.append(box(a, b, tex))
                parts.append(e)
    for cell, el in loose:
        parts[cell].append(el)
    assert all(parts), f"{name}: every cell needs something to draw"
    big_prop(name, parts, textures, keep=keep, size=size)


def rot(el, angle, axis, origin):
    el["rotation"] = {"angle": angle, "axis": axis, "origin": origin}
    return el


def loose_at(size, fr, to, tex, angle, axis, origin):
    """A rotated element given in whole-piece pixels, moved into the cell that holds its origin (sculpt's loose)."""
    w, d, _ = size
    cx, cy, cz = (min(int(origin[i] // 16), (w, 99, d)[i] - 1) for i in range(3))
    o = (16 * cx, 16 * cy, 16 * cz)
    el = box([fr[i] - o[i] for i in range(3)], [to[i] - o[i] for i in range(3)], tex)
    return ((cy * d + cz) * w + cx, rot(el, angle, axis, [origin[i] - o[i] for i in range(3)]))


def needle(x, z, y0, length, tex="bone", up=True):
    """A tooth: a thick root and a thin point."""
    root = min(3.0, length * 0.4)
    if up:
        return [([x, y0, z], [x + 1.4, y0 + root, z + 1.4], tex),
                ([x + 0.35, y0 + root, z + 0.35], [x + 1.05, y0 + length, z + 1.05], "pale")]
    return [([x, y0 - root, z], [x + 1.4, y0, z + 1.4], tex),
            ([x + 0.35, y0 - length, z + 0.35], [x + 1.05, y0 - root, z + 1.05], "pale")]


def jawed_skull():
    """2x2x2: a rounded cranium with deep sockets and a short snout, and under it the huge lower jaw thrust forward
    (-z) on long rami, a crown of needle teeth along it, the neck's first vertebrae behind."""
    t = tx(bone="l7_prop_bone", pale="l7_prop_bone", dark="l7_prop_bone_stained", tar="l7_prop_tar")
    b = [([8, 10, 13], [24, 19, 28], "bone"), ([7, 12, 15], [25, 18, 26], "bone"), ([9, 19, 14], [23, 23, 27], "bone"),
         ([11, 23, 16], [21, 25, 25], "bone"),                                          # the cranium, rounded off
         ([8, 17.5, 11], [24, 19.5, 13.5], "dark"),                                     # brow ridge
         ([9.5, 13.5, 12.6], [14.5, 17.5, 13.2], "tar"), ([17.5, 13.5, 12.6], [22.5, 17.5, 13.2], "tar"),  # sockets
         ([6, 11, 11], [9, 14, 19], "bone"), ([23, 11, 11], [26, 14, 19], "bone"),     # cheekbones
         ([10.5, 9, 5], [21.5, 13.5, 13], "bone"), ([12, 13.5, 6], [20, 15, 13], "dark"),  # snout
         ([14.5, 10.5, 4.6], [17.5, 12.5, 5.2], "tar"),                                 # nasal hole
         ([5, 0, 0], [27, 3.5, 4], "bone"), ([4, 0.5, 4], [7.5, 3.5, 21], "bone"), ([24.5, 0.5, 4], [28, 3.5, 21], "bone"),  # the jaw
         ([4.5, 3.5, 17], [7.5, 11, 20.5], "dark"), ([24.5, 3.5, 17], [27.5, 11, 20.5], "dark"),  # rami up to the hinges
         ([14, 8, 28], [18, 12, 30], "dark"), ([13, 7.5, 30], [19, 12.5, 32], "bone")]  # the neck's first vertebrae
    for i, x in enumerate([6 + 2.2 * k for k in range(10)]):
        b += needle(x, 1.2, 3.5, 11 if i % 2 else 6.5)                                  # the front crown, long and short
    for z in (6, 9.5, 13):
        b += needle(4.6, z, 3.5, 5) + needle(26, z, 3.5, 5)                             # along the sides of the jaw
    for x in (11, 13.4, 15.8, 18.2):
        b += needle(x, 5.4, 9, 4, up=False)                                             # hanging from the snout
    sculpt("l7_jawed_skull", (2, 2, 2), b, t)


def giant_ribcage():
    """3x2x2 lying on its back: a spine of knobbed vertebrae down the middle, ribs leaving it level, bending down at a
    shoulder and dropping to the rock on both sides; a few snapped short."""
    size = (3, 2, 2)
    t = tx(bone="l7_prop_bone", dark="l7_prop_bone_stained")
    b = [([0, 22, 15], [48, 24, 17], "bone")]
    loose = []
    for i, x in enumerate((3, 8, 13, 18, 23, 28, 33, 38, 43)):
        b += [([x - 1, 21, 14], [x + 2.5, 25, 18], "dark"), ([x, 25, 15.25], [x + 1.5, 28 + (i % 2), 16.75], "bone"),
              ([x - 0.5, 22.5, 12], [x + 2, 24, 20], "bone")]                           # vertebra, spine, side processes
        reach = 1.0 - abs(i - 4) * 0.08                                                 # longest at the middle of the chest
        for side in (-1, 1):
            snapped = (i * 3 + side) % 5 == 0
            z0 = 16 + side * 2
            zo = 16 + side * 8
            b.append(([x, 21, min(z0, zo)], [x + 1.5, 23, max(z0, zo)], "bone"))        # out from the spine
            seg = 7 * reach
            fr, to = ([x, 21, zo], [x + 1.5, 23, zo + seg]) if side > 0 else ([x, 21, zo - seg], [x + 1.5, 23, zo])
            loose.append(loose_at(size, fr, to, "bone", 45 * side, "x", [x, 22, zo]))  # the bend at the shoulder
            if snapped:
                continue
            zc = zo + side * seg * 0.707
            top = 22 - seg * 0.707 + 1
            zc0, zc1 = sorted((zc, zc - side * 1.5))
            b.append(([x, 2 + (i % 3), zc0], [x + 1.5, top, zc1], "bone"))              # down to the rock
            b.append(([x, 1, min(zc0, zc0 - side * 2.5)], [x + 1.5, 2.5 + (i % 3), max(zc1, zc1 - side * 2.5)], "dark"))  # tip, curling in
    sculpt("l7_giant_ribcage", size, b, t, loose=loose)


def finned_leg():
    """3x1x1 lying limb: a thigh bone with its ball and knuckles, the two shin bones side by side, the ankle, and the
    foot spread into a fan of long rays with dried webbing between them."""
    size = (3, 1, 1)
    t = tx(bone="l7_prop_bone", dark="l7_prop_bone_stained")
    b = [([0, 0.5, 5.5], [4, 5, 10.5], "bone"), ([3.5, 1, 6.5], [16, 3.5, 9.5], "bone"),  # head of the femur, shaft
         ([15, 0, 5], [19.5, 4.5, 8], "dark"), ([15, 0, 8.5], [19.5, 4.5, 11.5], "dark"),  # its two knuckles
         ([19, 0.5, 5.5], [33, 3, 8], "bone"), ([19, 0.5, 9], [33, 2, 10.5], "bone"),      # tibia and fibula
         ([32.5, 0, 5], [36.5, 3, 11], "dark")]                                           # the ankle
    loose = []
    for k, a in enumerate((-45, -22.5, 0, 22.5, 45)):
        length = 11 if k in (1, 2, 3) else 8
        loose.append(loose_at(size, [36, 0.5, 7.5], [36 + length, 1.6, 8.5], "bone", a, "y", [36, 1, 8]))
    b.append(([37, 0.2, 3.5], [45, 0.6, 12.5], "dark"))  # the dried webbing under the rays
    sculpt("l7_finned_leg", size, b, t, loose=loose)


def fish_skull():
    """3x2x2: a long gaping fish head, lower jaw out front, a forest of teeth, one great eye socket."""
    t = tx(bone="l7_prop_bone_stained", pale="l7_prop_bone")
    b = [([0, 0, 6], [40, 3, 26], "bone"), ([2, 3, 8], [36, 5, 24], "pale"),
         ([28, 0, 4], [48, 26, 28], "bone"), ([30, 14, 3.5], [40, 22, 4.5], "pale"), ([30, 14, 27.5], [40, 22, 28.5], "pale"),
         ([4, 14, 8], [30, 18, 24], "bone"), ([20, 18, 10], [30, 24, 22], "bone")]
    for x in range(2, 36, 3):
        b += [([x, 3, 7], [x + 1, 11, 8], "pale"), ([x, 3, 24], [x + 1, 11, 25], "pale"),
              ([x + 1.5, 9, 9], [x + 2.5, 14, 10], "pale"), ([x + 1.5, 9, 22], [x + 2.5, 14, 23], "pale")]
    sculpt("l7_fish_skull", (3, 2, 2), b, t)


def fish_spine():
    """4x1x2: backbone with vertebrae, ribs hanging and spines standing; bitten through in places."""
    t = tx(bone="l7_prop_bone_stained", pale="l7_prop_bone")
    b = [([0, 9, 6], [64, 13, 10], "bone")]
    for i, x in enumerate(range(1, 63, 4)):
        b.append(([x, 8, 5], [x + 2, 14, 11], "pale"))
        if i % 5 == 3:
            continue  # a bite took these
        b += [([x, 0, 2], [x + 1, 9, 3], "bone"), ([x, 0, 13], [x + 1, 9, 14], "bone"),
              ([x + 0.5, 13, 7.5], [x + 1.5, 26 - (i % 3) * 4, 8.5], "pale")]
    sculpt("l7_fish_spine", (4, 1, 2), b, t)


def fish_tail():
    """2x1x3: the end of the spine and a tall forked tail fin of rays."""
    t = tx(bone="l7_prop_bone_stained", pale="l7_prop_bone")
    b = [([0, 9, 6], [16, 13, 10], "bone"), ([14, 6, 5], [18, 16, 11], "pale")]
    b += [([x, 13, 7.5], [x + 1, 20 + x * 1.8, 8.5], "pale") for x in (2, 6, 10, 14)]  # the last dorsal spines, rising
    for k in range(5):
        x = 17 + k * 3
        b += [([x, 14, 7.5], [x + 1.5, min(47, 22 + k * 6), 8.5], "pale"), ([x, max(0, 8 - k * 2), 7.5], [x + 1.5, 9, 8.5], "pale")]
        b.append(([x - 1, 16, 7.9], [x + 2, min(46, 21 + k * 6), 8.1], "bone"))  # the dried webbing
    sculpt("l7_fish_tail", (2, 1, 3), b, t)


def twisted_i_beam():
    """3x1x1 I-beam bent at its far end, scaled with rust."""
    t = tx(steel="l7_rusted_hull_plate")
    b = [([0, 0, 3], [32, 1, 13], "steel"), ([0, 7, 3], [32, 8, 13], "steel"), ([0, 1, 7], [32, 7, 9], "steel")]
    loose = [(2, rot(box([0, 0, 3], [15, 1, 13], "steel"), 22.5, "y", [0, 0, 8])),
             (2, rot(box([0, 7, 3], [15, 8, 13], "steel"), 22.5, "y", [0, 0, 8])),
             (2, rot(box([0, 1, 7], [15, 7, 9], "steel"), 22.5, "y", [0, 0, 8]))]
    sculpt("l7_twisted_i_beam", (3, 1, 1), b, t, loose=loose)


def electrical_box():
    """A torn-off ship's junction box, its door hanging open, cable stubs out of the top."""
    t = tx(steel="l7_prop_bunk_steel", dark="l7_prop_tar")
    b = [([2, 0, 4], [14, 14, 13], "steel"), ([3, 1, 3.5], [13, 13, 4], "dark"), ([6, 14, 7], [8, 16, 9], "dark"), ([9, 14, 8], [10.5, 15.5, 9.5], "dark")]
    loose = [(0, rot(box([2, 1, 2.5], [12, 13, 3.5], "steel"), -45, "y", [2, 7, 3.5]))]
    sculpt("l7_electrical_box", (1, 1, 1), b, t, loose=loose)


def bone_fragments():
    """Loose white fragments on the rock (and drifting): a handful of chips and one splinter."""
    name = "l7_bone_fragments"
    t = tx(bone="l7_prop_bone")
    e = [box([2, 0, 3], [6, 1.5, 5], "bone"), box([9, 0, 2], [11, 1, 7], "bone"), box([5, 0, 10], [8, 2, 12], "bone"),
         box([11, 0, 11], [14, 1, 13], "bone"), rot(box([3, 0.5, 7], [12, 1.5, 8], "bone"), 22.5, "y", [8, 1, 8])]
    write_json(MODELS / f"{name}.json", {"parent": "minecraft:block/block", "textures": t, "elements": e})
    write_json(ASSETS / "blockstates" / f"{name}.json",
               {"variants": {f"waterlogged={w}": {"model": f"noclip_backrooms:block/level7/{name}"} for w in ("false", "true")}})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}"}})
    self_drop(name)


def carpet_fiber():
    """Flat clumps of green rotten fibre, ragged at the edges (not a whole carpet)."""
    name = "l7_carpet_fiber"
    t = tx(fiber="l7_prop_rotten_fiber")
    e = [box([1, 0, 2], [11, 0.6, 9], "fiber"), box([6, 0, 7], [15, 0.8, 14], "fiber"), box([2, 0, 10], [6, 0.5, 15], "fiber"),
         box([9, 0.4, 3], [13, 1.2, 6], "fiber")]
    write_json(MODELS / f"{name}.json", {"parent": "minecraft:block/block", "textures": t, "elements": e})
    write_json(ASSETS / "blockstates" / f"{name}.json",
               {"variants": {f"waterlogged={w}": {"model": f"noclip_backrooms:block/level7/{name}"} for w in ("false", "true")}})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}"}})
    self_drop(name)


def bubble_vent():
    """The abyss tar rock with a black split across its top, lipped with tar."""
    name = "l7_bubble_vent"
    t = {"rock": "noclip_backrooms:block/level7/l7_abyss_tar_rock", "tar": "noclip_backrooms:block/level7/l7_prop_tar",
         "particle": "noclip_backrooms:block/level7/l7_abyss_tar_rock"}
    e = [box([0, 0, 0], [16, 16, 16], "rock"), box([2, 16, 6], [14, 16.6, 7], "tar"), box([3, 16, 9], [13, 16.6, 10], "tar"),
         box([5, 15.9, 7], [11, 16.2, 9], "tar")]
    write_json(MODELS / f"{name}.json", {"parent": "minecraft:block/block", "textures": t, "elements": e})
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"noclip_backrooms:block/level7/{name}"}}})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}"}})
    self_drop(name)


def buried_table():
    """2x1x1 a dining table sunk to its top in the silt, tipped, one leg in the air."""
    t = tx(wood="l7_prop_dark_wood", fiber="l7_prop_rotten_fiber")
    b = [([1, 0, 2], [31, 6, 14], "wood"), ([0, 6, 1], [32, 8, 15], "wood"), ([4, 6, 4], [14, 8.4, 11], "fiber")]
    loose = [(1, rot(box([10, 8, 10], [12, 18, 12], "wood"), 22.5, "x", [11, 8, 11]))]
    sculpt("l7_buried_table", (2, 1, 1), b, t, loose=loose)


def buried_chair():
    """A chair buried to the seat, its back leaning out of the floor."""
    t = tx(wood="l7_prop_dark_wood")
    b = [([3, 0, 3], [13, 5, 13], "wood"), ([3, 5, 11], [13, 16, 13], "wood"), ([5, 9, 10.5], [11, 13, 11], "wood")]
    sculpt("l7_buried_chair", (1, 1, 1), b, t)


def helm_wheel():
    """1x1x2 the bridge's brass-hubbed helm on its pedestal, the wheel standing across z (the helmsman on +z)."""
    t = tx(wood="l7_prop_dark_wood", brass="l7_prop_brass")
    b = [([5, 0, 5], [11, 2, 11], "brass"), ([6.5, 2, 6.5], [9.5, 16, 9.5], "wood"), ([6, 16, 6], [10, 18, 10], "brass"),
         ([2, 18, 7], [14, 20, 9], "wood"), ([2, 28, 7], [14, 30, 9], "wood"),
         ([2, 18, 7], [4, 30, 9], "wood"), ([12, 18, 7], [14, 30, 9], "wood"),
         ([7.5, 20, 7.5], [8.5, 28, 8.5], "wood"), ([4, 23.5, 7.5], [12, 24.5, 8.5], "wood"),
         ([6.5, 22.5, 6], [9.5, 25.5, 10], "brass"),
         ([7.5, 30, 7.5], [8.5, 32, 8.5], "wood"), ([7.5, 16, 7.5], [8.5, 18, 8.5], "wood"),
         ([0, 23.5, 7.5], [2, 24.5, 8.5], "wood"), ([14, 23.5, 7.5], [16, 24.5, 8.5], "wood")]
    sculpt("l7_helm_wheel", (1, 1, 2), b, t)


def engine_telegraph():
    """1x1x2 the engine-order telegraph: a brass column with a round dial head and its lever, gone green."""
    t = tx(brass="l7_prop_brass", dial="l7_prop_lamp_housing", steel="l7_prop_bunk_steel")
    b = [([4, 0, 4], [12, 2, 12], "steel"), ([6, 2, 6], [10, 18, 10], "brass"), ([3, 18, 5], [13, 30, 11], "brass"),
         ([4, 19, 4.5], [12, 29, 5], "dial"), ([4, 19, 11], [12, 29, 11.5], "dial"),
         ([7.5, 24, 3], [8.5, 31, 4.5], "steel"), ([6.5, 30, 3], [9.5, 32, 4.5], "brass")]
    sculpt("l7_engine_telegraph", (1, 1, 2), b, t)


def lifeboat_davit():
    """1x2x3 an empty lifeboat davit: a steel post that curves out over +z, its fall hanging slack."""
    t = tx(steel="l7_prop_bunk_steel", rope="l7_prop_tar_rag")
    b = [([5, 0, 3], [11, 2, 11], "steel"), ([6, 2, 5], [10, 36, 9], "steel"), ([6, 34, 9], [10, 38, 20], "steel"),
         ([6, 30, 20], [10, 36, 24], "steel"), ([6.5, 26, 21], [9.5, 30, 23], "steel"),
         ([7.5, 10, 21.5], [8.5, 26, 22.5], "rope"), ([6.5, 8, 21], [9.5, 10, 23], "steel")]
    sculpt("l7_lifeboat_davit", (1, 2, 3), b, t)


def crystal_chandelier():
    """2x2x2 the banquet chandelier: a brass ring hung from the ceiling, strings of crystal drops round it."""
    t = tx(brass="l7_prop_brass", crystal="l7_prop_crystal")
    b = [([15, 22, 15], [17, 32, 17], "brass"), ([8, 20, 8], [24, 22, 10], "brass"), ([8, 20, 22], [24, 22, 24], "brass"),
         ([8, 20, 10], [10, 22, 22], "brass"), ([22, 20, 10], [24, 22, 22], "brass"),
         ([14, 12, 14], [18, 22, 18], "brass")]
    for x, z, low in ((8, 8, 6), (15, 8, 9), (22, 8, 5), (8, 15, 8), (22, 15, 7), (8, 22, 4), (15, 22, 8), (22, 22, 6),
                      (12, 12, 3), (19, 19, 2), (12, 19, 5), (19, 12, 4)):
        b.append(([x + 0.5, low, z + 0.5], [x + 1.5, 20, z + 1.5], "crystal"))
        b.append(([x, low - 2, z], [x + 2, low, z + 2], "crystal"))
    sculpt("l7_crystal_chandelier", (2, 2, 2), b, t)


def velvet_chair():
    """Red velvet dining armchair from the banquet hall, dark wood legs, the velvet gone black where it is wet."""
    t = tx(wood="l7_prop_dark_wood", seat="l7_prop_velvet")
    e = [box([3, 0, 3], [4.5, 7, 4.5], "wood"), box([11.5, 0, 3], [13, 7, 4.5], "wood"),
         box([3, 0, 11.5], [4.5, 7, 13], "wood"), box([11.5, 0, 11.5], [13, 7, 13], "wood"),
         box([2.5, 7, 2.5], [13.5, 9.5, 13.5], "seat"), box([3, 9.5, 11.5], [13, 19, 13.5], "seat"),
         box([2.5, 9.5, 3], [4, 12, 11.5], "wood"), box([12, 9.5, 3], [13.5, 12, 11.5], "wood")]
    big_prop("l7_velvet_chair", [e], t, keep=True)


def ship_pipe():
    """A run of two pipes along z with a flanged joint, steel and green brass; laid end to end along a wall."""
    t = tx(steel="l7_prop_bunk_steel", brass="l7_prop_brass")
    e = [box([2, 2, 0], [7, 7, 16], "steel"), box([9, 4, 0], [13, 8, 16], "brass"),
         box([1, 1, 6], [8, 8, 8], "steel"), box([8.5, 3.5, 10], [13.5, 8.5, 11.5], "brass"),
         box([3, 0, 7], [6, 2, 8], "steel")]
    big_prop("l7_ship_pipe", [e], t, keep=False)


def shipping_container():
    """3x2x2 an old corrugated cargo container, doors at the +x end with their locking bars."""
    t = tx(box="l7_prop_container", steel="l7_prop_bunk_steel")
    b = [([0, 0, 0], [48, 31, 32], "box"), ([0, 0, 0], [48, 1, 32], "steel"), ([0, 30, 0], [48, 32, 32], "steel"),
         ([47.5, 2, 6], [48.3, 29, 7], "steel"), ([47.5, 2, 25], [48.3, 29, 26], "steel"),
         ([47.5, 14, 4], [48.3, 15, 28], "steel")]
    sculpt("l7_shipping_container", (3, 2, 2), b, t)


def wrecked_bunk():
    """1x2x1 a crew bunk gone over in the flood: steel frame, two decks, mattresses sodden and slipping."""
    t = tx(steel="l7_prop_bunk_steel", mat="l7_prop_mattress")
    b = [([1, 0, 1], [3, 16, 3], "steel"), ([13, 0, 1], [15, 16, 3], "steel"), ([1, 0, 29], [3, 16, 31], "steel"),
         ([13, 0, 29], [15, 13, 31], "steel"), ([1, 3, 1], [15, 4, 31], "steel"), ([2, 4, 3], [14, 6, 30], "mat"),
         ([1, 10, 1], [15, 11, 31], "steel"), ([2, 11, 2], [14, 12.5, 22], "mat"), ([2, 6, 22], [14, 7.5, 29], "mat")]
    sculpt("l7_wrecked_bunk", (1, 2, 1), b, t)


def ship_crate():
    """The wreck's crate: the drift crate's model and loot, but it keeps its water; opened by using it."""
    name = "l7_ship_crate"
    t = tx(wood="l7_prop_crate_plank", steel="l7_prop_bunk_steel")
    e = [box([1, 0, 1], [15, 13, 15], "wood"), box([0.5, 12, 0.5], [15.5, 14, 15.5], "wood"),
         box([0.5, 2, 0.5], [15.5, 3.5, 15.5], "steel"), box([0.5, 9, 0.5], [15.5, 10.5, 15.5], "steel")]
    big_prop(name, [e], t, keep=False)
    table = json.loads((LOOT / "l7_wreck_crate.json").read_text(encoding="utf-8"))
    table["pools"].append({"rolls": 1, "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:l7_diving_helmet"}],
                           "conditions": [{"condition": "minecraft:random_chance", "chance": 0.18}]})
    table["random_sequence"] = f"noclip_backrooms:blocks/{name}"
    write_json(LOOT / f"{name}.json", table)
    treasure_tags(name)


def emergency_light():
    """A wall-hung emergency lamp in a wire cage, green or red; lit, dim (dying), off (broken or between flickers)."""
    name = "l7_emergency_light"
    models = {}
    for key in ("green", "red", "dim_green", "dim_red", "off"):
        m = f"{name}_{key}"
        emit = {"green": 9, "red": 9, "dim_green": 5, "dim_red": 5}.get(key, 0)
        write_json(MODELS / f"{m}.json", {"parent": "minecraft:block/block",
                                          "textures": {"plate": "noclip_backrooms:block/level7/l7_prop_bunk_steel",
                                                       "lens": f"noclip_backrooms:block/level7/l7_emergency_lens_{key}",
                                                       "particle": "noclip_backrooms:block/level7/l7_prop_bunk_steel"},
                                          "elements": [box([4, 4, 0], [12, 12, 1], "plate"), box([5.5, 5.5, 1], [10.5, 10.5, 4], "lens", emit),
                                                       box([5, 7.5, 1], [11, 8.5, 4.5], "plate"), box([7.5, 5, 1], [8.5, 11, 4.5], "plate")]})
        models[key] = f"noclip_backrooms:block/level7/{m}"
    variants = {}
    for facing, rot in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
        for color in ("green", "red"):
            for mode in ("lit", "broken", "flicker", "dying"):
                for on in ("true", "false"):
                    key = "off" if mode == "broken" or (mode == "flicker" and on == "false") else ("dim_" + color if mode == "dying" else color)
                    v = {"model": models[key]}
                    if rot:
                        v["y"] = rot
                    variants[f"color={color},facing={facing},mode={mode},on={on}"] = v
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write_json(MODELS / f"{name}.json", {"parent": models["green"]})
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": models["green"]}})
    self_drop(name)


def ship_log():
    """A crewman's sodden page or a log book lying on the floor; read by using it, cannot be taken."""
    name = "l7_ship_log"
    write_json(MODELS / f"{name}.json", {"textures": tx(paper="l7_prop_wet_paper", cover="l7_prop_velvet"), "elements": [
        box([3, 0, 4], [13, 0.6, 12], "paper"), box([4, 0.6, 5], [12, 1.0, 11], "paper"), box([3, 0, 3.5], [13, 0.4, 4.2], "cover")]})
    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        v = {"model": f"noclip_backrooms:block/level7/{name}"}
        if rot:
            v["y"] = rot
        variants[f"facing={facing}"] = v
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})


def engine_piston():
    """1x1x2 marine engine cylinder assembly: heavy collar, bolted flanges, twin chrome piston rods, crosshead."""
    t = tx(steel="l7_prop_bunk_steel", brass="l7_prop_brass", chrome="l7_prop_chrome")
    b = [([2, 0, 2], [14, 4, 14], "steel"), ([1.5, 4, 1.5], [14.5, 6, 14.5], "brass"),
         ([3, 6, 3], [13, 10, 13], "steel"),
         ([4.5, 10, 6.5], [7, 26, 9.5], "chrome"), ([9, 10, 6.5], [11.5, 26, 9.5], "chrome"),
         ([3, 17, 5], [13, 20, 11], "brass"),
         ([2, 26, 2], [14, 30, 14], "steel"), ([1.5, 30, 1.5], [14.5, 32, 14.5], "brass"),
         ([6.5, 12, 12], [9.5, 24, 15], "brass")]
    sculpt("l7_engine_piston", (1, 1, 2), b, t)


def ship_phonograph():
    """Captain's cabinet phonograph: walnut box, vinyl platter, brass tonearm and flared acoustic horn."""
    t = tx(wood="l7_prop_dark_wood", dark="l7_prop_tar", brass="l7_prop_brass")
    e = [box([2.5, 0, 2.5], [13.5, 5.5, 13.5], "wood"),
         box([2, 5, 2], [14, 6, 14], "brass"),
         box([4, 6, 4], [12, 6.8, 12], "dark"),
         box([7.5, 6.8, 7.5], [8.5, 7.5, 8.5], "brass"),
         box([10.5, 6, 10], [12, 11, 12], "brass"),
         box([8.5, 8.5, 9.5], [11, 10.5, 11], "brass"),
         rot(box([4, 10, 5.5], [10.5, 13.5, 10.5], "brass"), -22.5, "x", [9, 11, 8]),
         rot(box([3, 9.2, 4.5], [5.5, 14.5, 11.5], "brass"), -22.5, "x", [9, 11, 8]),
         box([13.5, 2.5, 7.5], [15, 3.5, 8.5], "brass")]
    big_prop("l7_ship_phonograph", [e], t, keep=True)


def hull_porthole():
    """Bulkhead wall block pierced with a sleek brass porthole bezel and murky sea glass panes."""
    t = tx(wall="l7_riveted_iron_wall", brass="l7_prop_brass", glass="l7_prop_porthole_glass")
    e = [box([0, 0, 0], [16, 4.5, 16], "wall"), box([0, 11.5, 0], [16, 16, 16], "wall"),
         box([0, 4.5, 0], [4.5, 11.5, 16], "wall"), box([11.5, 4.5, 0], [16, 11.5, 16], "wall"),
         box([3.5, 3.5, -0.5], [12.5, 4.5, 1.5], "brass"), box([3.5, 11.5, -0.5], [12.5, 12.5, 1.5], "brass"),
         box([3.5, 4.5, -0.5], [4.5, 11.5, 1.5], "brass"), box([11.5, 4.5, -0.5], [12.5, 11.5, 1.5], "brass"),
         box([3.5, 3.5, 14.5], [12.5, 4.5, 16.5], "brass"), box([3.5, 11.5, 14.5], [12.5, 12.5, 16.5], "brass"),
         box([3.5, 4.5, 14.5], [4.5, 11.5, 16.5], "brass"), box([11.5, 4.5, 14.5], [12.5, 11.5, 16.5], "brass"),
         box([4.5, 4.5, 1.5], [11.5, 11.5, 2.5], "glass"),
         box([4.5, 4.5, 13.5], [11.5, 11.5, 14.5], "glass")]
    big_prop("l7_hull_porthole", [e], t, keep=False)


def biolum_barnacle():
    """Cluster of calcified deep-sea barnacles with glowing cyan-green pores (replaces vanilla sea pickle)."""
    t = tx(shell="l7_prop_barnacle")
    e = [box([3, 0, 4], [6.5, 3.5, 7.5], "shell", 8),
         box([7, 0, 2], [11, 5, 6], "shell", 9),
         box([9.5, 0, 8.5], [13.5, 4, 12.5], "shell", 8),
         box([4, 0, 9.5], [7.5, 2.5, 13], "shell", 7),
         box([6.5, 0, 6.5], [9.5, 3, 9.5], "shell", 8)]
    big_prop("l7_biolum_barnacle", [e], t, keep=False)


def ship_stair():
    """Teak stair for the sunken grand staircase (matches rickety_stairs pattern with waterlogged teak plank texture)."""
    name, tex = "l7_ship_stair", "noclip_backrooms:block/level7/l7_ship_teak"
    for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        write_json(MODELS / f"{name}{suffix}.json", {"parent": f"minecraft:block/{parent}",
                                                     "textures": {"bottom": tex, "top": tex, "side": tex}})
    template = json.loads((ASSETS / "blockstates/station_stairs.json").read_text(encoding="utf-8"))
    text = json.dumps(template).replace("level0p1/station_stairs", f"level7/{name}")
    write_json(ASSETS / "blockstates" / f"{name}.json", json.loads(text))
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}"}})
    self_drop(name)


def bronze_stair():
    """Verdigris bronze stair for beveling the sunken colossus propeller blades."""
    stair("l7_bronze_stair", "noclip_backrooms:block/level7/l7_verdigris_bronze")


def pink_arch_stair():
    """Pink arch stone stair that rounds off the arches' stepped curve."""
    stair("l7_pink_arch_stair", "noclip_backrooms:block/level7/l7_pink_arch_stone")


def stair(name, tex):
    for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
        write_json(MODELS / f"{name}{suffix}.json", {"parent": f"minecraft:block/{parent}",
                                                     "textures": {"bottom": tex, "top": tex, "side": tex}})
    template = json.loads((ASSETS / "blockstates/station_stairs.json").read_text(encoding="utf-8"))
    text = json.dumps(template).replace("level0p1/station_stairs", f"level7/{name}")
    write_json(ASSETS / "blockstates" / f"{name}.json", json.loads(text))
    write_json(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"noclip_backrooms:block/level7/{name}"}})
    self_drop(name)


def rusted_girder():
    """1x1x1 open-lattice X-braced rusted steel girder frame replacing vanilla iron bars on the Rust Tower."""
    t = tx(hull="l7_rusted_hull_plate", steel="l7_prop_bunk_steel")
    e = [
        # Four heavy corner angle-iron columns
        box([0, 0, 0], [2.2, 16, 2.2], "hull"),
        box([13.8, 0, 0], [16, 16, 2.2], "hull"),
        box([0, 0, 13.8], [2.2, 16, 16], "hull"),
        box([13.8, 0, 13.8], [16, 16, 16], "hull"),
        # Bottom & top perimeter box-girders so horizontal tower rails link continuously
        box([2.2, 0, 0.2], [13.8, 2, 1.8], "steel"),
        box([2.2, 0, 14.2], [13.8, 2, 15.8], "steel"),
        box([0.2, 0, 2.2], [1.8, 2, 13.8], "steel"),
        box([14.2, 0, 2.2], [15.8, 2, 13.8], "steel"),
        box([2.2, 14, 0.2], [13.8, 16, 1.8], "steel"),
        box([2.2, 14, 14.2], [13.8, 16, 15.8], "steel"),
        box([0.2, 14, 2.2], [1.8, 16, 13.8], "steel"),
        box([14.2, 14, 2.2], [15.8, 16, 13.8], "steel"),
        # Cross-bracing X-struts on all four faces (kept strictly within [0, 16] bounds when rotated 45 deg)
        rot(box([7.2, -0.5, 0.4], [8.8, 16.5, 1.6], "steel"), 45, "z", [8, 8, 1]),
        rot(box([7.2, -0.5, 0.4], [8.8, 16.5, 1.6], "steel"), -45, "z", [8, 8, 1]),
        rot(box([7.2, -0.5, 14.4], [8.8, 16.5, 15.6], "steel"), 45, "z", [8, 8, 15]),
        rot(box([7.2, -0.5, 14.4], [8.8, 16.5, 15.6], "steel"), -45, "z", [8, 8, 15]),
        rot(box([0.4, -0.5, 7.2], [1.6, 16.5, 8.8], "steel"), 45, "x", [1, 8, 8]),
        rot(box([0.4, -0.5, 7.2], [1.6, 16.5, 8.8], "steel"), -45, "x", [1, 8, 8]),
        rot(box([14.4, -0.5, 7.2], [15.6, 16.5, 8.8], "steel"), 45, "x", [15, 8, 8]),
        rot(box([14.4, -0.5, 7.2], [15.6, 16.5, 8.8], "steel"), -45, "x", [15, 8, 8]),
    ]
    big_prop("l7_rusted_girder", [e], t, keep=False)


def exit_door(name, textures, frame, panel, extra=()):
    """Two-high way out, 3px thick in the middle of its block; lower and upper models, rotated by facing."""
    for upper in (False, True):
        e = [box([0, 0, 6.5], [16, 16, 9.5], frame), box([2, 0 if not upper else 0, 6], [14, 16 if not upper else 14, 10], panel)]
        if upper:
            e.append(box([0, 14, 6.5], [16, 16, 9.5], frame))
        for fr, to, tex, on_upper in extra:
            if on_upper == upper:
                e.append(box(fr, to, tex))
        write_json(MODELS / f"{name}_{'upper' if upper else 'lower'}.json", {"textures": textures, "elements": e})
    variants = {}
    for facing, rot_y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for upper in ("false", "true"):
            v = {"model": f"noclip_backrooms:block/level7/{name}_{'upper' if upper == 'true' else 'lower'}"}
            if rot_y:
                v["y"] = rot_y
            variants[f"facing={facing},upper={upper}"] = v
    write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})


def exits():
    exit_door("l7_level8_crevice", {"rock": "minecraft:block/dripstone_block", "gap": "noclip_backrooms:block/level7/l7_prop_tar",
                                    "particle": "minecraft:block/dripstone_block"}, "gap", "gap",
              [([0, 0, 5], [4, 16, 11], "rock", False), ([12, 0, 5], [16, 16, 11], "rock", False),
               ([0, 0, 5], [5, 16, 11], "rock", True), ([11, 0, 5], [16, 16, 11], "rock", True)])
    exit_door("l7_not_an_exit_door", tx(frame="l7_prop_dark_wood", panel="l7_prop_veneer"), "frame", "panel",
              [([11, 1, 5], [13, 3, 6], "frame", True)])
    exit_door("l7_ring_door", tx(frame="l7_prop_driftwood", panel="l7_prop_crate_plank"), "frame", "panel")
    exit_door("l7_hospital_door", tx(frame="l7_prop_bunk_steel", panel="l7_lamp_tube_off"), "frame", "panel",
              [([1, 7, 5.5], [15, 8.5, 10.5], "frame", False)])
    exit_door("l7_modern_house_door", tx(frame="l7_prop_lamp_housing", panel="l7_prop_veneer"), "frame", "panel")
    # the rusted car (Tau): 3x2x2 compact saloon, windows misted
    t = tx(paint="l7_prop_car_paint", glass="l7_lamp_tube_off", dark="l7_prop_tar")
    b = [([1, 3, 1], [47, 13, 31], "paint"), ([10, 13, 3], [38, 24, 29], "glass"), ([11, 24, 4], [37, 26, 28], "paint"),
         ([3, 0, 2], [9, 5, 8], "dark"), ([39, 0, 2], [45, 5, 8], "dark"), ([3, 0, 24], [9, 5, 30], "dark"), ([39, 0, 24], [45, 5, 30], "dark"),
         ([0, 6, 3], [1.5, 10, 29], "dark"), ([46.5, 6, 3], [48, 10, 29], "dark")]
    sculpt("l7_rusted_car", (3, 2, 2), b, t)
    sculpt("l7_hold_car", (3, 2, 2), b, t)  # B22: the same car, hanging in the wreck's hold (no exit)
    write_json(LOOT / "l7_rusted_car.json", {"type": "minecraft:block", "pools": []})
    warning_buoy()
    for name in ("l7_rusted_car",):
        (ASSETS / "items" / f"{name}.json").unlink(missing_ok=True)
        (ITEM_MODELS / f"{name}.json").unlink(missing_ok=True)
    # pass-through exits: the false floor looks like the abyss floor; the others draw nothing (or glare)
    rock = "noclip_backrooms:block/level7/l7_abyss_tar_rock"
    for name, model in (("l7_false_floor", {"textures": {"all": rock, "particle": rock}, "elements": [box([0, 0, 0], [16, 16, 16], "all")]}),
                        ("l7_orange_haze", {"textures": {"particle": rock}, "elements": []}),
                        ("l7_fog_core", {"textures": {"particle": rock}, "elements": []}),
                        ("l7_arch_gate", {"textures": {"particle": rock}, "elements": []}),
                        ("l7_glare", {"textures": tx(lit="l7_lamp_tube_lit"), "elements": [
                            box([4, 0, 4], [12, 8, 12], "lit", 15), box([6, 8, 6], [10, 12, 10], "lit", 15), box([2, 2, 6], [14, 6, 10], "lit", 15)]})):
        write_json(MODELS / f"{name}.json", model)
        write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"noclip_backrooms:block/level7/{name}"}}})


def warning_buoy():
    """The orange fog's warning buoy, 1x1x2 floating at the waterline (y 16): a ballast tail under the water, a round
    float in orange and white bands, a deck, a tapering lattice tower of four leaning legs and a ring, and a red lamp
    in a cage on top."""
    size = (1, 1, 2)
    t = tx(paint="l7_prop_buoy_paint", white="l7_prop_buoy_white", steel="l7_prop_bunk_steel",
           lamp="l7_emergency_lens_red", dark="l7_prop_tar")
    b = [([6.5, 0, 6.5], [9.5, 8, 9.5], "steel"), ([5.5, 6, 5.5], [10.5, 9, 10.5], "dark"),   # ballast tail
         ([2, 9, 4], [14, 19, 12], "paint"), ([4, 9, 2], [12, 19, 14], "paint"),            # the float
         ([1.8, 13, 3.8], [14.2, 15.5, 12.2], "white"), ([3.8, 13, 1.8], [12.2, 15.5, 14.2], "white"),  # its band
         ([3, 19, 3], [13, 20, 13], "steel"),                                                 # deck
         ([5, 24, 5], [11, 25, 6], "steel"), ([5, 24, 10], [11, 25, 11], "steel"),            # the ring round the tower
         ([5, 24, 6], [6, 25, 10], "steel"), ([10, 24, 6], [11, 25, 10], "steel"),
         ([5.5, 27, 5.5], [10.5, 28, 10.5], "steel"),                                         # platform
         ([6.5, 28, 6.5], [9.5, 31, 9.5], "lamp"),                                            # the lamp
         ([6, 28, 6], [6.6, 31.5, 6.6], "steel"), ([9.4, 28, 6], [10, 31.5, 6.6], "steel"),   # its cage
         ([6, 28, 9.4], [6.6, 31.5, 10], "steel"), ([9.4, 28, 9.4], [10, 31.5, 10], "steel"),
         ([6, 31.5, 6], [10, 32, 10], "steel")]
    loose = [loose_at(size, [7.5, 20, 3.5], [8.5, 28, 4.5], "white", 22.5, "x", [8, 20, 4]),
             loose_at(size, [7.5, 20, 11.5], [8.5, 28, 12.5], "white", -22.5, "x", [8, 20, 12]),
             loose_at(size, [3.5, 20, 7.5], [4.5, 28, 8.5], "white", -22.5, "z", [4, 20, 8]),
             loose_at(size, [11.5, 20, 7.5], [12.5, 28, 8.5], "white", 22.5, "z", [12, 20, 8])]
    sculpt("l7_warning_buoy", size, b, t, loose=loose)
    for cell in (MODELS / "l7_warning_buoy_p1.json",):
        model = json.loads(cell.read_text(encoding="utf-8"))
        for el in model["elements"]:
            if el["faces"]["north"]["texture"] == "#lamp":
                el["light_emission"] = 12
        write_json(cell, model)


def island_loot(name, pools, bonus=None):
    """An island's own cache: opened by using it (core.Treasure), so no self-drop; each island kind has its own finds."""
    def item(n, w, lo=1, hi=1):
        e = {"type": "minecraft:item", "name": f"noclip_backrooms:{n}", "weight": w}
        if hi > 1:
            e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
        return e
    table = {"type": "minecraft:block", "pools": [{"rolls": {"type": "minecraft:uniform", "min": 2, "max": 4},
                                                   "entries": [item(*e) for e in pools]}],
             "random_sequence": f"noclip_backrooms:blocks/{name}"}
    if bonus:
        table["pools"].append({"rolls": 1, "entries": [item(bonus[0], 1)],
                               "conditions": [{"condition": "minecraft:random_chance", "chance": bonus[1]}]})
    write_json(LOOT / f"{name}.json", table)
    treasure_tags(name)


def office_cabinet():
    """Ceiling-fragment island: a steel filing cabinet, three drawers, one hanging open."""
    name = "l7_office_cabinet"
    t = tx(steel="l7_prop_bunk_steel", paper="l7_prop_wet_paper", dark="l7_prop_tar")
    e = [box([2, 0, 3], [14, 15, 15], "steel"),
         box([3, 10.5, 2.5], [13, 14, 3], "steel"), box([3, 6, 2.5], [13, 9.5, 3], "steel"),
         box([3, 1, -1], [13, 5, 3], "steel"), box([4, 4, -0.5], [12, 5.5, 2], "paper"),
         box([7, 12, 2], [9, 12.5, 2.5], "dark"), box([7, 7.5, 2], [9, 8, 2.5], "dark"), box([7, 3, -1.5], [9, 3.5, -1], "dark")]
    big_prop(name, [e], t, keep=False)
    island_loot(name, [("damp_paper_scrap", 5, 1, 3), ("almond_water", 3), ("battery_cell", 3), ("bandage", 2),
                       ("l7_thermal_pack", 1), ("flashlight_battery_pack", 1)], ("l7_wet_photo", 0.2))


def house_chest():
    """Sunken-house island: a blanket chest on the flooded ground floor, iron bands, the lid swollen shut."""
    name = "l7_house_chest"
    t = tx(wood="l7_prop_dark_wood", steel="l7_prop_bunk_steel")
    e = [box([1, 0, 3], [15, 9, 13], "wood"), box([0.5, 8.5, 2.5], [15.5, 11, 13.5], "wood"),
         box([3, 0, 2.5], [4.5, 11.2, 13.7], "steel"), box([11.5, 0, 2.5], [13, 11.2, 13.7], "steel"),
         box([7, 6, 2], [9, 9, 2.5], "steel")]
    big_prop(name, [e], t, keep=False)
    island_loot(name, [("rags", 4, 1, 3), ("bandage", 3), ("almond_water", 2), ("rotten_wood_strip", 3, 1, 3),
                       ("l7_thermal_pack", 2, 1, 2)], ("l7_inflatable_raft", 0.4))


def tower_locker():
    """Rusted-tower island: a tradesman's steel toolbox on the lamp platform."""
    name = "l7_tower_locker"
    t = tx(steel="l7_prop_bunk_steel", red="l7_prop_container", dark="l7_prop_tar")
    e = [box([1, 0, 4], [15, 8, 12], "red"), box([1.5, 8, 4.5], [14.5, 9, 11.5], "steel"),
         box([5, 9, 7.5], [6, 12, 8.5], "steel"), box([10, 9, 7.5], [11, 12, 8.5], "steel"), box([5, 11, 7.5], [11, 12, 8.5], "steel"),
         box([7, 5, 3.5], [9, 7, 4], "dark")]
    big_prop(name, [e], t, keep=False)
    island_loot(name, [("scrap_metal", 4, 1, 3), ("rusty_screws", 4, 1, 2), ("battery_cell", 3), ("l7_air_horn", 2),
                       ("l7_thermal_pack", 2), ("l7_diving_helmet", 1), ("flashlight", 1)])


def reef_cache():
    """Reef island: someone's stash in the grotto, a canvas bundle lashed to a driftwood plank."""
    name = "l7_reef_cache"
    t = tx(rag="l7_prop_tar_rag", wood="l7_prop_driftwood", rope="l7_prop_ash")
    e = [box([1, 0, 2], [15, 2, 14], "wood"), box([2.5, 2, 3.5], [13.5, 9, 12.5], "rag"),
         box([4, 9, 5], [12, 11, 11], "rag"), box([5, 0, 1.5], [6.5, 10, 14.5], "rope"), box([10, 0, 1.5], [11.5, 10, 14.5], "rope")]
    big_prop(name, [e], t, keep=False)
    island_loot(name, [("rotten_wood_strip", 3, 1, 3), ("rags", 3, 1, 2), ("almond_water", 2),
                       ("l7_thermal_pack", 2, 1, 2), ("l7_ballast_weight", 1), ("bandage", 1)], ("l7_wooden_raft", 0.5))


PROPS = [house_bookcase, coffee_table, house_chair, fluorescent_lamp,
         metal_bunk_bed, folding_chair, cabin_bookshelf, rickety_stairs, hull_hatch,
         driftwood_pile, scrap_pile, campfire_ash, stacked_wardrobe, tar_bedframe,
         gravity_water, glitch_shard, sideways_boat, broken_skiff, wreck_crate,
         jawed_skull, giant_ribcage, finned_leg, fish_skull, fish_spine, fish_tail, twisted_i_beam, electrical_box,
         bone_fragments, carpet_fiber, bubble_vent, buried_table, buried_chair, exits, captain_safe, drain_valve,
         helm_wheel, engine_telegraph, lifeboat_davit, crystal_chandelier, velvet_chair, ship_pipe, shipping_container,
         wrecked_bunk, ship_crate, emergency_light, ship_log, office_cabinet, house_chest, tower_locker, reef_cache,
         engine_piston, ship_phonograph, hull_porthole, biolum_barnacle, ship_stair, bronze_stair, pink_arch_stair, rusted_girder]


def main() -> None:
    PROP_SHAPES.clear()
    for make in TEXTURES:
        make()
    for make in PROPS:
        make()
    SHAPES_JSON.parent.mkdir(parents=True, exist_ok=True)
    ordered = {k: PROP_SHAPES[k] for k in sorted(PROP_SHAPES.keys())}
    SHAPES_JSON.write_text(json.dumps(ordered, separators=(",", ":")) + "\n", encoding="utf-8")
    img = np.asarray(Image.open(TEX / "l7_prop_book_spines.png"))
    assert img.shape[:2] == (P, P), "props are 64"
    assert np.allclose(fbm(1)[0], fbm(1)[0]) and abs(float(fbm(1)[:, 0].mean() - fbm(1)[:, -1].mean())) < 0.08, "noise tiles"
    print("wrote", len(TEXTURES), "textures,", len(PROPS), "props, and", len(ordered), "part shapes")


if __name__ == "__main__":
    main()
