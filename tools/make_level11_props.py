"""Level 11's furniture (docs/5-樓層/018-Level11-無盡城市（高樓內裝）.md 第四節).

Each prop is a list of boxes in pixels, drawn facing north (its front toward -z), each box in one of the shared 64px
materials below (labPBR, ambientCG CC0 grain). Props taller than a block are cut into the piece itself and `<name>_top`.
Writes:
  data/noclip_backrooms/level11/props.json       the catalogue Level11Props reads (index = order here; append only)
  models, blockstates (multipart over facing), items, textures under block/level11/props
  loot tables: carried whole (keep) drop themselves, the rest their materials

Run from the repository root (rerunnable, deterministic):  py -I tools/make_level11_props.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level11_assets as a  # noqa: E402
import make_level7_b04_assets as l7  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402

S = l7.S
X, Y = l7.X, l7.Y
DATA = a.ROOT / "src/main/resources/data/noclip_backrooms/level11"
PROPS_TEX = "props"


def ptex(m):
    return f"noclip_backrooms:block/level11/{PROPS_TEX}/{m}"


# ------------------------------------------------------------------ materials: name -> (fields, tinted, drop)

def wood(seed, base, low, set_="Wood051"):
    g = l7.photo(set_, seed)
    gr = np.sin(Y * 0.12 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    return l7.tint(base, low, gr * 0.6) * (1.0 + g[..., None] * 0.25), 0.5 + g * 0.2, 0.4, 0.04, 0.3


def flat(seed, base, low, set_="Plastic006", smooth=0.45, f0=0.04):
    g = l7.photo(set_, seed)
    n = pfbm(S, seed + 1, 3)
    return l7.tint(base, low, n * 0.5) * (1.0 + g[..., None] * 0.18), 0.5 + g * 0.2, smooth, f0, 0.1


def fabric(seed, set_="Fabric030"):
    g = l7.photo(set_, seed)
    weave = ((X + Y) % 4 < 2).astype(np.float32) * 0.06
    v = 200.0 * (1.0 + g * 0.3 + weave)
    return np.dstack([v, v, v]), 0.5 + g * 0.3, 0.1, 0.04, 0.8


def screen_off(seed):
    n = pfbm(S, seed, 3)
    r = np.hypot(X - S / 2, Y - S / 2) / (S / 2)
    return l7.tint((34, 38, 42), (12, 14, 16), np.clip(r * 0.6 + n * 0.3, 0, 1)), 0.5, 0.85, 0.04, 0.0


def books(seed):
    rng = np.random.default_rng(seed)
    cols = np.array([(120, 40, 36), (40, 60, 100), (60, 90, 52), (150, 120, 60), (90, 70, 60), (180, 170, 150)], np.float32)
    idx = np.zeros((S, S), int)
    x = 0
    while x < S:
        w = int(rng.integers(5, 12))
        idx[:, x:x + w] = int(rng.integers(len(cols)))
        x += w
    rgb = cols[idx] * (0.85 + pfbm(S, seed + 1, 2)[..., None] * 0.3)
    shelf = (Y % 64) > 58
    rgb = np.where(shelf[..., None], np.array((110, 84, 60), np.float32), rgb)
    return rgb, 0.5, 0.25, 0.04, 0.4


def paper(seed):
    rgb, h, sm, f0, por = flat(seed, (232, 230, 220), (210, 206, 196), "Paper001", 0.1)
    lines = ((Y % 8) < 1).astype(np.float32)
    return rgb * (1 - lines[..., None] * 0.1), h, sm, f0, 0.7


def leaf(seed):
    n = pfbm(S, seed, 4, grids=(8, 16, 32, 64))
    lf = pfbm(S, seed + 1, 2, grids=(32, 64))
    rgb = l7.tint((70, 116, 52), (36, 70, 30), n * 0.6 + lf * 0.4)
    return np.dstack([rgb, np.where(lf > 0.3, 255.0, 0.0)]), 0.5, 0.25, 0.04, 0.5


def glow(seed, colour):
    n = pfbm(S, seed, 3)
    return l7.tint(colour, tuple(min(255, c + 30) for c in colour), n * 0.5), 0.5, 0.8, 0.04, 0.0, 1.0


def glass_(seed):
    rgba, *rest = a.glass(seed, (170, 196, 204), 90, sky=False)
    return (rgba, *rest)


MATERIALS = {
    # name: (fields(seed), tinted, drop items)
    "wood_light": (lambda s: wood(s, (196, 160, 114), (160, 124, 84)), False, "wood"),
    "wood_mid": (lambda s: wood(s, (146, 104, 68), (110, 76, 50)), False, "wood"),
    "wood_dark": (lambda s: wood(s, (86, 58, 40), (60, 40, 28), "Wood066"), False, "wood"),
    "laminate_white": (lambda s: flat(s, (226, 224, 216), (206, 204, 196)), False, "plastic"),
    "laminate_grey": (lambda s: flat(s, (150, 152, 150), (126, 128, 126)), False, "plastic"),
    "metal": (lambda s: flat(s, (168, 170, 170), (134, 136, 136), "Metal032", 0.55, 0.9), False, "metal"),
    "metal_dark": (lambda s: flat(s, (66, 68, 70), (44, 46, 48), "Metal049A", 0.45, 0.8), False, "metal"),
    "chrome": (lambda s: flat(s, (210, 212, 214), (160, 164, 168), "Metal032", 0.9, 0.95), False, "metal"),
    "paint": (lambda s: a.grey(a.painted(s, (200, 200, 200), (170, 170, 170))), True, "metal"),
    "plastic_white": (lambda s: flat(s, (230, 230, 226), (208, 208, 204), "Plastic010"), False, "plastic"),
    "plastic_grey": (lambda s: flat(s, (120, 122, 124), (96, 98, 100), "Plastic010"), False, "plastic"),
    "plastic_black": (lambda s: flat(s, (40, 40, 42), (24, 24, 26), "Plastic010", 0.5), False, "plastic"),
    "fabric": (lambda s: fabric(s), True, "fabric"),
    "fabric_dark": (lambda s: flat(s, (62, 64, 70), (44, 46, 50), "Fabric061", 0.1), False, "fabric"),
    "leather_black": (lambda s: flat(s, (42, 38, 36), (26, 24, 22), "Leather026", 0.5), False, "fabric"),
    "leather_brown": (lambda s: flat(s, (110, 70, 44), (80, 50, 32), "Leather026", 0.5), False, "fabric"),
    "linen": (lambda s: flat(s, (236, 234, 226), (214, 212, 204), "Fabric028", 0.1), False, "fabric"),
    "mattress": (lambda s: flat(s, (222, 222, 230), (196, 196, 206), "Fabric028", 0.1), False, "fabric"),
    "blanket_blue": (lambda s: flat(s, (84, 104, 140), (60, 76, 106), "Fabric030", 0.1), False, "fabric"),
    "blanket_rust": (lambda s: flat(s, (150, 84, 62), (112, 60, 44), "Fabric030", 0.1), False, "fabric"),
    "screen": (lambda s: screen_off(s), False, "electronic"),
    "screen_on": (lambda s: glow(s, (120, 170, 220)), False, "electronic"),
    "books": (lambda s: books(s), False, "paper"),
    "paper": (lambda s: paper(s), False, "paper"),
    "cardboard": (lambda s: flat(s, (170, 132, 88), (140, 104, 66), "Cardboard004", 0.1), False, "paper"),
    "ceramic": (lambda s: flat(s, (238, 238, 234), (216, 216, 212), "Tiles107", 0.8), False, "ceramic"),
    "marble": (lambda s: flat(s, (222, 218, 210), (182, 178, 172), "Rock023", 0.7), False, "stone"),
    "glass": (lambda s: glass_(s), False, "glass"),
    "leaf": (lambda s: leaf(s), False, "plant"),
    "soil": (lambda s: flat(s, (78, 58, 42), (56, 42, 30), "Ground054", 0.1), False, "plant"),
    "rubber": (lambda s: flat(s, (34, 34, 34), (20, 20, 20), "Plastic006", 0.3), False, "plastic"),
    "lamp": (lambda s: glow(s, (250, 236, 200)), False, "glass"),
    "red": (lambda s: a.painted(s, (176, 40, 34), (136, 30, 26)), False, "metal"),
    "yellow": (lambda s: a.painted(s, (220, 176, 40), (180, 140, 30)), False, "metal"),
    "orange": (lambda s: flat(s, (230, 110, 30), (200, 90, 24), "Plastic010", 0.4), False, "plastic"),
    "green_paint": (lambda s: a.painted(s, (52, 92, 60), (38, 70, 46)), False, "metal"),
    "blue_paint": (lambda s: a.painted(s, (52, 76, 120), (38, 56, 92)), False, "metal"),
    "concrete": (lambda s: a.plain(s, (156, 154, 148), (124, 122, 118), "Concrete034", 0.35, 0.15), False, "stone"),
    "rust": (lambda s: flat(s, (120, 74, 46), (86, 52, 34), "Rust004", 0.2, 0.3), False, "metal"),
    "chalkboard": (lambda s: flat(s, (44, 60, 50), (30, 42, 36), "Concrete019", 0.2), False, "wood"),
    "whiteboard": (lambda s: flat(s, (240, 240, 238), (226, 226, 224), "Plastic010", 0.8), False, "plastic"),
    "food": (lambda s: flat(s, (196, 140, 70), (150, 90, 50), "Cardboard004", 0.3), False, "paper"),
    "cans": (lambda s: books(s + 7), False, "metal"),
}

DROPS = {
    "wood": [("rotten_wood_strip", 1, 2, 1.0), ("rusty_nail", 1, 1, 0.3)],
    "plastic": [("plastic_casing", 1, 1, 1.0)],
    "metal": [("scrap_metal", 1, 2, 1.0), ("rusty_screws", 1, 1, 0.4)],
    "fabric": [("rags", 1, 2, 1.0), ("foam_padding", 1, 1, 0.3)],
    "electronic": [("plastic_casing", 1, 1, 1.0), ("old_circuit_board", 1, 1, 0.4), ("copper_wire", 1, 1, 0.3)],
    "paper": [("damp_paper_scrap", 1, 2, 1.0)],
    "ceramic": [("ceramic_shard", 1, 2, 1.0)],
    "stone": [("concrete_rubble", 1, 1, 1.0)],
    "glass": [("office_glass", 1, 1, 1.0)],
    "plant": [],
}

# ------------------------------------------------------------------ the catalogue

PROPS = []  # dicts: name, cat, boxes [[x0,y0,z0,x1,y1,z1,mat]], light, surface, keep, solid


def prop(name, cat, boxes, light=0, surface=False, keep=False, solid=True, tilt=None):
    """tilt: (angle, origin) turns the whole model about the x axis (a block model allows -45..45 in 22.5 steps)."""
    PROPS.append({"name": name, "cat": cat, "boxes": [list(b) for b in boxes], "light": light, "surface": surface, "keep": keep,
                  "solid": solid, "tilt": tilt})


def legs(x0, z0, x1, z1, h, mat, t=1.5):
    return [(x0, 0, z0, x0 + t, h, z0 + t, mat), (x1 - t, 0, z0, x1, h, z0 + t, mat), (x0, 0, z1 - t, x0 + t, h, z1, mat),
            (x1 - t, 0, z1 - t, x1, h, z1, mat)]


def table(name, cat, top, leg, h=12, x0=0, z0=0, x1=16, z1=16, keep=False):
    prop(name, cat, [(x0, h - 1.5, z0, x1, h, z1, top)] + legs(x0 + 0.5, z0 + 0.5, x1 - 0.5, z1 - 0.5, h - 1.5, leg), surface=True, keep=keep)


def desk(name, top, body):
    prop(name, "office", [(0, 11.5, 2, 16, 13, 16, top), (0.5, 0, 3, 5, 11.5, 15.5, body), (14.5, 0, 3, 15.5, 11.5, 15.5, body),
                          (5, 4, 14.5, 14.5, 11.5, 15.5, body)], surface=True, keep=True)


def chair(name, cat, seat, frame, back=True, arms=False, h=7):
    b = [(3, h - 1.5, 3, 13, h, 13, seat)] + legs(3.5, 3.5, 12.5, 12.5, h - 1.5, frame, 1.2)
    if back:
        b.append((3, h, 12, 13, h + 8, 13.5, seat))
    if arms:
        b += [(2, h, 4, 3, h + 3, 12, frame), (13, h, 4, 14, h + 3, 12, frame)]
    prop(name, cat, b, keep=True, solid=False)


def swivel(name, seat):
    prop(name, "office", [(7, 0, 7, 9, 6, 9, "metal_dark"), (2, 0, 7.5, 14, 1, 8.5, "metal_dark"), (7.5, 0, 2, 8.5, 1, 14, "metal_dark"),
                          (3, 6, 3, 13, 8, 13, seat), (3.5, 8, 12, 12.5, 18, 13.5, seat), (2.5, 9, 5, 3.5, 11, 11, "plastic_black"),
                          (12.5, 9, 5, 13.5, 11, 11, "plastic_black")], keep=True, solid=False)


def cabinet(name, cat, body, front, h=16, d0=4, keep=False, drawers=0, doors=0):
    b = [(0.5, 0, d0, 15.5, h, 16, body), (1, 1, d0 - 0.5, 15, h - 1, d0, front)]
    for k in range(drawers):
        y = 1 + (h - 2) * (k + 0.5) / drawers
        b.append((6, y - 0.4, d0 - 1, 10, y + 0.4, d0 - 0.5, "chrome"))
    for k in range(doors):
        x = 7 if k == 0 else 9
        b.append((x, h / 2 - 1, d0 - 1, x + 0.6, h / 2 + 1, d0 - 0.5, "chrome"))
    prop(name, cat, b, keep=keep)


def shelf(name, cat, frame, fill, levels=3, h=16, d0=6, keep=False):
    b = [(0, 0, d0, 1, h, 16, frame), (15, 0, d0, 16, h, 16, frame), (1, 0, 15, 15, h, 16, frame)]
    for k in range(levels + 1):
        y = k * (h - 1) / levels
        b.append((1, y, d0, 15, y + 1, 15, frame))
        if k < levels and fill:
            b.append((1.5, y + 1, d0 + 1, 14.5, y + (h - 1) / levels - 1, 14.5, fill))
    prop(name, cat, b, keep=keep)


def sofa(name, cat, mat, frame="wood_dark", part=None):
    """part: None (one seat), 'l', 'm', 'r' (pieces of a long one, arms only at the ends)."""
    b = [(0, 2, 2, 16, 7, 15, mat), (0, 7, 11, 16, 15, 15, mat)]
    b += legs(1, 3, 15, 14, 2, frame, 1)
    if part in (None, "l"):
        b.append((0, 7, 2, 2.5, 11, 15, mat))
    if part in (None, "r"):
        b.append((13.5, 7, 2, 16, 11, 15, mat))
    prop(name, cat, b, keep=True)


def plant(name, pot, h, w=5):
    c = 8
    prop(name, "decor", [(c - 3, 0, c - 3, c + 3, 6, c + 3, pot), (c - 2.5, 5.5, c - 2.5, c + 2.5, 6, c + 2.5, "soil"),
                         (c - 0.5, 6, c - 0.5, c + 0.5, h - w, c + 0.5, "wood_dark"), (c - w, h - w * 1.6, c - w, c + w, h, c + w, "leaf")],
         keep=True, solid=False)


def catalogue():
    # ---- office (附件 4.1)
    desk("desk_wood", "wood_mid", "wood_mid")
    desk("desk_white", "laminate_white", "laminate_grey")
    desk("desk_grey", "laminate_grey", "metal_dark")
    desk("desk_dark", "wood_dark", "wood_dark")
    prop("desk_corner", "office", [(0, 11.5, 0, 16, 13, 16, "laminate_grey"), (0.5, 0, 14.5, 15.5, 11.5, 15.5, "metal_dark"),
                                   (14.5, 0, 0.5, 15.5, 11.5, 14.5, "metal_dark")], surface=True, keep=True)
    prop("bench_desk", "office", [(0, 11.5, 0, 16, 13, 16, "laminate_white"), (7.5, 0, 0, 8.5, 11.5, 16, "metal")], surface=True, keep=True)
    swivel("office_chair", "fabric")
    swivel("office_chair_black", "fabric_dark")
    swivel("executive_chair", "leather_black")
    chair("visitor_chair", "office", "fabric", "chrome")
    table("meeting_table", "office", "wood_dark", "metal_dark")
    table("meeting_table_white", "office", "laminate_white", "chrome")
    chair("meeting_chair", "office", "fabric", "metal_dark", arms=True)
    prop("cubicle_panel", "office", [(0, 0, 7, 16, 16, 9, "fabric"), (0, 15, 6.5, 16, 16, 9.5, "metal")])
    prop("cubicle_panel_glass", "office", [(0, 0, 7, 16, 10, 9, "fabric"), (0, 10, 7.5, 16, 16, 8.5, "glass"), (0, 15.5, 7, 16, 16, 9, "metal")])
    cabinet("filing_cabinet", "office", "metal", "metal", 16, 6, keep=True, drawers=4)
    cabinet("filing_cabinet_beige", "office", "laminate_white", "laminate_white", 13, 6, keep=True, drawers=3)
    shelf("bookshelf_office", "office", "wood_mid", "books", 3, 16, 8, keep=True)
    shelf("binder_shelf", "office", "metal", "books", 4, 16, 9, keep=True)
    prop("monitor", "office", [(4, 0, 8, 12, 0.5, 11, "plastic_black"), (7.5, 0.5, 9, 8.5, 4, 10, "plastic_black"),
                               (2, 3, 8.5, 14, 11, 9.5, "plastic_black"), (2.5, 3.5, 8.3, 13.5, 10.5, 8.5, "screen")], keep=True, solid=False)
    prop("monitor_crt", "office", [(3, 0, 4, 13, 9, 15, "laminate_white"), (4, 1, 3.5, 12, 8, 4, "screen")], keep=True, solid=False)
    prop("laptop", "office", [(3, 0, 5, 13, 0.6, 12, "plastic_grey"), (3, 0.6, 11.5, 13, 7.5, 12.2, "plastic_grey"),
                              (3.5, 1.1, 11.3, 12.5, 7, 11.5, "screen_on")], light=3, keep=True, solid=False)
    prop("computer_tower", "office", [(5, 0, 3, 11, 12, 14, "plastic_black")], keep=True)
    prop("desk_lamp", "office", [(5, 0, 6, 11, 0.8, 12, "metal_dark"), (7.5, 0.8, 8.5, 8.5, 9, 9.5, "metal_dark"),
                                 (5, 8, 5, 11, 11, 10, "metal_dark"), (5.5, 7.8, 5.5, 10.5, 8, 9.5, "lamp")], light=10, keep=True, solid=False)
    prop("keyboard_mouse", "office", [(2, 0, 5, 12, 0.8, 9, "plastic_black"), (13, 0, 6, 15, 0.8, 9, "plastic_black")], keep=True, solid=False)
    prop("phone_desk", "office", [(4, 0, 5, 12, 2, 12, "plastic_grey"), (4.5, 2, 6, 11.5, 3, 8, "plastic_black")], keep=True, solid=False)
    prop("paper_stack", "office", [(3, 0, 4, 12, 3, 13, "paper"), (5, 3, 3, 13, 5, 11, "paper")], keep=True, solid=False)
    prop("binders", "office", [(2, 0, 6, 14, 9, 12, "books")], keep=True, solid=False)
    prop("printer", "office", [(1, 0, 3, 15, 7, 14, "laminate_white"), (2, 7, 4, 14, 8, 10, "plastic_grey")], surface=True, keep=True)
    prop("photocopier", "office", [(0, 0, 2, 16, 14, 16, "laminate_white"), (0.5, 14, 2.5, 15.5, 15, 15.5, "plastic_grey"),
                                   (1, 10, 1.5, 15, 12, 2, "plastic_grey")], keep=True)
    prop("water_cooler", "office", [(4, 0, 4, 12, 14, 12, "laminate_white"), (5, 14, 5, 11, 26, 11, "glass")], keep=True)
    prop("whiteboard", "office", [(0, 4, 15, 16, 16, 16, "whiteboard"), (0, 3.5, 14, 16, 4, 16, "metal")], solid=False)
    prop("notice_board", "office", [(1, 5, 15, 15, 15, 16, "cardboard"), (3, 7, 14.8, 7, 12, 15, "paper"), (9, 8, 14.8, 13, 13, 15, "paper")],
         solid=False)
    prop("wall_clock", "office", [(5, 5, 15, 11, 11, 16, "laminate_white"), (5.5, 5.5, 14.8, 10.5, 10.5, 15, "paper")], solid=False)
    plant("plant_tall", "plastic_white", 28, 5)
    plant("plant_small", "ceramic", 14, 4)
    plant("plant_ficus", "cardboard", 30, 6)
    prop("trash_bin", "office", [(5, 0, 5, 11, 8, 11, "plastic_grey")], keep=True, solid=False)
    prop("coffee_machine", "office", [(4, 0, 6, 12, 10, 14, "metal_dark"), (6, 2, 5, 10, 4, 6, "chrome")], keep=True, solid=False)
    prop("vending_machine", "office", [(0, 0, 2, 16, 30, 16, "red"), (1, 6, 1.5, 12, 28, 2, "glass"), (1.5, 7, 2, 11.5, 27, 3, "cans"),
                                       (12.5, 14, 1.5, 15, 22, 2, "plastic_black")], light=6, keep=True)
    prop("reception_desk", "office", [(0, 0, 4, 16, 14, 16, "wood_dark"), (0, 14, 2, 16, 15, 16, "marble")], surface=True)
    sofa("lobby_sofa_l", "office", "leather_black", "chrome", "l")
    sofa("lobby_sofa_m", "office", "leather_black", "chrome", "m")
    sofa("lobby_sofa_r", "office", "leather_black", "chrome", "r")
    sofa("lobby_armchair", "office", "fabric", "chrome")
    table("coffee_table_glass", "office", "glass", "chrome", 6, 1, 3, 15, 13)
    prop("server_rack", "office", [(1, 0, 1, 15, 30, 15, "metal_dark"), (2, 2, 0.5, 14, 28, 1, "screen")], light=4, keep=True)
    prop("fire_extinguisher", "public", [(6, 0, 6, 10, 10, 10, "red"), (7, 10, 7, 9, 12, 9, "metal_dark")], keep=True, solid=False)
    prop("coat_rack", "office", [(7, 0, 7, 9, 28, 9, "wood_dark"), (4, 0, 4, 12, 1, 12, "wood_dark"), (5, 24, 7.5, 11, 25, 8.5, "wood_dark")],
         keep=True, solid=False)
    prop("projector_screen", "office", [(0, 6, 15, 16, 16, 16, "paper"), (0, 15.5, 14, 16, 16, 16, "metal_dark")], solid=False)
    prop("mail_cart", "office", [(2, 2, 2, 14, 12, 14, "metal"), (2.5, 12, 2.5, 13.5, 13, 13.5, "paper")] + legs(2, 2, 14, 14, 2, "rubber"),
         keep=True)
    prop("office_safe", "office", [(2, 0, 2, 14, 12, 14, "metal_dark"), (7, 5, 1.5, 9, 7, 2, "chrome")], keep=True)
    prop("ceiling_projector", "office", [(5, 13, 4, 11, 15, 12, "plastic_white"), (7.5, 15, 7.5, 8.5, 16, 8.5, "metal")], solid=False)
    prop("partition_screen", "office", [(0, 0, 7.5, 16, 14, 8.5, "fabric"), (0, 0, 6, 1, 1, 10, "metal"), (15, 0, 6, 16, 1, 10, "metal")])

    # ---- homes (4.2)
    for part in ("l", "m", "r"):
        sofa(f"sofa_{part}", "home", "fabric", "wood_dark", part)
    sofa("armchair", "home", "fabric")
    sofa("armchair_leather", "home", "leather_brown")
    table("coffee_table", "home", "wood_mid", "wood_mid", 6, 1, 3, 15, 13, keep=True)
    table("dining_table", "home", "wood_light", "wood_light", 12, keep=True)
    table("dining_table_dark", "home", "wood_dark", "wood_dark", 12, keep=True)
    table("side_table", "home", "wood_mid", "wood_mid", 10, 3, 3, 13, 13, keep=True)
    chair("dining_chair", "home", "wood_light", "wood_light")
    chair("dining_chair_dark", "home", "wood_dark", "wood_dark")
    chair("kitchen_stool", "home", "wood_light", "metal", back=False, h=10)
    prop("tv_stand", "home", [(0, 0, 6, 16, 6, 15, "wood_dark"), (1, 1, 5.5, 15, 5, 6, "wood_mid")], surface=True, keep=True)
    prop("tv_flat", "home", [(6, 0, 9, 10, 0.5, 12, "plastic_black"), (7.5, 0.5, 10, 8.5, 3, 11, "plastic_black"),
                             (-4, 2, 10.5, 20, 15, 11.5, "plastic_black"), (-3.5, 2.5, 10.3, 19.5, 14.5, 10.5, "screen")], keep=True, solid=False)
    prop("tv_crt", "home", [(2, 0, 3, 14, 11, 15, "plastic_grey"), (3, 1.5, 2.5, 13, 10, 3, "screen")], keep=True)
    cabinet("kitchen_counter", "home", "laminate_white", "wood_light", 14, 4, doors=2)
    prop("kitchen_counter_top", "home", [(0, 0, 3, 16, 1, 16, "marble")], surface=True)
    prop("kitchen_sink", "home", [(0, 0, 4, 16, 14, 16, "laminate_white"), (0, 14, 3, 16, 15, 16, "marble"), (3, 13, 5, 13, 15.1, 13, "chrome"),
                                  (7.5, 15, 13, 8.5, 19, 14, "chrome")])
    prop("stove", "home", [(0.5, 0, 3, 15.5, 14, 16, "laminate_white"), (1, 14, 3.5, 15, 15, 15.5, "metal_dark"), (2, 4, 2.5, 14, 11, 3, "glass")],
         surface=True, keep=True)
    prop("fridge", "home", [(0.5, 0, 2, 15.5, 30, 16, "laminate_white"), (13, 6, 1.5, 14, 26, 2, "chrome")], keep=True)
    prop("microwave", "home", [(2, 0, 5, 14, 7, 14, "laminate_white"), (3, 1, 4.5, 10, 6, 5, "glass")], keep=True, solid=False)
    prop("toaster_kettle", "home", [(2, 0, 7, 7, 5, 12, "chrome"), (9, 0, 7, 14, 7, 12, "plastic_white")], keep=True, solid=False)
    prop("wardrobe", "home", [(0.5, 0, 4, 15.5, 30, 16, "wood_mid"), (7.7, 1, 3.5, 8.3, 29, 4, "wood_dark"), (6.5, 14, 3.4, 7, 18, 3.6, "chrome"),
                              (9, 14, 3.4, 9.5, 18, 3.6, "chrome")], keep=True)
    cabinet("dresser", "home", "wood_mid", "wood_light", 12, 5, keep=True, drawers=3)
    cabinet("nightstand", "home", "wood_mid", "wood_light", 9, 4, keep=True, drawers=2)
    prop("bedside_lamp", "home", [(6, 0, 6, 10, 1, 10, "ceramic"), (7.5, 1, 7.5, 8.5, 6, 8.5, "chrome"), (5, 6, 5, 11, 11, 11, "linen")],
         light=10, keep=True, solid=False)
    prop("floor_lamp", "home", [(5, 0, 5, 11, 1, 11, "metal_dark"), (7.5, 1, 7.5, 8.5, 22, 8.5, "metal_dark"), (4, 22, 4, 12, 28, 12, "linen")],
         light=12, keep=True, solid=False)
    shelf("bookshelf_home", "home", "wood_dark", "books", 4, 30, 9, keep=True)
    prop("rug", "home", [(0, 0, 0, 16, 0.5, 16, "fabric")], solid=False)
    prop("washing_machine", "home", [(0.5, 0, 2, 15.5, 14, 16, "plastic_white"), (4, 3, 1.5, 12, 11, 2, "glass")], keep=True)
    prop("toilet", "home", [(5, 0, 4, 11, 6, 12, "ceramic"), (4, 6, 3, 12, 7, 13, "ceramic"), (4, 6, 12, 12, 13, 15.5, "ceramic")], keep=True)
    prop("bathroom_sink", "home", [(3, 0, 10, 13, 9, 14, "ceramic"), (2, 9, 6, 14, 12, 16, "ceramic"), (7.5, 12, 14, 8.5, 15, 15, "chrome")])
    prop("bathtub", "home", [(0, 0, 1, 16, 9, 16, "ceramic"), (1.5, 3, 2.5, 16, 9.1, 14.5, "chrome")])
    prop("shower", "home", [(0, 0, 0, 16, 1, 16, "ceramic"), (0, 1, 0, 0.5, 30, 16, "glass"), (0, 1, 0, 16, 30, 0.5, "glass"),
                            (7, 26, 14, 9, 27, 16, "chrome")], solid=False)
    prop("mirror_cabinet", "home", [(2, 4, 13, 14, 14, 16, "laminate_white"), (2.5, 4.5, 12.8, 13.5, 13.5, 13, "glass")], solid=False)
    prop("moving_boxes", "home", [(1, 0, 1, 9, 8, 9, "cardboard"), (8, 0, 7, 15, 6, 15, "cardboard"), (2, 8, 2, 8, 13, 8, "cardboard")], keep=True)
    prop("laundry_basket", "home", [(4, 0, 4, 12, 7, 12, "plastic_white"), (4.5, 6, 4.5, 11.5, 8, 11.5, "linen")], keep=True, solid=False)
    prop("kids_desk", "home", [(1, 9, 3, 15, 10, 13, "laminate_white")] + legs(1.5, 3.5, 14.5, 12.5, 9, "metal"), surface=True, keep=True)
    prop("toy_box", "home", [(2, 0, 4, 14, 8, 14, "blue_paint"), (1.5, 8, 3.5, 14.5, 9, 14.5, "red")], keep=True)
    prop("upright_piano", "home", [(0, 0, 6, 16, 22, 16, "wood_dark"), (0, 11, 2, 16, 12, 6, "wood_dark"), (1, 12, 2.5, 15, 13, 6, "ceramic")],
         keep=True)
    prop("shoe_rack", "home", [(1, 0, 10, 15, 6, 16, "wood_mid"), (2, 6, 11, 7, 8, 15, "leather_black")], keep=True)
    prop("fan_standing", "home", [(5, 0, 5, 11, 1, 11, "plastic_white"), (7.5, 1, 7.5, 8.5, 18, 8.5, "plastic_white"),
                                  (3, 16, 7, 13, 26, 9, "plastic_white")], keep=True, solid=False)
    prop("radiator", "home", [(1, 2, 13, 15, 12, 16, "paint")], solid=True)
    prop("wall_shelf", "home", [(1, 10, 11, 15, 11, 16, "wood_mid"), (2, 11, 12, 6, 15, 15, "books"), (9, 11, 13, 12, 13, 15, "ceramic")],
         solid=False)
    prop("picture_frame", "home", [(3, 6, 15, 13, 14, 16, "wood_dark"), (4, 7, 14.8, 12, 13, 15, "paper")], solid=False)
    prop("ironing_board", "home", [(1, 10, 6, 15, 11, 10, "linen"), (4, 0, 7.5, 12, 10, 8.5, "metal")], keep=True, solid=False)

    # ---- hotels (4.3)
    prop("hotel_desk", "hotel", [(0, 11.5, 4, 16, 13, 16, "wood_dark"), (0.5, 0, 4.5, 2, 11.5, 15.5, "wood_dark"),
                                 (14, 0, 4.5, 15.5, 11.5, 15.5, "wood_dark"), (1, 13, 15, 15, 16, 16, "wood_dark")], surface=True, keep=True)
    prop("luggage_rack", "hotel", [(1, 7, 4, 15, 8, 12, "wood_mid")] + legs(1.5, 4.5, 14.5, 11.5, 7, "chrome", 1), keep=True, solid=False)
    prop("suitcase", "hotel", [(2, 0, 6, 14, 10, 10, "plastic_black"), (6, 10, 7.5, 10, 11, 8.5, "chrome")], keep=True, solid=False)
    cabinet("minibar", "hotel", "wood_dark", "wood_mid", 10, 4, keep=True, doors=1)
    prop("room_service_cart", "hotel", [(1, 10, 2, 15, 11, 14, "linen"), (2, 11, 4, 7, 13, 9, "chrome"), (9, 11, 5, 13, 12, 10, "ceramic")]
         + legs(1.5, 2.5, 14.5, 13.5, 10, "chrome", 1), keep=True, solid=False)
    sofa("lounge_chair", "hotel", "fabric", "wood_dark")
    prop("bellhop_cart", "hotel", [(1, 1, 1, 15, 2, 15, "chrome"), (1, 2, 1, 2, 28, 2, "chrome"), (14, 2, 1, 15, 28, 2, "chrome"),
                                   (1, 27, 1, 15, 28, 2, "chrome"), (3, 2, 4, 13, 10, 13, "plastic_black")], keep=True, solid=False)
    prop("hotel_counter", "hotel", [(0, 0, 3, 16, 15, 16, "wood_dark"), (0, 15, 2, 16, 16, 16, "marble")], surface=True)
    prop("bell_desk", "hotel", [(6, 0, 6, 10, 2, 10, "chrome")], keep=True, solid=False)
    prop("housekeeping_cart", "hotel", [(1, 1, 3, 15, 14, 13, "plastic_grey"), (2, 2, 2.5, 14, 13, 3, "linen")] + legs(1, 3, 15, 13, 1, "rubber"),
         keep=True)

    # ---- shops and food (4.4)
    shelf("store_shelf", "shop", "metal", None, 4, 22, 4)
    shelf("store_shelf_stocked", "shop", "metal", "food", 4, 22, 4)
    shelf("store_shelf_cans", "shop", "metal", "cans", 4, 22, 4)
    prop("checkout_counter", "shop", [(0, 0, 3, 16, 14, 16, "laminate_grey"), (0, 14, 3, 16, 14.5, 16, "metal_dark")], surface=True)
    prop("cash_register", "shop", [(3, 0, 5, 13, 4, 13, "plastic_black"), (4, 4, 9, 12, 9, 10, "screen")], keep=True, solid=False)
    prop("fridge_display", "shop", [(0, 0, 3, 16, 30, 16, "metal"), (0.5, 1, 2.5, 15.5, 29, 3, "glass"), (1, 2, 4, 15, 28, 15, "cans")],
         light=8)
    prop("clothes_rack", "shop", [(1, 0, 6, 15, 1, 10, "chrome"), (1, 0, 7.5, 2, 22, 8.5, "chrome"), (14, 0, 7.5, 15, 22, 8.5, "chrome"),
                                  (1, 21, 7.5, 15, 22, 8.5, "chrome"), (2, 8, 6, 14, 21, 10, "fabric")], keep=True, solid=False)
    prop("mannequin", "shop", [(6, 0, 6, 10, 1, 10, "metal_dark"), (7.5, 1, 7.5, 8.5, 10, 8.5, "metal_dark"), (5, 10, 6.5, 11, 22, 9.5, "ceramic"),
                               (6.5, 22, 6.5, 9.5, 26, 9.5, "ceramic")], keep=True, solid=False)
    prop("magazine_rack", "shop", [(1, 0, 8, 15, 14, 14, "metal"), (1.5, 2, 7, 14.5, 12, 8, "paper")], keep=True)
    prop("shopping_cart", "shop", [(1, 4, 2, 15, 12, 15, "chrome"), (2, 0, 3, 3, 4, 4, "rubber"), (13, 0, 3, 14, 4, 4, "rubber"),
                                   (2, 0, 13, 3, 4, 14, "rubber"), (13, 0, 13, 14, 4, 14, "rubber"), (1, 12, 15, 15, 13, 16, "red")],
         keep=True, solid=False)
    prop("basket_stack", "shop", [(3, 0, 3, 13, 8, 13, "red")], keep=True, solid=False)
    prop("bakery_case", "shop", [(0, 0, 3, 16, 10, 16, "wood_light"), (0.5, 10, 3.5, 15.5, 16, 15.5, "glass"), (2, 10, 5, 14, 12, 14, "food")],
         light=5)
    table("cafe_table", "food", "marble", "metal_dark", 12, 3, 3, 13, 13, keep=True)
    chair("cafe_chair", "food", "metal_dark", "metal_dark")
    chair("bar_stool", "food", "leather_black", "chrome", back=False, h=12)
    prop("booth_seat", "food", [(0, 0, 4, 16, 7, 16, "fabric"), (0, 7, 13, 16, 18, 16, "fabric")], keep=False)
    prop("menu_board", "food", [(1, 0, 6, 15, 18, 9, "chalkboard"), (1, 0, 5, 2, 18, 10, "wood_dark")], keep=True)
    prop("bar_counter", "food", [(0, 0, 4, 16, 15, 16, "wood_dark"), (0, 15, 2, 16, 16, 16, "wood_dark")], surface=True)
    prop("drink_fridge", "food", [(1, 0, 3, 15, 16, 16, "metal"), (1.5, 1, 2.5, 14.5, 15, 3, "glass"), (2, 2, 4, 14, 14, 15, "cans")], light=6,
         surface=True)
    prop("pharmacy_counter", "shop", [(0, 0, 3, 16, 14, 16, "laminate_white"), (0, 14, 3, 16, 15, 16, "laminate_grey"),
                                      (0, 15, 15, 16, 26, 16, "glass")], surface=True)
    prop("atm", "shop", [(1, 0, 4, 15, 24, 16, "metal_dark"), (4, 14, 3.5, 12, 20, 4, "screen_on")], light=5)

    # ---- hospital and school (4.5)
    prop("hospital_curtain", "hospital", [(0, 0, 7.5, 16, 26, 8.5, "fabric"), (0, 29, 7.5, 16, 30, 8.5, "chrome")], solid=False)
    prop("iv_stand", "hospital", [(5, 0, 5, 11, 1, 11, "chrome"), (7.5, 1, 7.5, 8.5, 26, 8.5, "chrome"), (6, 22, 7, 10, 26, 9, "glass")],
         keep=True, solid=False)
    prop("medical_cart", "hospital", [(1, 1, 3, 15, 12, 13, "laminate_white"), (2, 12, 4, 14, 13, 12, "plastic_grey")]
         + legs(1, 3, 15, 13, 1, "rubber"), keep=True, surface=True)
    prop("wheelchair", "hospital", [(3, 6, 4, 13, 7, 12, "leather_black"), (3, 7, 11, 13, 15, 12, "leather_black"),
                                    (2, 0, 3, 3, 11, 13, "chrome"), (13, 0, 3, 14, 11, 13, "chrome")], keep=True, solid=False)
    prop("exam_table", "hospital", [(0, 0, 3, 16, 9, 13, "laminate_white"), (0, 9, 3, 16, 11, 13, "leather_black"), (0, 11, 3, 2, 14, 13, "leather_black")])
    cabinet("medicine_cabinet", "hospital", "laminate_white", "glass", 28, 8, keep=True, doors=2)
    prop("patient_monitor", "hospital", [(4, 0, 6, 12, 1, 10, "chrome"), (7.5, 1, 7.5, 8.5, 20, 8.5, "chrome"), (3, 20, 6, 13, 27, 10, "plastic_white"),
                                         (4, 21, 5.8, 12, 26, 6, "screen_on")], light=4, keep=True, solid=False)
    prop("waiting_chairs", "hospital", [(0, 6, 3, 16, 7, 13, "plastic_grey"), (0, 7, 12, 16, 15, 13, "plastic_grey"), (1, 0, 7, 15, 6, 8, "chrome")],
         solid=False)
    prop("school_desk", "school", [(1, 10, 3, 15, 11, 13, "wood_light"), (1.5, 6, 4, 14.5, 7, 12, "metal")] + legs(2, 3.5, 14, 12.5, 10, "metal"),
         surface=True, keep=True)
    chair("school_chair", "school", "wood_light", "metal")
    prop("teacher_desk", "school", [(0, 11.5, 3, 16, 13, 16, "wood_mid"), (0.5, 0, 3.5, 6, 11.5, 15.5, "wood_mid"),
                                    (14.5, 0, 3.5, 15.5, 11.5, 15.5, "wood_mid")], surface=True, keep=True)
    prop("blackboard", "school", [(0, 6, 15, 16, 16, 16, "chalkboard"), (0, 5.5, 14, 16, 6, 16, "wood_mid")], solid=False)
    prop("locker", "school", [(0.5, 0, 3, 15.5, 30, 16, "blue_paint"), (1, 1, 2.5, 7.5, 29, 3, "blue_paint"), (8.5, 1, 2.5, 15, 29, 3, "blue_paint")],
         keep=True)
    prop("globe", "school", [(6, 0, 6, 10, 1, 10, "wood_dark"), (7.5, 1, 7.5, 8.5, 4, 8.5, "chrome"), (4.5, 4, 4.5, 11.5, 11, 11.5, "blue_paint")],
         keep=True, solid=False)
    prop("lab_bench", "school", [(0, 0, 3, 16, 14, 16, "wood_mid"), (0, 14, 2, 16, 15, 16, "metal_dark"), (6, 15, 6, 10, 18, 8, "chrome")],
         surface=True)

    # ---- public, machinery, building sites (4.6)
    prop("boiler", "mech", [(1, 0, 1, 15, 28, 15, "metal"), (3, 28, 3, 13, 30, 13, "metal_dark"), (14, 10, 6, 16, 12, 10, "rust")])
    prop("pipe_bundle", "mech", [(0, 4, 12, 16, 7, 15, "metal"), (0, 8, 12, 16, 11, 15, "rust"), (0, 12, 12, 16, 15, 15, "green_paint")],
         solid=False)
    prop("electrical_panel", "mech", [(2, 4, 12, 14, 24, 16, "paint"), (3, 5, 11.5, 13, 23, 12, "metal_dark")], keep=False)
    prop("generator_mech", "mech", [(0, 0, 2, 16, 14, 14, "yellow"), (2, 14, 4, 14, 16, 12, "metal_dark")])
    prop("pump", "mech", [(3, 0, 3, 13, 9, 13, "blue_paint"), (13, 3, 6, 16, 6, 10, "metal")])
    prop("duct", "mech", [(0, 10, 3, 16, 16, 13, "metal")], solid=False)
    cabinet("tool_cabinet", "mech", "red", "red", 14, 5, keep=True, drawers=4)
    table("workbench", "mech", "wood_mid", "metal_dark", 14, keep=True)
    prop("crate", "mech", [(1, 0, 1, 15, 14, 15, "wood_mid")], keep=True)
    prop("crate_small", "mech", [(3, 0, 3, 13, 9, 13, "wood_light")], keep=True)
    prop("barrel", "mech", [(3, 0, 3, 13, 15, 13, "blue_paint"), (2.5, 4, 2.5, 13.5, 5, 13.5, "metal_dark"), (2.5, 10, 2.5, 13.5, 11, 13.5, "metal_dark")],
         keep=True)
    # slatted: three runners under five deck boards with gaps (a solid slab read as a block in W09)
    prop("pallet", "mech", [(1, 0, 1, 3, 2, 15, "wood_mid"), (7, 0, 1, 9, 2, 15, "wood_mid"), (13, 0, 1, 15, 2, 15, "wood_mid")]
         + [(0, 2, z, 16, 3, z + 2, "wood_light") for z in (1, 4, 7, 10, 13)], keep=True, solid=False)
    prop("cable_reel", "mech", [(1, 0, 4, 15, 14, 5, "wood_mid"), (1, 0, 11, 15, 14, 12, "wood_mid"), (3, 2, 5, 13, 12, 11, "rubber")], keep=True)
    prop("paint_buckets", "mech", [(2, 0, 2, 8, 7, 8, "plastic_white"), (8, 0, 7, 14, 7, 13, "plastic_white")], keep=True, solid=False)
    prop("construction_barrier", "mech", [(0, 6, 7, 16, 9, 9, "orange"), (0, 11, 7, 16, 14, 9, "orange"), (1, 0, 6, 2, 15, 10, "metal"),
                                          (14, 0, 6, 15, 15, 10, "metal")])
    prop("cement_bags", "mech", [(1, 0, 2, 15, 4, 14, "paper"), (2, 4, 3, 14, 8, 13, "paper")], keep=True)
    prop("rubble_pile", "mech", [(0, 0, 0, 16, 3, 16, "concrete"), (3, 3, 2, 12, 6, 11, "concrete"), (6, 6, 5, 10, 8, 9, "concrete")], solid=False)
    # loose boards crossing each other, not one block of wood
    prop("plank_stack", "mech", [(0, 0, 3, 16, 1.5, 6, "wood_light"), (0, 0, 7.5, 16, 1.5, 10.5, "wood_mid"), (1, 0, 11.5, 15, 1.5, 13.5, "wood_light"),
                                 (5, 1.5, 1, 8, 3, 15, "wood_mid"), (10, 1.5, 2, 13, 3, 14, "wood_light"), (0, 3, 6, 15, 4.5, 9, "wood_light")],
         keep=True)
    prop("rebar_bundle", "mech", [(0, 0, 6, 16, 3, 10, "rust")], keep=True, solid=False)
    prop("wheelbarrow", "mech", [(2, 4, 3, 14, 10, 12, "green_paint"), (7, 0, 0, 9, 4, 2, "rubber"), (3, 4, 12, 4, 6, 16, "metal"),
                                 (12, 4, 12, 13, 6, 16, "metal")], keep=True, solid=False)
    prop("traffic_cone", "street", [(3, 0, 3, 13, 1, 13, "orange"), (5, 1, 5, 11, 7, 11, "orange"), (6.5, 7, 6.5, 9.5, 12, 9.5, "orange")],
         keep=True, solid=False)
    prop("ladder_step", "mech", [(2, 0, 4, 14, 22, 6, "metal"), (2, 0, 12, 14, 18, 14, "metal")], keep=True, solid=False)

    # ---- streets (主檔 三.3)
    prop("park_bench", "street", [(0, 5, 4, 16, 6, 12, "wood_mid"), (0, 6, 11, 16, 13, 12, "wood_mid"), (1, 0, 5, 2, 5, 11, "metal_dark"),
                                  (14, 0, 5, 15, 5, 11, "metal_dark")], solid=False)
    prop("street_bin", "street", [(4, 0, 4, 12, 13, 12, "green_paint"), (3.5, 13, 3.5, 12.5, 14, 12.5, "metal_dark")])
    prop("newspaper_box", "street", [(3, 0, 4, 13, 14, 13, "blue_paint"), (4, 8, 3.5, 12, 13, 4, "glass")])
    prop("fire_hydrant", "street", [(5, 0, 5, 11, 1, 11, "red"), (6, 1, 6, 10, 10, 10, "red"), (6.5, 10, 6.5, 9.5, 12, 9.5, "red"),
                                    (4, 5, 7, 12, 7, 9, "red")])
    prop("bus_stop_sign", "street", [(7.5, 0, 7.5, 8.5, 28, 8.5, "metal"), (4, 22, 7.8, 12, 30, 8.2, "blue_paint")], solid=False)
    prop("mailbox", "street", [(3, 0, 4, 13, 10, 12, "blue_paint"), (3, 10, 4, 13, 14, 12, "blue_paint")])
    prop("phone_booth", "street", [(0, 0, 0, 16, 1, 16, "metal_dark"), (0, 1, 15, 16, 30, 16, "metal_dark"), (0, 1, 0, 1, 30, 16, "glass"),
                                   (15, 1, 0, 16, 30, 16, "glass"), (0, 30, 0, 16, 32, 16, "red"), (4, 12, 13, 12, 20, 15, "metal")], solid=False)
    prop("planter", "street", [(0, 0, 0, 16, 7, 16, "concrete"), (1, 6, 1, 15, 7.1, 15, "soil"), (3, 7, 3, 13, 14, 13, "leaf")])
    prop("bike_rack", "street", [(1, 0, 7, 2, 8, 9, "metal"), (14, 0, 7, 15, 8, 9, "metal"), (1, 8, 7, 15, 9, 9, "metal")], solid=False)
    prop("parking_meter", "street", [(7.5, 0, 7.5, 8.5, 12, 8.5, "metal_dark"), (6, 12, 6, 10, 18, 10, "metal")], solid=False)
    prop("utility_box", "street", [(1, 0, 4, 15, 16, 12, "green_paint")])
    prop("street_sign", "street", [(7.5, 0, 7.5, 8.5, 30, 8.5, "metal"), (0, 27, 7.8, 16, 30, 8.2, "green_paint")], solid=False)
    prop("bus_shelter_bench", "street", [(0, 5, 3, 16, 6, 9, "metal"), (0, 0, 15, 16, 30, 16, "glass"), (0, 30, 0, 16, 31, 16, "metal_dark")],
         solid=False)

    # ---- debris and the dead city (4.7)
    prop("debris_paper", "debris", [(1, 0, 2, 7, 0.3, 7, "paper"), (8, 0, 8, 14, 0.3, 13, "paper"), (4, 0, 10, 9, 0.3, 15, "paper")], solid=False)
    prop("debris_glass", "debris", [(2, 0, 2, 6, 0.3, 5, "glass"), (8, 0, 6, 13, 0.3, 9, "glass"), (4, 0, 11, 8, 0.3, 14, "glass")], solid=False)
    prop("broken_chair", "debris", [(2, 0, 3, 12, 2, 13, "wood_mid"), (4, 0, 2, 5, 1, 14, "wood_mid"), (10, 0, 8, 15, 1, 9, "wood_mid")], solid=False)
    prop("fallen_ceiling_tile", "debris", [(1, 0, 2, 15, 1, 14, "paper")], solid=False)
    prop("dust_pile", "debris", [(2, 0, 2, 14, 1.5, 14, "concrete")], solid=False)
    prop("withered_plant", "debris", [(5, 0, 5, 11, 6, 11, "ceramic"), (7.5, 6, 7.5, 8.5, 14, 8.5, "wood_dark")], keep=True, solid=False)


def find(name):
    return next(p for p in PROPS if p["name"] == name)


def surface_top(p):
    """The height things stand on: the top of the highest box covering the middle."""
    return max(b[4] for b in p["boxes"] if b[0] <= 8 <= b[3] and b[2] <= 10 <= b[5])


def on(base, items, name=None):
    """A surface with things on it, as one prop (things stand at the surface's height; tall ones split as usual)."""
    b = find(base)
    top = surface_top(b)
    boxes = list(b["boxes"])
    light = b["light"]
    keep = b["keep"]
    for it in items:
        i = find(it)
        boxes += [[x0, y0 + top, z0, x1, y1 + top, z1, m] for x0, y0, z0, x1, y1, z1, m in i["boxes"]]
        light = max(light, i["light"])
    prop(name or base + "_" + "_".join(items), b["cat"], boxes, light=light, keep=keep, solid=b["solid"])


def composites():
    for d in ("desk_wood", "desk_white", "desk_grey", "desk_dark"):
        on(d, ["monitor", "keyboard_mouse"], d + "_pc")
        on(d, ["monitor_crt"], d + "_crt")
        on(d, ["laptop"], d + "_laptop")
        on(d, ["paper_stack"], d + "_papers")
        on(d, ["desk_lamp"], d + "_lamp")
        on(d, ["binders"], d + "_binders")
    on("desk_corner", ["monitor", "keyboard_mouse"], "desk_corner_pc")
    on("bench_desk", ["monitor"], "bench_desk_pc")
    on("bench_desk", ["laptop"], "bench_desk_laptop")
    on("reception_desk", ["monitor"], "reception_desk_pc")
    on("checkout_counter", ["cash_register"], "checkout_register")
    on("nightstand", ["bedside_lamp"], "nightstand_lamp")
    on("side_table", ["bedside_lamp"], "side_table_lamp")
    on("kitchen_counter", ["kitchen_counter_top"], "kitchen_counter_full")
    on("kitchen_counter_full", ["microwave"], "kitchen_counter_microwave")
    on("kitchen_counter_full", ["toaster_kettle"], "kitchen_counter_kettle")
    on("kitchen_counter_full", ["coffee_machine"], "kitchen_counter_coffee")
    on("tv_stand", ["tv_flat"], "tv_stand_flat")
    on("tv_stand", ["tv_crt"], "tv_stand_crt")
    on("hotel_desk", ["desk_lamp"], "hotel_desk_lamp")
    on("hotel_counter", ["bell_desk"], "hotel_counter_bell")
    on("hotel_counter", ["monitor"], "hotel_counter_pc")
    on("teacher_desk", ["paper_stack"], "teacher_desk_papers")
    on("school_desk", ["paper_stack"], "school_desk_paper")
    on("medical_cart", ["paper_stack"], "medical_cart_papers")
    on("bar_counter", ["cash_register"], "bar_counter_register")
    on("printer", ["paper_stack"], "printer_papers")
    on("drink_fridge", ["coffee_machine"], "drink_fridge_coffee")
    on("dresser", ["picture_frame"], "dresser_frame")
    on("workbench", ["paint_buckets"], "workbench_paint")
    on("lab_bench", ["paper_stack"], "lab_bench_papers")


def split_tall():
    """Props taller than 16: the block's own boxes (clipped) and `<name>_top` (the rest, moved down a block)."""
    out = []
    for p in PROPS:
        top = max(b[4] for b in p["boxes"])
        if top <= 16:
            out.append(p)
            continue
        low = dict(p, boxes=[b[:4] + [min(b[4], 16)] + b[5:] for b in p["boxes"] if b[1] < 16], tall=True)
        high = dict(p, name=p["name"] + "_top", boxes=[[b[0], max(0, b[1] - 16), b[2], b[3], b[4] - 16, b[5], b[6]] for b in p["boxes"] if b[4] > 16],
                    keep=False, part=True, light=p["light"])
        out.append(low)
        out.append(high)
    return out


# ------------------------------------------------------------------ writing

def write_materials():
    base = l7.TEX_BASE / PROPS_TEX
    real = l7.TEX_REAL / PROPS_TEX
    old_b, old_r = l7.TEX_BASE, l7.TEX_REAL
    l7.TEX_BASE, l7.TEX_REAL = base, real
    try:
        for i, (m, (fn, _, _)) in enumerate(MATERIALS.items()):
            a.save(m, fn(13000 + i * 7))
            for p in (base / f"{m}.png", real / f"{m}.png", real / f"{m}_n.png", real / f"{m}_s.png"):
                im = Image.open(p)
                im.resize((64, 64), Image.Resampling.NEAREST if p.stem.endswith(("_n", "_s")) else Image.Resampling.LANCZOS).save(p)
    finally:
        l7.TEX_BASE, l7.TEX_REAL = old_b, old_r


def element(b):
    x0, y0, z0, x1, y1, z1, m = b
    tinted = MATERIALS[m][1]
    faces = {}
    for side in ("north", "south", "east", "west", "up", "down"):
        f = {"texture": "#" + m}
        if tinted:
            f["tintindex"] = 0
        faces[side] = f
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def needs_cutout(p):
    return any(b[6] in ("leaf", "glass") for b in p["boxes"])


def write_prop(p):
    name = "l11_" + p["name"]
    mats = sorted({b[6] for b in p["boxes"]})
    textures = {m: ptex(m) for m in mats}
    textures["particle"] = ptex(mats[0])
    els = [element(b) for b in p["boxes"] if b[3] > b[0] and b[4] > b[1] and b[5] > b[2]]
    for e, b in zip(els, p["boxes"]):
        if b[6] in ("lamp", "screen_on"):
            e["light_emission"] = 15
        if p.get("tilt"):
            e["rotation"] = {"angle": p["tilt"][0], "axis": "x", "origin": list(p["tilt"][1])}
    m = {"parent": "minecraft:block/block", "textures": textures, "elements": els}
    if any(b[6] == "glass" for b in p["boxes"]):
        m["render_type"] = "minecraft:translucent"
    elif needs_cutout(p):
        m["render_type"] = "minecraft:cutout"
    a.dump(a.MODELS / f"{name}.json", m)
    parts = []
    for facing, y in a.FACING_Y.items():
        v = {"model": a.tex(name)}
        if y:
            v["y"] = y
        parts.append({"when": {"facing": facing}, "apply": v})
    a.dump(a.STATES / f"{name}.json", {"multipart": parts})
    item = {"type": "minecraft:model", "model": a.tex(name)}
    if any(MATERIALS[b[6]][1] for b in p["boxes"]):
        item["tints"] = [{"type": "minecraft:constant", "value": -7829368}]
    a.dump(a.ITEMS / f"{name}.json", {"model": item})
    table = a.LOOT / f"{name}.json"
    if p.get("keep"):
        a.self_drop(name)
    else:
        main = max(mats, key=lambda mm: sum((b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]) for b in p["boxes"] if b[6] == mm))
        drops = DROPS[MATERIALS[main][2]]
        pools = []
        for item_, lo, hi, ch in drops:
            entry = {"type": "minecraft:item", "name": f"noclip_backrooms:{item_}"}
            if hi > 1 or lo != 1:
                entry["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
            cond = [{"condition": "minecraft:survives_explosion"}]
            if ch < 1:
                cond.append({"condition": "minecraft:random_chance", "chance": ch})
            pools.append({"rolls": 1, "entries": [entry], "conditions": cond})
        a.dump(table, {"type": "minecraft:block", "pools": pools, "random_sequence": f"noclip_backrooms:blocks/{name}"})


# After running this tool run  py -I tools/make_long_beds.py l11_bed_double l11_bed_single l11_bed_hotel l11_bed_hospital
# (it remakes the beds' loot tables, which that tool then limits to the head).
# Beds (blocks of L11.Mat BED_*, core/LongBedBlock): one-cell models facing north, head at z 0; tools/make_long_beds.py
# stretches them to two cells. Not props: they have no tint and their own block class.
BEDS = {
    "bed_double": [(0, 0, 0, 16, 14, 2, "wood_dark"), (0.5, 2, 1, 15.5, 5, 16, "wood_dark"), (1, 5, 2, 15, 9, 15.5, "mattress"),
                   (1, 9, 6, 15, 10, 15.5, "blanket_blue"), (2, 9, 2.5, 7.5, 11, 5.5, "linen"), (8.5, 9, 2.5, 14, 11, 5.5, "linen")]
                  + [(0.5, 0, 15, 2, 2, 16, "wood_dark"), (14, 0, 15, 15.5, 2, 16, "wood_dark")],
    "bed_single": [(2, 0, 0, 14, 12, 1.5, "wood_mid"), (2.5, 2, 1, 13.5, 4.5, 16, "wood_mid"), (3, 4.5, 1.5, 13, 8, 15.5, "mattress"),
                   (3, 8, 6, 13, 9, 15.5, "blanket_rust"), (4.5, 8, 2, 11.5, 10, 5, "linen")]
                  + [(2.5, 0, 14.5, 4, 2, 16, "wood_mid"), (12, 0, 14.5, 13.5, 2, 16, "wood_mid")],
    "bed_hotel": [(0, 0, 0, 16, 16, 2, "fabric_dark"), (0.5, 0, 1.5, 15.5, 5, 16, "fabric_dark"), (1, 5, 2, 15, 9.5, 15.5, "mattress"),
                  (0.5, 9.5, 5, 15.5, 10.5, 16, "linen"), (0.5, 10.5, 11, 15.5, 11, 15, "blanket_rust"),
                  (1.5, 9.5, 2.5, 7.5, 12, 5.5, "linen"), (8.5, 9.5, 2.5, 14.5, 12, 5.5, "linen")],
    "bed_hospital": [(1, 0, 1, 2.5, 7, 2.5, "metal"), (13.5, 0, 1, 15, 7, 2.5, "metal"), (1, 0, 14, 2.5, 7, 15.5, "metal"),
                     (13.5, 0, 14, 15, 7, 15.5, "metal"), (1, 6, 1, 15, 7, 15.5, "metal"), (1.5, 7, 1.5, 14.5, 10, 15, "mattress"),
                     (1.5, 10, 6, 14.5, 10.8, 15, "linen"), (3, 10, 2, 13, 11.5, 5, "linen"), (1, 7, 0, 15, 16, 1, "plastic_white"),
                     (0, 9, 5, 1, 12, 12, "chrome"), (15, 9, 5, 16, 12, 12, "chrome")],
}


def write_beds():
    for bed, boxes in BEDS.items():
        name = "l11_" + bed
        mats = sorted({b[6] for b in boxes})
        textures = {m: ptex(m) for m in mats}
        textures["particle"] = ptex(mats[0])
        a.dump(a.MODELS / f"{name}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": [element(b) for b in boxes]})
        a.dump(a.ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": a.tex(name)}})
        table = a.LOOT / f"{name}.json"
        if table.exists():
            table.unlink()  # remade fresh, then make_long_beds.py adds the head-only condition
        a.self_drop(name)


def late():
    """Props added after the composites (the catalogue's index is its order: append only)."""
    # a pallet leant up on its end at 45 degrees (W09's heap): the flat pallet's boxes, turned about its near edge
    prop("pallet_leaning", "mech", [(1, 0, 1, 3, 2, 15, "wood_mid"), (7, 0, 1, 9, 2, 15, "wood_mid"), (13, 0, 1, 15, 2, 15, "wood_mid")]
         + [(0, 2, z, 16, 3, z + 2, "wood_light") for z in (1, 4, 7, 10, 13)], keep=True, solid=False, tilt=(-45, (8, 0, 1)))


def main():
    catalogue()
    composites()
    late()
    props = split_tall()
    names = [p["name"] for p in props]
    assert len(names) == len(set(names)), "duplicate prop names"
    write_materials()
    for p in props:
        write_prop(p)
    write_beds()
    out = []
    for p in props:
        o = {"name": p["name"], "cat": p["cat"], "boxes": [[round(v, 2) if isinstance(v, float) else v for v in b[:6]] for b in p["boxes"]]}
        for k in ("light", "surface", "keep"):
            if p.get(k):
                o[k] = p[k]
        if not p.get("solid", True):
            o["solid"] = False
        if p.get("tall"):
            o["tall"] = True
        if any(MATERIALS[b[6]][1] for b in p["boxes"]):
            o["tint"] = True
        out.append(o)
    a.dump(DATA / "props.json", out)
    print(f"{len(out)} Level 11 props ({len(MATERIALS)} materials)")


if __name__ == "__main__":
    main()
