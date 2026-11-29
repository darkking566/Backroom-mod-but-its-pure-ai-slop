"""The story's assets (docs/1-遊戲玩法/README.md, "M.E.G. 任務主線" and "第一趟：跟著纜線走"):
the first trip's cable and glowing door (textures: 64 px for the cable, a prop; 128 px for the door, with labPBR
_n/_s; models, blockstates, item models), and the language lines (the writing on the walls, the researchers' notes,
the main quest's assignments, the extra contracts, the messages).

Run:  py tools/make_story.py
Safe to run again: it rewrites only its own files, and adds language lines only if they are missing.
"""

import json
import math
import re
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/noclip_backrooms"
TEX = ASSETS / "textures/block/story"
DOCS = ROOT / "docs/1-遊戲玩法/README.md"
CATEGORY = {"指路": "guide", "有東西": "thing", "迷失": "lost", "研究員": "team", "伏筆": "hint"}


def write_json(path: Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf8")


def flat_maps(name: str, size: int, height: np.ndarray, smooth: float, glow: np.ndarray | None = None) -> None:
    """labPBR normal (from a height map) and specular maps."""
    gx = np.roll(height, -1, axis=1) - np.roll(height, 1, axis=1)
    gy = np.roll(height, -1, axis=0) - np.roll(height, 1, axis=0)
    nx, ny = -gx * 0.5, -gy * 0.5
    n = np.stack([(nx * 0.5 + 0.5) * 255, (ny * 0.5 + 0.5) * 255, np.full_like(nx, 255), np.full_like(nx, 255)], -1)
    Image.fromarray(np.clip(n, 0, 255).astype(np.uint8), "RGBA").save(TEX / f"{name}_n.png")
    g = np.zeros((size, size)) if glow is None else glow
    s = np.stack([np.full((size, size), smooth * 255), np.full((size, size), 10), np.zeros((size, size)), np.clip(g * 254, 0, 254)], -1)
    Image.fromarray(s.astype(np.uint8), "RGBA").save(TEX / f"{name}_s.png")


def cable(corner: bool) -> None:
    """A thick black cable with yellow bands, lying across the block: straight north-south, or from north round to east."""
    size, width = 64, 9
    rng = np.random.default_rng(7 if corner else 3)
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    centre = size / 2
    if corner:
        # A quarter circle round the north-east corner, from the middle of the north edge to the middle of the east edge.
        d.arc((centre, -centre, size + centre, centre), 90, 180, fill=255, width=width)
    else:
        d.rectangle((centre - width / 2, 0, centre + width / 2, size), fill=255)
    m = np.array(mask) > 0
    ys, xs = np.mgrid[0:size, 0:size]
    # How far along the cable each pixel is, for the yellow bands.
    if corner:
        along = ((np.degrees(np.arctan2(ys + 0.0, size - xs)) % 90) / 90) * (math.pi * centre / 2)
    else:
        along = ys.astype(float)
    band = (np.floor(along / 6) % 2 == 0)
    # Rounded: lighter along the middle of the cable, darker at its sides.
    if corner:
        r = np.hypot(xs - size, ys)
        across = np.abs(r - centre) / (width / 2)
    else:
        across = np.abs(xs - centre + 0.5) / (width / 2)
    shade = np.clip(1.0 - across ** 2 * 0.55, 0.35, 1.0)
    noise = rng.normal(0, 0.06, (size, size))
    black = np.array([30, 28, 26]) * (shade + noise)[..., None]
    yellow = np.array([206, 160, 34]) * (shade + noise)[..., None]
    rgb = np.where(band[..., None], yellow, black)
    rgba = np.zeros((size, size, 4))
    rgba[..., :3] = np.clip(rgb, 0, 255)
    rgba[..., 3] = m * 255
    name = "guide_cable_corner" if corner else "guide_cable_straight"
    Image.fromarray(rgba.astype(np.uint8), "RGBA").save(TEX / f"{name}.png")
    flat_maps(name, size, shade * m * 3.0, 0.35)


def door() -> None:
    """A plain steel door, white light coming round its edges and through its wired-glass window."""
    w, h = 128, 256
    rng = np.random.default_rng(11)
    base = np.full((h, w, 3), (196, 200, 196), float)
    base += rng.normal(0, 4, (h, w, 1))
    ys, xs = np.mgrid[0:h, 0:w]
    glow = np.zeros((h, w))
    # The frame: light leaks round the door's edges.
    edge = (xs < 6) | (xs >= w - 6) | (ys < 6)
    base[edge] = (250, 252, 240)
    glow[edge] = 1.0
    # Panel lines and the kick plate.
    for x0 in (14, w - 15):
        base[20:h - 10, x0] *= 0.82
    base[h - 46:h - 10, 14:w - 14] *= 0.9
    # The window, high up: glowing, crossed by wire.
    win = (xs >= 36) & (xs < 92) & (ys >= 40) & (ys < 110)
    base[win] = (255, 250, 222)
    glow[win] = 1.0
    wire = win & (((xs - 36) % 8 == 0) | ((ys - 40) % 8 == 0))
    base[wire] = (150, 150, 140)
    glow[wire] = 0.4
    # The bar handle.
    base[150:158, 20:108] = (150, 154, 150)
    img = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), "RGB")
    draw = ImageDraw.Draw(img)
    # "M.E.G." stencilled under the window.
    draw.text((44, 118), "M.E.G.", fill=(70, 80, 90))
    img = img.filter(ImageFilter.GaussianBlur(0.4))
    height = np.zeros((h, w))
    height[20:h - 10, 14:w - 14] = 1.0
    height[150:158, 20:108] = 2.0
    for half, (top, bottom) in (("upper", (0, 128)), ("lower", (128, 256))):
        name = f"guide_door_{half}"
        img.crop((0, top, w, bottom)).save(TEX / f"{name}.png")
        flat_maps(name, 128, height[top:bottom] * 2, 0.55, glow[top:bottom])


# The cable as a detailed industrial research bundle (2026-11-29, Plan A):
# - 64x64 labPBR texture sheet (matte ribbed black rubber trunk, warm yellow telemetry cord, silver woven duct tape,
#   yellow-black hazard tape, rubber cable-protector ramp, steel zip-tie clamps, gunmetal field junction box with a
#   subtle labPBR-emissive amber/red power LED, and yellow M.E.G. marker sleeves).
# - Smooth tangent-rotated octagonal-profile segments (zero staircase edges) plus weighted random floor variants:
#   zip-tied bundles, draped silver duct tape & hazard tape hold-downs, slack loops, cable ramps, and inline splice boxes.
# - Every piece enters and exits at the exact canonical block-edge anchor (8, 0) / (8, 16) / (16, 8) at y=0, so every
#   straight and corner variant joins seamlessly across any 90/180/270 degree rotation.
MAIN_W, MAIN_H = 1.92, 1.80
CORE_V_W = 1.14
CORE_H_Y0, CORE_H_Y1 = 0.34, 1.46
SEC_W, SEC_H = 0.84, 0.78

# UV rectangles on the 64x64 guide_cable_skin.png atlas (1 UV unit = 4 pixels, padded to prevent mipmap bleed).
UV_BLACK_TOP = [0.5, 0.5, 7.25, 3.5]
UV_BLACK_SIDE = [0.5, 4.25, 7.25, 7.25]
UV_BLACK_END = [1.0, 5.0, 3.0, 7.0]
UV_YELLOW_TOP = [8.5, 0.5, 15.25, 1.75]
UV_YELLOW_SIDE = [8.5, 2.25, 15.25, 3.5]
UV_HAZARD = [8.5, 4.5, 15.25, 7.25]
UV_DUCT = [0.5, 8.5, 7.25, 11.25]
UV_DUCT_SIDE = [1.0, 9.0, 6.75, 10.75]
UV_RAMP_TREAD = [0.5, 12.5, 5.25, 15.25]
UV_RAMP_YELLOW = [5.75, 12.5, 7.5, 15.25]
UV_BOX_TOP = [8.25, 8.25, 12.5, 12.5]
UV_BOX_SIDE = [8.75, 9.0, 12.0, 11.0]
UV_CLAMP = [13.5, 8.5, 15.25, 11.25]
UV_LED = [13.25, 12.25, 15.5, 14.5]
UV_TAG = [8.5, 13.5, 12.25, 15.25]


def cable_skin() -> None:
    """64x64 labPBR 1.3 atlas for the industrial cable bundle, tapes, clamps, ramp, and inline junction box."""
    S = 64
    rng = np.random.default_rng(29)
    rgb = np.zeros((S, S, 3), dtype=np.float32)
    height = np.full((S, S), 0.5, dtype=np.float32)
    smooth = np.full((S, S), 0.30, dtype=np.float32)
    f0 = np.full((S, S), 10.0, dtype=np.float32)
    porosity = np.full((S, S), 12.0, dtype=np.float32)
    glow = np.zeros((S, S), dtype=np.float32)

    def paint_tile(x0: int, y0: int, x1: int, y1: int):
        return np.mgrid[y0:y1, x0:x1]

    # 1. Tile A (0..32, 0..32): Matte ribbed black heavy industrial rubber cable
    # Top half (y 0..16): lighter crown + longitudinal extrusion grain + fine molded ribbing + carpet dust
    yy, xx = paint_tile(0, 0, 32, 16)
    u_across = (yy - 7.5) / 7.5
    crown = np.clip(1.0 - 0.32 * (u_across ** 2), 0.55, 1.0)
    ribs = 0.5 + 0.5 * np.sin(xx * (math.pi / 2.0))
    grain = rng.normal(0, 0.04, (16, 32))
    dust = np.clip(rng.normal(0.0, 1.0, (16, 32)), 0, 1) * 0.14
    base_top = np.array([44, 43, 45], dtype=np.float32)
    rgb[0:16, 0:32] = base_top * (crown * (0.92 + 0.08 * ribs) + grain)[..., None] + dust[..., None] * np.array([96, 86, 62])
    height[0:16, 0:32] = 0.48 + 0.34 * crown + 0.07 * ribs + grain * 0.25
    smooth[0:16, 0:32] = np.clip(0.36 * crown - dust * 0.7 + 0.04 * ribs, 0.14, 0.44)
    porosity[0:16, 0:32] = 10.0

    # Bottom half (y 16..32): darker rubber sides with deeper transverse scuffing
    yy, xx = paint_tile(0, 16, 32, 32)
    u_side = (yy - 23.5) / 7.5
    side_shade = np.clip(0.95 - 0.30 * (u_side ** 2), 0.50, 0.95)
    ribs_s = 0.5 + 0.5 * np.sin(xx * (math.pi / 2.0))
    grain_s = rng.normal(0, 0.045, (16, 32))
    rgb[16:32, 0:32] = np.array([29, 28, 30], dtype=np.float32) * (side_shade * (0.90 + 0.10 * ribs_s) + grain_s)[..., None]
    height[16:32, 0:32] = 0.42 + 0.28 * side_shade + 0.08 * ribs_s
    smooth[16:32, 0:32] = np.clip(0.26 * side_shade + 0.05 * ribs_s, 0.12, 0.36)

    # 2. Tile B1 (32..64, 0..16): Warm weathered mustard-yellow insulated telemetry cord
    yy, xx = paint_tile(32, 0, 64, 16)
    is_top = yy < 8
    across_y = np.where(is_top, (yy - 3.5) / 3.5, (yy - 11.5) / 3.5)
    cyl_y = np.clip(1.0 - 0.36 * (across_y ** 2), 0.52, 1.0)
    braid = 0.5 + 0.5 * np.sin((xx + yy * 1.5) * (math.pi / 2.5))
    grime = np.clip(rng.normal(0.0, 1.0, (16, 32)), 0, 1) * 0.18
    col_y = np.where(is_top[..., None], np.array([218, 170, 42]), np.array([170, 130, 30]))
    rgb[0:16, 32:64] = col_y * (cyl_y * (0.92 + 0.08 * braid) * (1.0 - grime))[..., None]
    height[0:16, 32:64] = 0.46 + 0.36 * cyl_y + 0.07 * braid
    smooth[0:16, 32:64] = np.clip(0.48 * cyl_y - grime * 0.9, 0.18, 0.56)
    porosity[0:16, 32:64] = 6.0

    # 3. Tile B2 (32..64, 16..32): Yellow-black diagonal hazard warning tape with creases and scuffs
    yy, xx = paint_tile(32, 16, 64, 32)
    diag = ((xx - 32) + (yy - 16)) % 10
    is_yellow = diag < 5
    crease = 0.5 + 0.5 * np.sin((xx - 32) * 0.8 + np.sin((yy - 16) * 0.6) * 1.8)
    scuff = np.clip(rng.normal(0.0, 1.0, (16, 32)), 0, 1) * 0.20
    hz_y = np.array([224, 176, 36], dtype=np.float32)
    hz_b = np.array([30, 29, 31], dtype=np.float32)
    hz_rgb = np.where(is_yellow[..., None], hz_y, hz_b)
    rgb[16:32, 32:64] = hz_rgb * (0.90 + 0.10 * crease - scuff * 0.55)[..., None]
    height[16:32, 32:64] = 0.54 + 0.14 * crease - 0.05 * scuff
    smooth[16:32, 32:64] = np.clip(0.62 - scuff * 1.2, 0.24, 0.68)
    porosity[16:32, 32:64] = 4.0

    # 4. Tile C1 (0..32, 32..48): Silver-grey woven cloth duct tape (Kane Pixels floor tape)
    yy, xx = paint_tile(0, 32, 32, 48)
    weave_x = np.sin(xx * math.pi)
    weave_y = np.sin(yy * math.pi)
    weave = 0.5 + 0.25 * (weave_x + weave_y)
    fold = 0.5 + 0.5 * np.sin((xx * 0.45) + (yy - 32) * 0.25)
    edge_wear = np.clip(np.abs((yy - 39.5) / 7.5), 0, 1)
    damp = (edge_wear ** 2) * 0.18 + np.clip(rng.normal(0, 0.7, (16, 32)), 0, 1) * 0.08
    duct_base = np.array([158, 161, 155], dtype=np.float32)
    rgb[32:48, 0:32] = duct_base * (0.88 + 0.08 * weave + 0.06 * fold)[..., None] - damp[..., None] * np.array([34, 38, 46])
    height[32:48, 0:32] = 0.50 + 0.09 * weave + 0.16 * fold - 0.08 * (edge_wear ** 2)
    smooth[32:48, 0:32] = np.clip(0.58 + 0.08 * fold - damp * 1.1, 0.28, 0.68)
    f0[32:48, 0:32] = 14.0
    porosity[32:48, 0:32] = 8.0

    # 5. Tile C2 (0..32, 48..64): Heavy rubber cable protector ramp (left 0..22 dark tread, right 22..32 yellow safety lid)
    yy, xx = paint_tile(0, 48, 22, 64)
    diamond = ((xx + yy) % 4 == 0) | ((xx - yy) % 4 == 0)
    tread_noise = rng.normal(0, 0.04, (16, 22))
    rgb[48:64, 0:22] = np.where(diamond[..., None], np.array([50, 50, 52]), np.array([32, 32, 34])) * (1.0 + tread_noise)[..., None]
    height[48:64, 0:22] = np.where(diamond, 0.78, 0.34)
    smooth[48:64, 0:22] = np.where(diamond, 0.28, 0.16)
    porosity[48:64, 0:22] = 16.0

    yy, xx = paint_tile(22, 48, 32, 64)
    rib_y = (yy % 3 == 0)
    wear_y = np.clip(rng.normal(0.0, 0.8, (16, 10)), 0, 1) * 0.18
    rgb[48:64, 22:32] = np.where(rib_y[..., None], np.array([196, 152, 32]), np.array([224, 178, 42])) * (1.0 - wear_y)[..., None]
    height[48:64, 22:32] = np.where(rib_y, 0.72, 0.44)
    smooth[48:64, 22:32] = np.clip(0.38 - wear_y, 0.16, 0.44)

    # 6. Tile D1 (32..52, 32..52): Brushed dark olive-gunmetal weatherproof field junction box + 4 corner bolts
    yy, xx = paint_tile(32, 32, 52, 52)
    lx, ly = xx - 32, yy - 32
    brushed = rng.normal(0, 0.035, (20, 20)) + 0.03 * np.sin(lx * 1.4)
    border = (lx <= 1) | (lx >= 18) | (ly <= 1) | (ly >= 18)
    seam = (lx == 2) | (lx == 17) | (ly == 2) | (ly == 17)
    bolt = ((lx == 4) | (lx == 15)) & ((ly == 4) | (ly == 15))
    stencil = (ly >= 12) & (ly <= 13) & (lx >= 5) & (lx <= 14) & ((lx % 2) == 1)
    box_col = np.full((20, 20, 3), (72, 76, 73), dtype=np.float32) * (1.0 + brushed)[..., None]
    box_col[border] *= 0.82
    box_col[seam] *= 0.65
    box_col[bolt] = (145, 149, 152)
    box_col[stencil] = (205, 168, 52)
    rgb[32:52, 32:52] = box_col
    h_box = np.full((20, 20), 0.56, dtype=np.float32)
    h_box[border] = 0.70
    h_box[seam] = 0.28
    h_box[bolt] = 0.88
    height[32:52, 32:52] = h_box
    s_box = np.full((20, 20), 0.42, dtype=np.float32)
    s_box[bolt] = 0.72
    s_box[seam] = 0.18
    smooth[32:52, 32:52] = s_box
    f0_box = np.full((20, 20), 22.0, dtype=np.float32)
    f0_box[bolt] = 230.0
    f0[32:52, 32:52] = f0_box
    porosity[32:52, 32:52] = 6.0

    # 7. Tile D2 (52..64, 32..48): Dark steel cable clamps / zip-tie ratchet ribbing
    yy, xx = paint_tile(52, 32, 64, 48)
    tooth = (yy % 2 == 0)
    rgb[32:48, 52:64] = np.where(tooth[..., None], np.array([76, 80, 84]), np.array([44, 46, 49]))
    height[32:48, 52:64] = np.where(tooth, 0.78, 0.36)
    smooth[32:48, 52:64] = np.where(tooth, 0.64, 0.36)
    f0[32:48, 52:64] = np.where(tooth, 226.0, 24.0)

    # 8. Tile D3 (52..64, 48..64): Dark rubber bezel + subtle glowing amber-red status LED
    yy, xx = paint_tile(52, 48, 64, 64)
    dx, dy = xx - 57.5, yy - 53.5
    r = np.hypot(dx, dy)
    rgb[48:64, 52:64] = np.array([34, 35, 37], dtype=np.float32)
    ring = (r >= 2.2) & (r <= 3.6)
    lens = r < 2.2
    core = r < 1.3
    rgb[48:64, 52:64][ring] = (64, 66, 68)
    rgb[48:64, 52:64][lens] = (198, 64, 24)
    rgb[48:64, 52:64][core] = (255, 138, 48)
    height[48:64, 52:64] = np.where(lens, 0.85, np.where(ring, 0.68, 0.40))
    smooth[48:64, 52:64] = np.where(lens, 0.88, 0.35)
    glow[48:64, 52:64] = np.where(core, 0.88, np.where(lens, 0.55, 0.0))

    # 9. Tile D4 (32..52, 52..64): Yellow M.E.G. identification marker sleeve with printed stencil marks
    yy, xx = paint_tile(32, 52, 52, 64)
    lx, ly = xx - 32, yy - 52
    bar = ((ly == 5) | (ly == 6)) & (lx >= 4) & (lx <= 15) & ((lx % 3) != 0)
    edge_t = (ly <= 1) | (ly >= 10)
    tag_col = np.full((12, 20, 3), (222, 178, 42), dtype=np.float32) * (1.0 + rng.normal(0, 0.04, (12, 20, 1)))
    tag_col[bar] = (34, 32, 30)
    tag_col[edge_t] *= 0.86
    rgb[52:64, 32:52] = tag_col
    height[52:64, 32:52] = np.where(edge_t, 0.42, 0.66)
    smooth[52:64, 32:52] = 0.52

    Image.fromarray(np.clip(np.rint(rgb), 0, 255).astype(np.uint8), "RGB").save(TEX / "guide_cable_skin.png")

    # labPBR 1.3 normal (_n): R=nx, G=ny, B=AO/crevice, A=height
    gx = (np.roll(height, -1, axis=1) - np.roll(height, 1, axis=1)) * 1.8
    gy = (np.roll(height, -1, axis=0) - np.roll(height, 1, axis=0)) * 1.8
    nx, ny = -gx, -gy
    nz = np.ones_like(nx)
    nlen = np.sqrt(nx * nx + ny * ny + nz * nz)
    nx, ny = nx / nlen, ny / nlen
    crevice = np.clip(0.84 + 0.16 * height, 0.68, 1.0)
    h_map = np.clip(0.84 + 0.16 * height, 0.0, 1.0)
    n_img = np.stack([(nx * 0.5 + 0.5) * 255, (ny * 0.5 + 0.5) * 255, crevice * 255, h_map * 255], axis=-1)
    Image.fromarray(np.clip(np.rint(n_img), 0, 255).astype(np.uint8), "RGBA").save(TEX / "guide_cable_skin_n.png")

    # labPBR 1.3 specular (_s): R=smoothness, G=F0, B=porosity, A=255 (no emission) or 1..254 (emissive LED only)
    s_alpha = np.where(glow > 0.01, np.clip(np.rint(glow * 254.0), 1, 254), 255.0)
    s_img = np.stack([np.clip(smooth, 0, 1) * 255, np.clip(f0, 0, 255), np.clip(porosity, 0, 64), s_alpha], axis=-1)
    Image.fromarray(np.clip(np.rint(s_img), 0, 255).astype(np.uint8), "RGBA").save(TEX / "guide_cable_skin_s.png")


def _r3(v: float) -> float:
    return round(float(v), 3)


def _oriented_box(mx: float, y0: float, mz: float, length: float, width: float, height: float,
                  dx: float, dz: float, uv_top: list[float], uv_side: list[float],
                  uv_end: list[float] | None = None, cap_start: bool = False, cap_end: bool = False,
                  origin_override: tuple[float, float, float] | None = None,
                  angle_override: tuple[str, float] | None = None) -> dict:
    """A cuboid aligned with horizontal direction (dx, dz), always keeping Minecraft rotation inside [-45, +45]."""
    along_z = abs(dz) >= abs(dx)
    if angle_override is not None:
        axis_mode, angle = angle_override
        along_z = (axis_mode == "z")
    elif along_z:
        sign = 1.0 if dz >= 0 else -1.0
        angle = math.degrees(math.atan2(dx * sign, dz * sign))
    else:
        sign = 1.0 if dx >= 0 else -1.0
        angle = -math.degrees(math.atan2(dz * sign, dx * sign))
    angle = max(-45.0, min(45.0, angle))

    if along_z:
        frm = [_r3(mx - width / 2), _r3(y0), _r3(mz - length / 2)]
        to = [_r3(mx + width / 2), _r3(y0 + height), _r3(mz + length / 2)]
        faces: dict[str, dict] = {
            "up": {"uv": uv_top, "texture": "#skin"},
            "down": {"uv": uv_side, "texture": "#skin"},
            "east": {"uv": uv_side, "texture": "#skin"},
            "west": {"uv": uv_side, "texture": "#skin"},
        }
        if cap_start:
            faces["north"] = {"uv": uv_end or uv_side, "texture": "#skin"}
        if cap_end:
            faces["south"] = {"uv": uv_end or uv_side, "texture": "#skin"}
    else:
        frm = [_r3(mx - length / 2), _r3(y0), _r3(mz - width / 2)]
        to = [_r3(mx + length / 2), _r3(y0 + height), _r3(mz + width / 2)]
        faces = {
            "up": {"uv": uv_top, "texture": "#skin", "rotation": 90},
            "down": {"uv": uv_side, "texture": "#skin", "rotation": 90},
            "north": {"uv": uv_side, "texture": "#skin"},
            "south": {"uv": uv_side, "texture": "#skin"},
        }
        if cap_start:
            faces["west"] = {"uv": uv_end or uv_side, "texture": "#skin"}
        if cap_end:
            faces["east"] = {"uv": uv_end or uv_side, "texture": "#skin"}

    elem: dict = {"from": frm, "to": to, "faces": faces}
    if abs(angle) > 0.15:
        ox, oy, oz = origin_override if origin_override is not None else (mx, y0, mz)
        elem["rotation"] = {"origin": [_r3(ox), _r3(oy), _r3(oz)], "axis": "y", "angle": _r3(angle)}
    return elem


def _cable_path(points: list[tuple[float, float, float]], elements: list[dict],
                main: bool = True, sleeve_seg: int = -1, overlap: float = 0.26) -> None:
    """Emits smooth tangent-rotated segments along a 3D polyline; main cables use a chamfered 8-sided profile."""
    n = len(points) - 1
    for i in range(n):
        x0, y0, z0 = points[i]
        x1, y1, z1 = points[i + 1]
        mx, my, mz = (x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5
        dx, dz = x1 - x0, z1 - z0
        seg_len = math.hypot(dx, dz) + (overlap if 0 < i < n - 1 else overlap * 0.5)
        jitter = 0.004 if (i % 2 == 1) else 0.0
        cap_s = (i == 0)
        cap_e = (i == n - 1)
        if main:
            uv_t = UV_TAG if i == sleeve_seg else UV_BLACK_TOP
            uv_s = UV_TAG if i == sleeve_seg else UV_BLACK_SIDE
            # Vertical core + horizontal wider shoulders form an 8-sided rounded industrial cable profile.
            elements.append(_oriented_box(mx, my + jitter, mz, seg_len, CORE_V_W, MAIN_H, dx, dz,
                                          uv_t, uv_s, UV_BLACK_END, cap_s, cap_e))
            elements.append(_oriented_box(mx, my + CORE_H_Y0 + jitter, mz, seg_len, MAIN_W, CORE_H_Y1 - CORE_H_Y0, dx, dz,
                                          uv_t, uv_s, UV_BLACK_END, cap_s, cap_e))
        else:
            elements.append(_oriented_box(mx, my + jitter, mz, seg_len, SEC_W, SEC_H, dx, dz,
                                          UV_YELLOW_TOP, UV_YELLOW_SIDE, UV_YELLOW_SIDE, cap_s, cap_e))


def _zip_tie(cx: float, cy: float, cz: float, dx: float, dz: float, elements: list[dict]) -> None:
    """A tight steel/nylon clamp collar wrapped cleanly around the main cable."""
    elements.append(_oriented_box(cx, max(0.0, cy - 0.02), cz, 0.55, MAIN_W + 0.24, MAIN_H + 0.16,
                                  dx, dz, UV_CLAMP, UV_CLAMP, UV_CLAMP, True, True))


def _tape_strap(cx: float, cy: float, cz: float, dx: float, dz: float, skew_deg: float,
                hazard: bool, elements: list[dict], span: float = 5.4, tape_w: float = 1.65,
                y_lift: float = 0.0) -> None:
    """A 5-piece draped floor tape strip (carpet wings + cheek skirts + top crown) rotating rigidly as one strap."""
    # Perpendicular to the cable tangent (dx, dz), plus a small organic hand-applied skew.
    px, pz = -dz, dx
    plen = math.hypot(px, pz)
    if plen < 1e-4:
        px, pz = 1.0, 0.0
    else:
        px, pz = px / plen, pz / plen
    rad = math.radians(skew_deg)
    rx = px * math.cos(rad) + pz * math.sin(rad)
    rz = -px * math.sin(rad) + pz * math.cos(rad)

    along_z = abs(rz) >= abs(rx)
    if along_z:
        sign = 1.0 if rz >= 0 else -1.0
        angle = max(-45.0, min(45.0, math.degrees(math.atan2(rx * sign, rz * sign))))
        axis_mode = "z"
    else:
        sign = 1.0 if rx >= 0 else -1.0
        angle = max(-45.0, min(45.0, -math.degrees(math.atan2(rz * sign, rx * sign))))
        axis_mode = "x"

    uv_top = UV_HAZARD if hazard else UV_DUCT
    uv_side = UV_HAZARD if hazard else UV_DUCT_SIDE
    origin = (cx, 0.0, cz)
    base_y = 0.02 + y_lift
    crown_y = cy + MAIN_H + 0.04 + y_lift
    half_c = MAIN_W * 0.56
    wing = max(0.9, span * 0.5 - half_c)
    t = 0.13

    def piece(off: float, p_len: float, y0: float, h: float) -> dict:
        if along_z:
            pmx, pmz = cx, cz + off
        else:
            pmx, pmz = cx + off, cz
        return _oriented_box(pmx, y0, pmz, p_len, tape_w, h, rx, rz, uv_top, uv_side, uv_side,
                             True, True, origin_override=origin, angle_override=(axis_mode, angle))

    # Left wing flat on carpet, left cheek climbing cable, top bridge over cable, right cheek, right wing.
    elements.append(piece(-(half_c + wing * 0.5), wing + 0.08, base_y, t))
    elements.append(piece(-half_c, 0.22, base_y, crown_y + t - base_y))
    elements.append(piece(0.0, half_c * 2.0 + 0.14, crown_y, t))
    elements.append(piece(half_c, 0.22, base_y, crown_y + t - base_y))
    elements.append(piece(half_c + wing * 0.5, wing + 0.08, base_y, t))


def _protector_ramp(cx: float, cz: float, elements: list[dict]) -> None:
    """Heavy industrial rubber floor cable-protector ramp straddling a straight north-south bundle."""
    # Stepped beveled slopes on left & right, wide yellow safety lid on top.
    def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float, uv_t: list[float], uv_s: list[float]) -> dict:
        return {"from": [_r3(x0), _r3(y0), _r3(z0)], "to": [_r3(x1), _r3(y1), _r3(z1)],
                "faces": {f: {"uv": uv_t if f == "up" else uv_s, "texture": "#skin"}
                          for f in ("up", "down", "north", "south", "east", "west")}}

    z0, z1 = cz - 3.6, cz + 3.6
    # Outer low skirts
    elements.append(box(cx - 4.1, 0.0, z0, cx - 2.6, 0.65, z1, UV_RAMP_TREAD, UV_RAMP_TREAD))
    elements.append(box(cx + 2.6, 0.0, z0, cx + 4.1, 0.65, z1, UV_RAMP_TREAD, UV_RAMP_TREAD))
    # Mid shoulders
    elements.append(box(cx - 2.8, 0.65, z0, cx - 1.5, 1.45, z1, UV_RAMP_TREAD, UV_RAMP_TREAD))
    elements.append(box(cx + 1.5, 0.65, z0, cx + 2.8, 1.45, z1, UV_RAMP_TREAD, UV_RAMP_TREAD))
    # Central yellow safety hatch over the cable
    elements.append(box(cx - 1.75, 1.45, z0 + 0.15, cx + 1.75, 2.15, z1 - 0.15, UV_RAMP_YELLOW, UV_RAMP_TREAD))


def _junction_box(cx: float, cy: float, cz: float, dx: float, dz: float, elements: list[dict]) -> None:
    """Compact M.E.G. inline weatherproof splice / repeater box with steel glands and dim glowing power LED."""
    y0 = max(0.0, cy)
    # Main brushed gunmetal housing
    elements.append(_oriented_box(cx, y0, cz, 4.4, 3.6, 2.25, dx, dz,
                                  UV_BOX_TOP, UV_BOX_SIDE, UV_BOX_SIDE, True, True))
    # Raised lid lip
    elements.append(_oriented_box(cx, y0 + 2.25, cz, 3.9, 3.1, 0.22, dx, dz,
                                  UV_BOX_TOP, UV_BOX_SIDE, UV_BOX_SIDE, True, True))
    # Dual steel cable strain-relief glands at both ends
    elements.append(_oriented_box(cx, y0 + 0.25, cz, 5.6, 1.85, 1.55, dx, dz,
                                  UV_CLAMP, UV_CLAMP, UV_CLAMP, True, True))
    # Recessed amber/red power indicator LED on top corner (emissive in labPBR _s.png)
    elements.append(_oriented_box(cx + 0.85, y0 + 2.47, cz - 0.95, 0.65, 0.65, 0.16, dx, dz,
                                  UV_LED, UV_CLAMP, UV_CLAMP, True, True))


def _straight_pts(bend: float, rise: float, humps: int, steps: int = 8) -> list[tuple[float, float, float]]:
    """C1-smooth north-south curve entering at (8,0) and exiting at (8,16) with pure N-S tangents."""
    pts = []
    for k in range(steps + 1):
        t = k / steps
        z = t * 16.0
        s = math.sin(math.pi * t)
        x = 8.0 + bend * (s * s)
        y = rise * (math.sin(math.pi * t * humps) ** 2)
        pts.append((x, y, z))
    return pts


def _sec_straight_pts(main_pts: list[tuple[float, float, float]], side: float, amp: float,
                      crossover: bool = False) -> list[tuple[float, float, float]]:
    n = len(main_pts) - 1
    out = []
    for k, (mx, my, mz) in enumerate(main_pts):
        t = k / n
        env = math.sin(math.pi * t) ** 2
        if crossover:
            off = side * amp * math.sin(2.0 * math.pi * t) * math.sin(math.pi * t) * 0.95
            y = my + (MAIN_H * 0.72 if 0.35 <= t <= 0.65 else 0.04) * env
        else:
            off = side * amp * env
            y = max(0.0, my * 0.65)
        out.append((mx + off, y, mz))
    return out


def _corner_pts(bulge: float, rise: float, steps: int = 6) -> list[tuple[float, float, float]]:
    """C1-smooth cubic Bezier quarter-turn from (8,0) heading South to (16,8) heading East."""
    # Exact circular-arc handle length is 4/3*(sqrt(2)-1)*8 ~= 4.418; bulge adjusts tightness smoothly.
    k_handle = max(2.6, min(6.2, 4.42 - bulge * 1.15))
    p0, p1, p2, p3 = (8.0, 0.0), (8.0, k_handle), (16.0 - k_handle, 8.0), (16.0, 8.0)
    pts = []
    for i in range(steps + 1):
        t = i / steps
        u = 1.0 - t
        x = u**3 * p0[0] + 3 * u**2 * t * p1[0] + 3 * u * t**2 * p2[0] + t**3 * p3[0]
        z = u**3 * p0[1] + 3 * u**2 * t * p1[1] + 3 * u * t**2 * p2[1] + t**3 * p3[1]
        y = rise * (math.sin(math.pi * t) ** 2)
        pts.append((x, y, z))
    return pts


def _sec_corner_pts(main_pts: list[tuple[float, float, float]], side: float, amp: float) -> list[tuple[float, float, float]]:
    n = len(main_pts) - 1
    out = []
    for k, (mx, my, mz) in enumerate(main_pts):
        t = k / n
        env = math.sin(math.pi * t) ** 2
        _, _, _, dx, dz = _sample_tangent(main_pts, k)
        dlen = math.hypot(dx, dz) or 1.0
        # Normal perpendicular to the curve tangent
        nx, nz = -dz / dlen, dx / dlen
        off = side * amp * env
        out.append((mx + nx * off, max(0.0, my * 0.6), mz + nz * off))
    return out


def _sample_tangent(pts: list[tuple[float, float, float]], idx: int) -> tuple[float, float, float, float, float]:
    i0 = max(0, idx - 1)
    i1 = min(len(pts) - 1, idx + 1)
    cx, cy, cz = pts[idx]
    return cx, cy, cz, pts[i1][0] - pts[i0][0], pts[i1][2] - pts[i0][2]


def cable_models() -> list[tuple[str, int]]:
    block = ASSETS / "models/block/story"
    textures = {"skin": "noclip_backrooms:block/story/guide_cable_skin",
                "particle": "noclip_backrooms:block/story/guide_cable_skin"}
    # Clean any legacy cable model jsons before writing the new set.
    for old in list(block.glob("guide_cable_*.json")):
        old.unlink()
    for old in ("guide_cable_straight", "guide_cable_corner"):
        for f in (TEX / f"{old}.png", TEX / f"{old}_n.png", TEX / f"{old}_s.png"):
            if f.exists():
                f.unlink()

    straight_specs: list[tuple[str, int, list[dict]]] = []

    # Straight 0 (w=6): Natural curved dual-cord bundle with zip-ties & yellow M.E.G. marker sleeve
    e: list[dict] = []
    mp = _straight_pts(1.5, 0.55, 1)
    _cable_path(mp, e, main=True, sleeve_seg=4)
    _cable_path(_sec_straight_pts(mp, +1.0, 1.45), e, main=False)
    for idx in (2, 6):
        cx, cy, cz, dx, dz = _sample_tangent(mp, idx)
        _zip_tie(cx, cy, cz, dx, dz, e)
    straight_specs.append(("guide_cable_straight_0", 6, e))

    # Straight 1 (w=6): Opposite gentle curve pinned to carpet with two angled silver cloth duct tape strips
    e = []
    mp = _straight_pts(-1.7, 0.22, 1)
    _cable_path(mp, e, main=True)
    _cable_path(_sec_straight_pts(mp, -1.0, 1.35), e, main=False)
    for idx, skew in ((2, 13.0), (6, -11.0)):
        cx, cy, cz, dx, dz = _sample_tangent(mp, idx)
        _tape_strap(cx, cy, cz, dx, dz, skew, hazard=False, elements=e, span=5.6, tape_w=1.7)
    straight_specs.append(("guide_cable_straight_1", 6, e))

    # Straight 2 (w=5): Double-hump run taped down with crisscrossed yellow-black hazard warning tape
    e = []
    mp = _straight_pts(0.95, 0.45, 2)
    _cable_path(mp, e, main=True)
    _cable_path(_sec_straight_pts(mp, +1.0, 1.25), e, main=False)
    cx, cy, cz, dx, dz = _sample_tangent(mp, 4)
    _tape_strap(cx, cy, cz, dx, dz, 17.0, hazard=True, elements=e, span=5.4, tape_w=1.55, y_lift=0.0)
    _tape_strap(cx, cy, cz, dx, dz, -16.0, hazard=True, elements=e, span=5.2, tape_w=1.55, y_lift=0.06)
    cx2, cy2, cz2, dx2, dz2 = _sample_tangent(mp, 1)
    _zip_tie(cx2, cy2, cz2, dx2, dz2, e)
    straight_specs.append(("guide_cable_straight_2", 5, e))

    # Straight 3 (w=5): Elevated slack arch with yellow telemetry cord twisting over the trunk + duct tape ends
    e = []
    mp = _straight_pts(-0.75, 0.85, 1)
    _cable_path(mp, e, main=True)
    _cable_path(_sec_straight_pts(mp, +1.0, 1.55, crossover=True), e, main=False)
    for idx, skew in ((1, -9.0), (7, 10.0)):
        cx, cy, cz, dx, dz = _sample_tangent(mp, idx)
        _tape_strap(cx, cy, cz, dx, dz, skew, hazard=False, elements=e, span=4.8, tape_w=1.5)
    straight_specs.append(("guide_cable_straight_3", 5, e))

    # Straight 4 (w=3): Heavy-duty yellow-and-black rubber cable protector ramp straddling the run
    e = []
    mp = _straight_pts(0.20, 0.0, 1)
    _cable_path(mp, e, main=True)
    _cable_path(_sec_straight_pts(mp, +1.0, 0.95), e, main=False)
    _protector_ramp(8.15, 8.0, e)
    straight_specs.append(("guide_cable_straight_4", 3, e))

    # Straight 5 (w=2): Inline M.E.G. weatherproof splice / repeater box with dim glowing power LED
    e = []
    mp = _straight_pts(-0.20, 0.0, 1)
    _cable_path(mp, e, main=True)
    _cable_path(_sec_straight_pts(mp, -1.0, 0.90), e, main=False)
    cx, cy, cz, dx, dz = _sample_tangent(mp, 4)
    _junction_box(cx, cy, cz, dx, dz, e)
    cx1, cy1, cz1, dx1, dz1 = _sample_tangent(mp, 1)
    _tape_strap(cx1, cy1, cz1, dx1, dz1, 8.0, hazard=False, elements=e, span=4.6, tape_w=1.45)
    straight_specs.append(("guide_cable_straight_5", 2, e))

    # Straight 6 (w=3): Sideways yellow spare-slack loop taped down + marker sleeve
    e = []
    mp = _straight_pts(1.1, 0.30, 1)
    _cable_path(mp, e, main=True, sleeve_seg=2)
    _cable_path(_sec_straight_pts(mp, -1.0, 2.35), e, main=False)
    cx, cy, cz, dx, dz = _sample_tangent(mp, 4)
    _tape_strap(cx - 0.6, cy, cz, dx, dz, -12.0, hazard=False, elements=e, span=6.2, tape_w=1.8)
    cx2, cy2, cz2, dx2, dz2 = _sample_tangent(mp, 6)
    _zip_tie(cx2, cy2, cz2, dx2, dz2, e)
    straight_specs.append(("guide_cable_straight_6", 3, e))

    corner_specs: list[tuple[str, int, list[dict]]] = []

    # Corner 0 (w=5): Smooth swept arc pinned at apex by angled silver cloth duct tape
    e = []
    cp = _corner_pts(0.0, 0.25)
    sp = _sec_corner_pts(cp, +1.0, 1.35)
    _cable_path(cp, e, main=True)
    _cable_path(sp, e, main=False)
    cx, cy, cz, dx, dz = _sample_tangent(cp, 3)
    _tape_strap(cx * 0.72 + sp[3][0] * 0.28, cy, cz * 0.72 + sp[3][2] * 0.28, dx, dz, 9.0, hazard=False, elements=e, span=5.6, tape_w=1.65)
    corner_specs.append(("guide_cable_corner_0", 5, e))

    # Corner 1 (w=5): Loose pulled arc with yellow-black hazard tape and steel zip-tie collars
    e = []
    cp = _corner_pts(0.95, 0.35)
    sp = _sec_corner_pts(cp, -1.0, 1.30)
    _cable_path(cp, e, main=True)
    _cable_path(sp, e, main=False)
    cx, cy, cz, dx, dz = _sample_tangent(cp, 3)
    _tape_strap(cx * 0.72 + sp[3][0] * 0.28, cy, cz * 0.72 + sp[3][2] * 0.28, dx, dz, -10.0, hazard=True, elements=e, span=5.4, tape_w=1.6)
    for idx in (1, 5):
        tx, ty, tz, tdx, tdz = _sample_tangent(cp, idx)
        _zip_tie(tx, ty, tz, tdx, tdz, e)
    corner_specs.append(("guide_cable_corner_1", 5, e))

    # Corner 2 (w=3): Tension corner with yellow marker sleeve and dual duct-tape hold-downs
    e = []
    cp = _corner_pts(-0.45, 0.45)
    sp = _sec_corner_pts(cp, +1.0, 1.45)
    _cable_path(cp, e, main=True, sleeve_seg=2)
    _cable_path(sp, e, main=False)
    for idx, skew in ((2, 12.0), (4, -12.0)):
        cx, cy, cz, dx, dz = _sample_tangent(cp, idx)
        _tape_strap(cx * 0.75 + sp[idx][0] * 0.25, cy, cz * 0.75 + sp[idx][2] * 0.25, dx, dz, skew, hazard=False, elements=e, span=5.0, tape_w=1.5)
    corner_specs.append(("guide_cable_corner_2", 3, e))

    # Corner 3 (w=2): Smooth arc with heavy inline weatherproof coupling collar on the diagonal
    e = []
    cp = _corner_pts(0.30, 0.15)
    _cable_path(cp, e, main=True, sleeve_seg=1)
    _cable_path(_sec_corner_pts(cp, -1.0, 1.05), e, main=False)
    cx, cy, cz, dx, dz = _sample_tangent(cp, 3)
    e.append(_oriented_box(cx, cy, cz, 2.8, MAIN_W + 0.55, MAIN_H + 0.40, dx, dz,
                           UV_CLAMP, UV_CLAMP, UV_CLAMP, True, True))
    corner_specs.append(("guide_cable_corner_3", 2, e))

    all_written: list[tuple[str, int]] = []
    for name, weight, elements in (*straight_specs, *corner_specs):
        write_json(block / f"{name}.json", {"ambientocclusion": False, "textures": textures, "elements": elements})
        all_written.append((name, weight))

    runs = {"north_south": ("straight", 0), "east_west": ("straight", 90), "north_east": ("corner", 0),
            "east_south": ("corner", 90), "south_west": ("corner", 180), "west_north": ("corner", 270)}
    variants = {}
    for run, (shape, y) in runs.items():
        pool = straight_specs if shape == "straight" else corner_specs
        turns = (y, (y + 180) % 360) if shape == "straight" else (y,)
        entries = []
        for name, weight, _ in pool:
            for t in turns:
                entry: dict = {"model": f"noclip_backrooms:block/story/{name}"}
                if t:
                    entry["y"] = t
                if weight != 1:
                    entry["weight"] = weight
                entries.append(entry)
        variants[f"run={run}"] = entries
    write_json(ASSETS / "blockstates/guide_cable.json", {"variants": variants})
    write_json(ASSETS / "items/guide_cable.json",
               {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/story/guide_cable_straight_1"}})
    return all_written


def cable3d() -> None:
    TEX.mkdir(parents=True, exist_ok=True)
    cable_skin()
    cable_models()


def models() -> None:
    block = ASSETS / "models/block/story"
    for half in ("lower", "upper"):
        tex = f"noclip_backrooms:block/story/guide_door_{half}"
        write_json(block / f"guide_door_{half}.json", {
            "textures": {"door": tex, "particle": tex},
            "elements": [{"from": [0, 0, 13], "to": [16, 16, 16], "faces": {
                "north": {"uv": [0, 0, 16, 16], "texture": "#door"},
                "south": {"uv": [16, 0, 0, 16], "texture": "#door", "cullface": "south"},
                "east": {"uv": [0, 0, 3, 16], "texture": "#door"},
                "west": {"uv": [13, 0, 16, 16], "texture": "#door"},
                "up": {"uv": [0, 0, 16, 3], "texture": "#door"},
                "down": {"uv": [0, 13, 16, 16], "texture": "#door"}}}]})
    facing = {"north": 0, "east": 90, "south": 180, "west": 270}
    write_json(ASSETS / "blockstates/guide_door.json", {"variants": {
        f"facing={f},half={half}": {"model": f"noclip_backrooms:block/story/guide_door_{half}", **({"y": y} if y else {})}
        for f, y in facing.items() for half in ("lower", "upper")}})
    write_json(ASSETS / "items/guide_door.json", {"model": {"type": "minecraft:model", "model": "noclip_backrooms:block/story/guide_door_lower"}})


def graffiti() -> dict[str, tuple[str, str]]:
    """The writing on the walls, from the table in the design doc: key -> (中文, English)."""
    text = DOCS.read_text(encoding="utf8")
    table = text[text.index("塗鴉的字（先寫一批"):text.index("順序（建議）")]
    counts: dict[str, int] = {}
    out = {}
    for row in table.splitlines():
        cells = [c.strip() for c in row.strip().strip("|").split("|")]
        if len(cells) != 3 or cells[0] not in CATEGORY:
            continue
        kind = CATEGORY[cells[0]]
        n = counts.get(kind, 0)
        counts[kind] = n + 1
        zh, en = cells[1], cells[2]
        if zh.startswith("正字記號"):
            zh, en = "正 正 正 丅", "IIII IIII IIII II"
        out[f"graffiti.noclip_backrooms.{kind}.{n}"] = (zh, en)
    assert counts == {"guide": 10, "thing": 10, "lost": 13, "team": 5, "hint": 4}, counts
    return out


LINES = {
    "block.noclip_backrooms.guide_cable": ("研究員的纜線", "Researchers' Cable"),
    "block.noclip_backrooms.guide_door": ("亮著的門", "The Lit Door"),
    "item.noclip_backrooms.researcher_helmet": ("研究員的安全帽", "Researcher's Hard Hat"),
    "message.noclip_backrooms.first_trip.refuse": ("門的另一邊好像什麼都沒有。地上的纜線一路延伸……",
                                                   "There seems to be nothing on the other side. The cable on the floor runs on..."),
    "message.noclip_backrooms.first_trip.door_shut": ("門打不開。門縫裡的光是冷的。", "The door won't open. The light in the gap is cold."),
    "book.noclip_backrooms.cable_note.0.title": ("纜線日誌（一）", "Cable Log (1)"),
    "book.noclip_backrooms.cable_note.0.page1": (
        "第一天。我們四個人從入口拉著纜線進來，每走五十步就把它壓在地毯上。燈一直在響。凱斯勒說牆好像在動，我說他累了。",
        "Day one. The four of us came in from the entrance paying out the cable, pinning it to the carpet every fifty steps. "
        "The lights won't stop humming. Kessler says the walls are moving. I said he's tired."),
    "book.noclip_backrooms.cable_note.0.page2": ("纜線還剩三捲。只要跟著纜線，就回得去。",
                                                 "Three reels of cable left. As long as we follow the cable, we can get back."),
    "book.noclip_backrooms.cable_note.1.title": ("纜線日誌（二）", "Cable Log (2)"),
    "book.noclip_backrooms.cable_note.1.page1": (
        "不知道第幾天了。凱斯勒說他去看看前面的聲音，就沒有回來。我們沿著纜線找他，纜線在一面牆底下斷了，像被牆吃掉一樣。",
        "I don't know what day it is. Kessler went to look at a sound up ahead and never came back. We followed the cable "
        "to find him. It ends under a wall, as if the wall had eaten it."),
    "book.noclip_backrooms.cable_note.1.page2": ("我們只剩三個人了。", "There are only three of us now."),
    "book.noclip_backrooms.cable_note.2.title": ("纜線日誌（三）", "Cable Log (3)"),
    "book.noclip_backrooms.cable_note.2.page1": (
        "找到門了，門是亮的。無線電說門後面很安全，會有人來接我們。另外兩個人先進去了，我留在這裡等凱斯勒。",
        "We found the door. It's lit. The radio says it's safe on the other side and someone will come for us. "
        "The other two went through first. I'm staying here to wait for Kessler."),
    "book.noclip_backrooms.cable_note.2.page2": ("如果你看到這個，不要等我，跟著纜線走到底。進去以後，不要告訴他們你看到了什麼。",
                                                 "If you find this, don't wait for me. Follow the cable to the end. "
                                                 "Once you're inside, don't tell them what you saw."),
}


# The main quest (core/story/MainQuest): title, M.E.G.'s reason, what to do, and what is said once it is reported.
QUEST = {
    "lobby": (("大廳測繪", "Mapping the Lobby"),
              ("指揮官：「你們能從 Level 0 走出來，就能走回去。我們需要一張大廳的地圖，好派搜救隊進去找失蹤的小隊。」",
               "Commander: \"You walked out of Level 0, so you can walk back in. We need a map of the Lobby to send a rescue team after the missing squad.\""),
              ("到 Level 0，離落點 300 格以上放下測繪信標，等它掃完，帶著磁帶活著回來。",
               "Go to Level 0, set the mapping beacon down at least 300 blocks from where you land, let it finish, and come back alive."),
              ("地圖收下了。指揮官看了一眼：「很好，小隊的路線對上了。」可是研究所的名冊上，那四個人從來沒有出發過。",
               "The map is filed. The commander glances at it: \"Good. It matches the squad's route.\" But by the institute's roster, those four never set out.")),
    "zenith": (("天頂站的回音", "The Zenith's Echo"),
               ("指揮官：「Level 0.1 的天頂站還在發訊號。去看看是誰在回答。只是看看，不用碰任何東西。」",
                "Commander: \"The Zenith Station on Level 0.1 is still transmitting. Go and see who is answering. Just look; don't touch anything.\""),
               ("到 Level 0.1（天頂站），再活著回來。", "Reach Level 0.1 (the Zenith Station) and come back alive."),
               ("你回報站裡沒有人。指揮官點點頭，好像早就知道。訊號用的是研究所自己的呼號。",
                "You report that nobody is there. The commander nods, unsurprised. The signal was using the institute's own call sign.")),
    "parking": (("停車場的笑臉", "Smiles in the Car Park"),
                ("指揮官：「Level 1 停電的時候，黑暗裡會有發光的東西。我們要研究燈光對它的干擾。拍下來就好，別靠太近。」",
                 "Commander: \"When the power goes out on Level 1, something glows in the dark. We are studying how the lights disturb it. A photo will do; don't get close.\""),
                ("到 Level 1，拍下一隻微笑者，再活著回來。", "Go to Level 1, photograph a smiler, and come back alive."),
                ("照片收下了。歸檔的標籤寫的不是「燈光干擾」，是「收容候選」。B1 的觀察窗後面，好像多了一張笑臉。",
                 "The photo is filed under \"containment candidate\", not \"light interference\". Behind the observation glass in B1 there seems to be one more smile.")),
    "pipes": (("管線裡的狗", "Dogs in the Pipes"),
              ("指揮官：「Level 2 的獵犬咬斷了我們的管線讀數。清掉兩隻，讓維修隊進得去。」",
               "Commander: \"Hounds on Level 2 have chewed through our pipe readings. Put down two so the repair crew can get in.\""),
              ("在 Level 2 打倒 2 隻獵犬，再活著回來。", "Put down 2 hounds on Level 2 and come back alive."),
              ("維修隊從來沒有出發。倒是獵犬的屍體被收走了。收容格裡多了一隻獵犬，牠在玻璃後面看著你。",
               "No repair crew ever went in. The hounds' bodies were taken away, though. There is a hound in a containment cell now, watching you through the glass.")),
    "power": (("發電站的讀數", "Readings from the Power Station"),
              ("指揮官：「Level 3 的發電機在輸出某種讀數。到那裡，活著回來，你身上的儀器會記錄下來。」",
               "Commander: \"The generators on Level 3 are putting out some kind of reading. Get there and back alive; the instruments on you will record it.\""),
              ("到 Level 3，再活著回來。", "Reach Level 3 and come back alive."),
              ("儀器上的讀數不是電壓，是一組座標。研究所在找的不是電，是出口。不是給你們用的那種。",
               "The reading on the instruments isn't voltage. It's a set of coordinates. The institute isn't looking for power; it's looking for a way out. Not one meant for you.")),
    "office": (("辦公室的窗", "The Office Windows"),
               ("指揮官：「Level 4 的窗戶後面有東西。我們需要一張清楚的照片。這是最後一件事了，做完你們就可以休息。」",
                "Commander: \"Something is behind the windows on Level 4. We need a clear photo. This is the last thing; after it you can rest.\""),
               ("到 Level 4，拍下一扇「窗戶」，再活著回來。", "Go to Level 4, photograph a \"window\", and come back alive."),
               ("「做得很好，可以休息了。」指揮官這麼說的時候，沒有看你。收容格滿了，B2 的檔案室門縫裡透著光。",
                "\"Well done. You can rest now,\" the commander says, without looking at you. The containment cells are full, and light shows under the door of B2's archive.")),
}


def quest_lines() -> dict[str, tuple[str, str]]:
    out = {}
    for quest, (title, reason, goal, after) in QUEST.items():
        out[f"quest.noclip_backrooms.{quest}.title"] = title
        out[f"quest.noclip_backrooms.{quest}.reason"] = reason
        out[f"quest.noclip_backrooms.{quest}.goal"] = goal
        out[f"quest.noclip_backrooms.{quest}.after"] = after
    return out


MESSAGES = {
    "message.noclip_backrooms.first_trip.welcome.1": ("前哨指揮官：「歡迎來到 M.E.G. 前室研究所。你們進過後室了，這就夠了。」",
                                                      "Outpost commander: \"Welcome to the M.E.G. Frontrooms institute. You have been in the Backrooms. That is enough.\""),
    "message.noclip_backrooms.first_trip.welcome.2": ("「從現在起，你們替 M.E.G. 工作。不用擔心，我們會照顧你們。」",
                                                      "\"From now on you work for M.E.G. Don't worry. We will take care of you.\""),
    "message.noclip_backrooms.quest.header": ("【M.E.G. 指派 第 %s 件】%s", "[M.E.G. assignment %s] %s"),
    "message.noclip_backrooms.quest.progress": ("主線「%s」：%s / %s", "Assignment \"%s\": %s / %s"),
    "message.noclip_backrooms.quest.status": ("進度：%s / %s", "Progress: %s / %s"),
    "message.noclip_backrooms.quest.done": ("主線「%s」做完了。活著回到研究所回報。", "Assignment \"%s\" done. Get back to the institute alive to report."),
    "message.noclip_backrooms.quest.come_back": ("這件已經做完了，活著回研究所回報。", "This one is done; get back to the institute alive to report."),
    "message.noclip_backrooms.quest.reported": ("回報了「%s」：%s 點交進配額。", "Reported \"%s\": %s points toward the quota."),
    "message.noclip_backrooms.quest.beacon": ("指揮官遞給你一個測繪信標。", "The commander hands you a mapping beacon."),
    "message.noclip_backrooms.quest.finished": ("M.E.G. 沒有新的指派了。B2 的機密檔案室裡，也許有你該知道的事。",
                                                "M.E.G. has no more assignments. B2's classified archive may hold something you ought to know."),
    "contract.noclip_backrooms.photo_blackout_level0": ("一直閃的燈：在 Level 0 停電的那一刻拍照，再活著回來",
                                                        "The Flickering Lights: photograph a blackout in Level 0 as it happens, and return alive"),
    "contract.noclip_backrooms.survey_level0p1": ("勘查天頂站：到 Level 0.1，再活著回來", "Survey the Zenith: reach Level 0.1 and return alive"),
    "contract.noclip_backrooms.photo_duller": ("無聲的灰影：在後室拍下一隻鈍人，再活著回來", "The Silent Grey: photograph a duller in the Backrooms and return alive"),
    "contract.noclip_backrooms.survey_level4": ("勘查辦公室：到 Level 4，再活著回來", "Survey the Offices: reach Level 4 and return alive"),
    # The town and the nights of 398 (frontrooms/TownLife, frontrooms/Nights398).
    "entity.noclip_backrooms.town_gunsmith": ("睡不好的槍店老闆", "The Gunsmith Who Can't Sleep"),
    "message.noclip_backrooms.398.faceless_passed": ("沒有臉的人讓開了。（%s / %s）", "The people without faces step aside. (%s / %s)"),
    "message.noclip_backrooms.398.faceless_struck": ("你碰了沒有臉的人。今晚它們不會再讓路了。",
                                                     "You laid a hand on one of the people without faces. Tonight they will not step aside again."),
    "message.noclip_backrooms.398.letters_missing": ("沒有臉的人都讓開了，路的盡頭還是黑的。好像還有家裡的信沒看完。",
                                                     "The people without faces have all stepped aside, but the end of the street is still dark. Some letter from home is still unread."),
    "message.noclip_backrooms.398.door_lit": ("路的盡頭，有一扇門亮了。", "At the end of the street, a door has lit up."),
    "message.noclip_backrooms.398.door_shut": ("門打不開。", "The door won't open."),
    "ending.noclip_backrooms.home.title": ("回家了", "Home At Last"),
    "ending.noclip_backrooms.home.subtitle": ("門的另一邊是你家的玄關。燈是暖的，沒有嗡嗡聲。",
                                              "On the other side of the door is your own front hall. The light is warm, and nothing hums."),
}


def add_lang(lines: dict[str, tuple[str, str]]) -> None:
    for file, which in (("zh_tw.json", 0), ("en_us.json", 1)):
        path = ASSETS / "lang" / file
        with open(path, encoding="utf8", newline="") as f:
            text = f.read()
        have = json.loads(text)
        new = {k: v[which] for k, v in lines.items() if k not in have}
        if not new:
            continue
        nl = "\r\n" if "\r\n" in text else "\n"
        body = text.rstrip()
        assert body.endswith("}")
        body = body[:-1].rstrip()
        added = "".join(f",{nl}  {json.dumps(k, ensure_ascii=False)}: {json.dumps(v, ensure_ascii=False)}" for k, v in new.items())
        path.write_text(body + added + nl + "}" + nl, encoding="utf8", newline="")
        json.loads(path.read_text(encoding="utf8"))


def main() -> None:
    TEX.mkdir(parents=True, exist_ok=True)
    cable3d()
    door()
    models()
    add_lang({**graffiti(), **LINES, **quest_lines(), **MESSAGES})
    print("first trip assets written")


if __name__ == "__main__":
    main()
