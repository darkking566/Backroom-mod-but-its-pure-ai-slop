"""Level 13 ("The Boiling Frogs", docs/5-樓層/019b-Level13-溫水煮青蛙.md) textures, models, blockstates and items.

Rerunnable and deterministic; touches only l13_ / level13 files. Photo grain comes strictly from the cached
ambientCG CC0 sets in tools/.cache/ambientcg. Full architectural faces are 128 px; doors, trims, signs and furniture
textures are 64 px, all with labPBR _n/_s maps.

Run from repo root:
  ~/miniconda3/python -I tools/make_level13_assets.py
then:
  ~/miniconda3/python -I tools/make_long_beds.py l13_resident_bed l13_bntg_bed
  ~/miniconda3/python -I tools/make_level_block_drops.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
import make_level7_house_assets as h  # noqa: E402
import make_level9_assets as l9  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402

ROOT = l7.ROOT
ASSETS = l7.ASSETS
MODELS = ASSETS / "models/block/level13"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"

l9.MODELS = MODELS
l9.STATES = STATES
l9.ITEMS = ITEMS
l9.LOOT = LOOT
l7.TEX_BASE = ASSETS / "textures/block/level13"
l7.TEX_REAL = l7.REAL / "textures/block/level13"

S = l7.S
X, Y = l7.X, l7.Y
FACING_Y = l9.FACING_Y
dump, box, small, model = l9.dump, l9.box, l9.small, l9.model


def tex(name: str) -> str:
    return f"noclip_backrooms:block/level13/{name}"


l9.tex = tex


def item(name: str, m: str | None = None) -> None:
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": m or tex(name)}})


def self_drop(name: str) -> None:
    l9.self_drop(name)


def save64(name: str, rgb, height, smooth, f0, porosity=0.1, emissive=0.0) -> None:
    hh = np.broadcast_to(np.asarray(height, np.float32), (S, S))
    l7.save_pbr(name, np.clip(rgb, 0, 255), hh, smooth, f0, porosity, emissive)
    small(name)


def save64_rgba(name: str, rgba, height, smooth, f0, porosity=0.0, emissive=0.0) -> None:
    l7.save_pbr_rgba(name, np.clip(rgba, 0, 255), height, smooth, f0, porosity, emissive)
    small(name)


def custom_box(lo, hi, texture, uv=None, emission=0, faces=("north", "south", "east", "west", "up", "down")):
    if uv is None:
        return box(lo, hi, texture, emission, faces)
    f = {}
    for side in faces:
        f[side] = {"uv": uv[side] if isinstance(uv, dict) else list(uv), "texture": texture}
    e = {"from": lo, "to": hi, "faces": f}
    if emission:
        e["light_emission"] = emission
    return e


def facing_block(name: str, elements, tex_map: dict[str, str], item_model: str | None = None) -> None:
    model(name, tex_map, elements)
    variants = {}
    for facing, y in FACING_Y.items():
        v = {"model": tex(name)}
        if y:
            v["y"] = y
        variants[f"facing={facing}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})
    item(name, item_model)
    self_drop(name)


# ------------------------------------------------------------------ B04: 128 px architectural surfaces

def dirt_blend(fields, dirt, color, smooth_add=0.15):
    rgb, hh, sm, f0, por = fields
    c = np.array(color, np.float32)
    rgb = rgb + (c - rgb) * (dirt[..., None] * 0.65)
    return rgb, hh - dirt * 0.06, np.clip(sm + dirt * smooth_add, 0, 0.95), f0, por


def ceiling_popcorn(seed, dirt_fn=None):
    """S01 coarse popcorn plaster ceiling (#BCBAB8)."""
    g = l7.photo("PaintedPlaster017", seed)
    bumps = pfbm(S, seed + 1, 3, grids=(32, 64, 128))
    rough = (bumps - 0.5) * 0.35 + g * 0.25
    rgb = np.array((196, 194, 189), np.float32) * (1.0 + rough[..., None] * 0.32)
    fields = (rgb, 0.5 + rough * 0.6, np.full((S, S), 0.14, np.float32), 0.04, 0.25)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 17), (128, 118, 98), 0.1)
    return fields


def wall_cmu(seed, dirt_fn=None):
    """S01 painted concrete masonry unit blocks: mortar joints + semi-gloss warm-grey paint."""
    g_brick = l7.photo("Bricks075A", seed)
    g_paint = l7.photo("PaintedPlaster017", seed + 1)
    row = (Y // 16).astype(np.int32)
    shift = (row % 2) * 16
    mx = (X + shift) % 32
    my = Y % 16
    joint = ((mx < 1.5) | (my < 1.5)).astype(np.float32)
    rgb = np.array((172, 168, 160), np.float32) * (1.0 + g_paint[..., None] * 0.12 + g_brick[..., None] * 0.08)
    rgb = rgb * (1.0 - joint[..., None] * 0.11)
    hh = 0.58 + g_paint * 0.15 - joint * 0.24
    sm = np.full((S, S), 0.35, np.float32) - joint * 0.18
    fields = (rgb, hh, sm, 0.04, 0.12)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 23), (112, 106, 94), -0.05)
    return fields


def flat_paint(seed, base, amp=0.10, smooth=0.20, dirt_fn=None, dirt_col=(110, 102, 86)):
    g = l7.photo("PaintedPlaster017", seed)
    n = pfbm(S, seed + 2, 3, grids=(8, 16, 32)) - 0.5
    rgb = np.array(base, np.float32) * (1.0 + g[..., None] * amp + n[..., None] * amp * 0.5)
    fields = (rgb, 0.5 + g * 0.18, np.full((S, S), smooth, np.float32), 0.04, 0.18)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 31), dirt_col, 0.05)
    return fields


def wall_ruined(seed, cracked=False):
    """2022 disaster-damaged concrete & exposed brick."""
    g = l7.photo("Concrete034", seed)
    gb = l7.photo("Bricks075A", seed + 1)
    peel = np.clip((pfbm(S, seed + 2, 4, grids=(4, 8, 16, 32)) - (0.44 if cracked else 0.52)) * 5.0, 0, 1)
    plaster = np.array((156, 152, 144), np.float32) * (1.0 + g[..., None] * 0.25)
    brick = l7.tint((118, 72, 58), (82, 54, 46), pfbm(S, seed + 3, 3)) * (1.0 + gb[..., None] * 0.35)
    rgb = plaster * (1.0 - peel[..., None]) + brick * peel[..., None]
    if cracked:
        cr = np.clip(1.0 - np.abs(pfbm(S, seed + 4, 4, grids=(4, 8, 16, 32)) - 0.5) * 42.0, 0, 1)
        rgb = rgb * (1.0 - cr[..., None] * 0.55)
        hh = 0.55 + g * 0.2 - peel * 0.22 - cr * 0.25
    else:
        hh = 0.55 + g * 0.2 - peel * 0.22
    return rgb, hh, np.full((S, S), 0.14, np.float32), 0.04, 0.35


def terrazzo(seed, base, low, smooth_base=0.72, dirt_fn=None):
    """S01 waxed terrazzo floor: fine aggregate flecks + high labPBR smoothness for corridor reflection."""
    g = l7.photo("Concrete034", seed)
    speck1 = pfbm(S, seed + 1, 2, grids=(64, 128))
    speck2 = pfbm(S, seed + 2, 2, grids=(32, 64))
    dark_fleck = np.clip((speck1 - 0.62) * 8.0, 0, 1)
    light_fleck = np.clip((speck2 - 0.66) * 8.0, 0, 1)
    rgb = np.array(base, np.float32) * (1.0 + g[..., None] * 0.14)
    rgb = rgb * (1.0 - dark_fleck[..., None] * 0.28) + light_fleck[..., None] * np.array((42, 40, 38), np.float32)
    polish = np.clip(smooth_base + (pfbm(S, seed + 3, 2, grids=(8, 16)) - 0.5) * 0.10, 0.35, 0.90)
    fields = (rgb, 0.5 + g * 0.08, polish, 0.04, 0.05)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 41), low, -0.18)
    return fields


def carpet(seed, base, low, dirt_fn=None):
    g = l7.photo("Carpet016", seed)
    pile = pfbm(S, seed + 1, 2, grids=(64, 128)) - 0.5
    patch = pfbm(S, seed + 2, 3, grids=(4, 8, 16))
    rgb = l7.tint(base, low, patch * 0.5) * (1.0 + g[..., None] * 0.26 + pile[..., None] * 0.14)
    fields = (rgb, 0.5 + g * 0.35 + pile * 0.25, np.full((S, S), 0.12, np.float32), 0.04, 0.6)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 47), (46, 38, 30), 0.05)
    return fields


def hardwood(seed, dirt_fn=None):
    """S03 warm honey-oak hardwood planks."""
    g = l7.photo("Wood051", seed)
    plank = (Y // 16).astype(np.int32)
    seam_y = (Y % 16) < 1.0
    seam_x = ((X + (plank % 3) * 43) % 64) < 1.0
    seam = (seam_y | seam_x).astype(np.float32)
    tone = ((plank * 37) % 10) / 10.0
    grain = np.sin(X * 0.14 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    rgb = l7.tint((152, 108, 62), (118, 80, 44), tone * 0.5 + grain * 0.35) * (1.0 + g[..., None] * 0.24)
    rgb = rgb * (1.0 - seam[..., None] * 0.35)
    fields = (rgb, 0.55 + g * 0.22 - seam * 0.25, np.full((S, S), 0.45, np.float32) - seam * 0.25, 0.04, 0.12)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 53), (78, 56, 34), -0.1)
    return fields


def tile_entry(seed, dirt_fn=None):
    """S02 beige-grey foyer/bathroom square tiles."""
    g = l7.photo("Tiles107", seed)
    gx, gy = X % 32, Y % 32
    grout = ((gx < 1.5) | (gy < 1.5)).astype(np.float32)
    tile_var = ((((X // 32) * 17 + (Y // 32) * 31) % 7) / 7.0) * 0.08
    rgb = np.array((172, 166, 155), np.float32) * (0.96 + tile_var[..., None] + g[..., None] * 0.14)
    rgb = rgb * (1.0 - grout[..., None] * 0.28)
    fields = (rgb, 0.55 + g * 0.12 - grout * 0.25, np.full((S, S), 0.48, np.float32) - grout * 0.35, 0.04, 0.08)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 59), (118, 110, 96), -0.1)
    return fields


def linoleum_white(seed, dirt_fn=None):
    """S04 kitchenette pale grey-white sheet vinyl."""
    g = l7.photo("Concrete034", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32)) - 0.5
    rgb = np.array((192, 188, 178), np.float32) * (1.0 + g[..., None] * 0.12 + n[..., None] * 0.08)
    fields = (rgb, 0.5 + g * 0.08, np.full((S, S), 0.44, np.float32), 0.04, 0.06)
    if dirt_fn is not None:
        fields = dirt_blend(fields, dirt_fn(seed + 61), (132, 124, 108), -0.1)
    return fields


def architectural() -> None:
    l9.cube("l13_ceiling_popcorn", [("", ceiling_popcorn(1301)), ("_1", ceiling_popcorn(1302, l7.stain)),
                                     ("_8", ceiling_popcorn(1303, l7.mould))])
    l9.cube("l13_wall_cmu", [("", wall_cmu(1304)), ("_4", wall_cmu(1305, l7.streaks)),
                             ("_9", wall_cmu(1306, l7.spots))])
    l9.cube("l13_wall_drywall", [("", flat_paint(1307, (176, 168, 156), 0.07, 0.18)),
                                 ("_1", flat_paint(1308, (172, 164, 152), 0.07, 0.18, l7.stain))])
    l9.cube("l13_wall_warm", [("", flat_paint(1309, (206, 168, 118), 0.08, 0.22)),
                              ("_9", flat_paint(1310, (200, 162, 114), 0.08, 0.22, l7.spots))])
    l9.cube("l13_wall_motel_sage", [("", flat_paint(1311, (124, 112, 86), 0.09, 0.20)),
                                    ("_4", flat_paint(1312, (118, 108, 82), 0.09, 0.20, l7.streaks, (82, 74, 56)))])
    l9.cube("l13_wall_olive_dim", [("", flat_paint(1313, (78, 88, 56), 0.11, 0.16)),
                                   ("_8", flat_paint(1314, (72, 82, 52), 0.11, 0.16, l7.mould, (38, 44, 28)))])
    l9.cube("l13_wall_ruined", [("", wall_ruined(1315, False)), ("_7", wall_ruined(1316, True))])
    l9.cube("l13_wall_yellow_deep", [("", flat_paint(1317, (196, 152, 68), 0.09, 0.20)),
                                     ("_3", flat_paint(1318, (190, 146, 64), 0.09, 0.20, l7.streaks, (132, 98, 40)))])

    l9.cube("l13_floor_terrazzo_center", [("", terrazzo(1319, (136, 131, 122), (96, 92, 84), 0.74)),
                                          ("_9", terrazzo(1320, (132, 127, 118), (92, 88, 80), 0.70, l7.spots))])
    l9.cube("l13_floor_terrazzo_border", [("", terrazzo(1321, (58, 54, 49), (38, 35, 32), 0.68)),
                                          ("_4", terrazzo(1322, (56, 52, 47), (36, 33, 30), 0.62, l7.spots))])
    l9.cube("l13_carpet_brown", [("", carpet(1323, (82, 70, 60), (62, 52, 44))),
                                 ("_9", carpet(1324, (78, 66, 56), (58, 48, 40), l7.spots))])
    l9.cube("l13_carpet_motel", [("", carpet(1325, (112, 84, 44), (82, 60, 30))),
                                 ("_9", carpet(1326, (108, 80, 42), (78, 56, 28), l7.spots))])
    l9.cube("l13_floor_hardwood", [("", hardwood(1327)), ("_9", hardwood(1328, l7.spots))])
    l9.cube("l13_floor_tile_entry", [("", tile_entry(1329)), ("_9", tile_entry(1330, l7.spots))])
    l9.cube("l13_floor_linoleum_white", [("", linoleum_white(1331)), ("_1", linoleum_white(1332, l7.stain))])

    l9.cube("l13_stair_slab", [("", flat_paint(1333, (140, 138, 132), 0.14, 0.22))])
    l9.stairs("l13_stair_steps", "l13_stair_slab")

    # Elevator frame: brushed dark grey steel
    ge = l7.photo("Metal032", 1334)
    ef = (np.array((102, 104, 106), np.float32) * (1.0 + ge[..., None] * 0.22),
          0.5 + ge * 0.2, np.full((S, S), 0.55, np.float32), 0.85, 0.0)
    l9.cube("l13_elevator_frame", [("", ef)])

    # Rubble pile block (rough concrete + broken brick)
    gr = l7.photo("Gravel022", 1335)
    nr = pfbm(S, 1336, 4, grids=(8, 16, 32, 64))
    rb = l7.tint((118, 114, 108), (74, 70, 66), nr) * (1.0 + gr[..., None] * 0.4)
    l9.cube("l13_rubble", [("", (rb, 0.45 + gr * 0.5, np.full((S, S), 0.08, np.float32), 0.04, 0.4))])


# ------------------------------------------------------------------ 4-state flush ceiling lamps

def lamp_textures():
    # Ceiling backing (128px) reuses l13_ceiling_popcorn; metal housing & glowing tubes are 64px.
    gm = l7.photo("PaintedMetal004", 1340)
    save64("l13_lamp_housing", np.array((218, 218, 212), np.float32) * (1.0 + gm[..., None] * 0.14),
           0.5 + gm * 0.15, np.full((S, S), 0.45, np.float32), 0.5, 0.0)

    specs = {
        "batten": {
            "lit": ((248, 250, 244), 1.0),
            "flicker_on": ((242, 246, 236), 0.92),
            "dying": ((228, 198, 132), 0.55),
            "off": ((118, 120, 116), 0.0),
        },
        "dome": {
            "lit": ((214, 244, 216), 1.0),
            "flicker_on": ((204, 236, 206), 0.92),
            "dying": ((176, 196, 146), 0.50),
            "off": ((98, 106, 94), 0.0),
        },
        "room": {
            "lit": ((252, 236, 204), 1.0),
            "flicker_on": ((244, 224, 188), 0.90),
            "dying": ((216, 172, 106), 0.50),
            "off": ((132, 126, 118), 0.0),
        },
    }
    for kind, modes in specs.items():
        for state, (col, em) in modes.items():
            n = pfbm(S, 1341, 3, grids=(8, 16, 32))
            rgb = np.array(col, np.float32) * (0.94 + n[..., None] * 0.10)
            save64(f"l13_{kind}_tube_{state}", rgb, 0.55 + n * 0.1, np.full((S, S), 0.85, np.float32), 0.04, 0.0, em)


def lamps() -> None:
    lamp_textures()

    # 1. l13_batten_light (axis=x|z, mode=lit|broken|flicker|dying, on=true|false)
    # Ceiling slab occupies y=3..16; slender metal housing y=1.5..3; glowing single tube y=0.5..1.8 (north-south along z).
    def batten_elements(tube_tex, em):
        return [
            box([0, 3, 0], [16, 16, 16], "#ceil"),
            box([6.5, 1.8, 0], [9.5, 3, 16], "#housing"),
            box([6.2, 1.0, 0], [9.8, 2.8, 1], "#housing"),
            box([6.2, 1.0, 15], [9.8, 2.8, 16], "#housing"),
            box([7.1, 0.5, 1], [8.9, 1.8, 15], tube_tex, emission=em),
        ]

    # 2. l13_dome_light (mode, on): olive/plaster ceiling slab y=3..16 + stepped semi-bowl dome y=0..3
    def dome_elements(tube_tex, em):
        return [
            box([0, 3, 0], [16, 16, 16], "#ceil"),
            box([3, 2, 3], [13, 3, 13], "#housing"),
            box([4, 0.8, 4], [12, 2, 12], tube_tex, emission=em),
            box([5.5, 0.0, 5.5], [10.5, 0.8, 10.5], tube_tex, emission=em),
        ]

    # 3. l13_room_light (mode, on): plaster ceiling slab y=3..16 + flush round warm fixture y=1..3
    def room_elements(tube_tex, em):
        return [
            box([0, 3, 0], [16, 16, 16], "#ceil"),
            box([4.5, 1.8, 4.5], [11.5, 3, 11.5], "#housing"),
            box([5.5, 1.0, 5.5], [10.5, 1.8, 10.5], tube_tex, emission=em),
        ]

    builders = {
        "l13_batten_light": ("batten", batten_elements, "l13_ceiling_popcorn", True),
        "l13_dome_light": ("dome", dome_elements, "l13_wall_olive_dim", False),
        "l13_room_light": ("room", room_elements, "l13_ceiling_popcorn", False),
    }
    state_map = {
        ("lit", "true"): ("lit", 15),
        ("lit", "false"): ("lit", 15),
        ("broken", "true"): ("off", 0),
        ("broken", "false"): ("off", 0),
        ("flicker", "true"): ("flicker_on", 12),
        ("flicker", "false"): ("off", 0),
        ("dying", "true"): ("dying", 8),
        ("dying", "false"): ("dying", 8),
    }

    for block_id, (kind, fn, ceil_tex, has_axis) in builders.items():
        created = {}
        for suffix, em in (("lit", 15), ("flicker_on", 12), ("dying", 8), ("off", 0)):
            mname = f"{block_id}_{suffix}"
            t = {
                "ceil": tex(ceil_tex),
                "housing": tex("l13_lamp_housing"),
                "tube": tex(f"l13_{kind}_tube_{suffix}"),
                "particle": tex(ceil_tex),
            }
            model(mname, t, fn("#tube", em))
            created[suffix] = mname
        variants = {}
        for (mode, on), (suffix, _) in state_map.items():
            if has_axis:
                for axis in ("z", "x"):
                    mv = {"model": tex(created[suffix])}
                    if axis == "x":
                        mv["y"] = 90
                    variants[f"axis={axis},mode={mode},on={on}"] = mv
            else:
                variants[f"mode={mode},on={on}"] = {"model": tex(created[suffix])}
        dump(STATES / f"{block_id}.json", {"variants": variants})
        item(block_id, tex(created["lit"]))
        self_drop(block_id)


# ------------------------------------------------------------------ doors & corridor/wall details (64 px)

def doors_and_details() -> None:
    # 1. White hinged door (S02) & Brushed metal elevator door
    for half, top in (("_bottom", False), ("_top", True)):
        rgb, hh, sm, f0, por = h.door_half(1350 + top, top)
        lum = rgb.mean(axis=2, keepdims=True) / 100.0
        brass = (rgb[..., 0] > rgb[..., 2] * 1.6)[..., None]
        w_rgb = np.where(brass, rgb, np.array((226, 224, 218), np.float32) * np.clip(0.58 + lum * 0.42, 0, 1.0))
        save64(f"l13_door_white{half}", w_rgb, hh, 0.35, f0, por)

        gm = l7.photo("Metal032", 1352 + top)
        e_rgb = np.array((122, 125, 128), np.float32) * (1.0 + gm[..., None] * 0.20)
        seam = np.abs(X - 63.5) < 2.0
        e_rgb = np.where(seam[..., None], e_rgb * 0.55, e_rgb)
        save64(f"l13_door_elevator{half}", e_rgb, 0.5 + gm * 0.2, 0.58, 0.85, 0.0)

    for dname in ("l13_door_white", "l13_door_elevator"):
        for half in ("bottom", "top"):
            for side in ("left", "right"):
                for op in ("", "_open"):
                    dump(MODELS / f"{dname}_{half}_{side}{op}.json", {
                        "parent": f"minecraft:block/door_{half}_{side}{op}",
                        "textures": {"bottom": tex(f"{dname}_bottom"), "top": tex(f"{dname}_top")},
                    })
        closed = {"east": 0, "south": 90, "west": 180, "north": 270}
        open_l = {"east": 90, "south": 180, "west": 270, "north": 0}
        open_r = {"east": 270, "south": 0, "west": 90, "north": 180}
        variants = {}
        for facing in closed:
            for half, part in (("lower", "bottom"), ("upper", "top")):
                for hinge in ("left", "right"):
                    for op in ("false", "true"):
                        mv = {"model": tex(f"{dname}_{part}_{hinge}{'_open' if op == 'true' else ''}")}
                        rot = (open_l if hinge == "left" else open_r)[facing] if op == "true" else closed[facing]
                        if rot:
                            mv["y"] = rot
                        variants[f"facing={facing},half={half},hinge={hinge},open={op}"] = mv
        dump(STATES / f"{dname}.json", {"variants": variants})
        item(dname, tex(f"{dname}_top_left"))
        self_drop(dname)

    # 2. Shared trim & fixture 64px textures
    gw = l7.photo("Wood051", 1354)
    save64("l13_trim_white", np.array((232, 230, 224), np.float32) * (1.0 + gw[..., None] * 0.08), 0.52 + gw * 0.08, 0.36, 0.04, 0.1)

    # Outlet faceplate (ivory plastic with twin socket slots)
    gp = l7.photo("Plastic006", 1355)
    out_rgb = np.array((222, 218, 206), np.float32) * (1.0 + gp[..., None] * 0.06)
    for sy in (34, 86):
        slot1 = (np.abs(X - 48) < 3) & (np.abs(Y - sy) < 10)
        slot2 = (np.abs(X - 80) < 3) & (np.abs(Y - sy) < 10)
        ground = (np.hypot(X - 64, Y - (sy + 16)) < 4.5)
        out_rgb = np.where((slot1 | slot2 | ground)[..., None], np.array((28, 26, 24), np.float32), out_rgb)
    save64("l13_outlet_face", out_rgb, 0.55, 0.42, 0.04, 0.05)

    # Red EXIT sign face
    exit_rgb = np.full((S, S, 3), (48, 12, 12), np.float32)
    mask_border = (X > 8) & (X < 120) & (Y > 28) & (Y < 100)
    exit_rgb = np.where(mask_border[..., None], np.array((198, 28, 28), np.float32), exit_rgb)
    # Draw crisp block letters E X I T centered
    letters = np.zeros((S, S), bool)
    # E (x 20..36)
    letters |= (X >= 20) & (X <= 24) & (Y >= 42) & (Y <= 86)
    letters |= (X >= 20) & (X <= 36) & (((Y >= 42) & (Y <= 47)) | ((Y >= 61) & (Y <= 66)) | ((Y >= 81) & (Y <= 86)))
    # X (x 44..62)
    t_x = (Y - 42) / 44.0
    letters |= (Y >= 42) & (Y <= 86) & ((np.abs(X - (44 + t_x * 18)) < 2.5) | (np.abs(X - (62 - t_x * 18)) < 2.5))
    # I (x 70..80)
    letters |= (X >= 73) & (X <= 77) & (Y >= 42) & (Y <= 86)
    letters |= (X >= 69) & (X <= 81) & (((Y >= 42) & (Y <= 47)) | ((Y >= 81) & (Y <= 86)))
    # T (x 88..108)
    letters |= (X >= 88) & (X <= 108) & (Y >= 42) & (Y <= 47)
    letters |= (X >= 96) & (X <= 100) & (Y >= 42) & (Y <= 86)
    exit_rgb = np.where(letters[..., None], np.array((255, 198, 192), np.float32), exit_rgb)
    save64("l13_exit_sign_face", exit_rgb, 0.55, 0.5, 0.04, 0.0, np.where(letters, 0.95, 0.25))

    # Crown molding (mounted against north wall at z=0..2, y=13..16)
    facing_block("l13_crown_molding", [
        box([0, 14, 0], [16, 16, 2], "#m"),
        box([0, 13, 0], [16, 14, 1], "#m"),
    ], {"m": tex("l13_trim_white"), "particle": tex("l13_trim_white")})

    # Smoke detector (ceiling circular disc + sensor grille)
    model("l13_smoke_detector", {"m": tex("l13_trim_white"), "particle": tex("l13_trim_white")}, [
        box([5, 14.5, 5], [11, 16, 11], "#m"),
        box([6, 13.8, 6], [10, 14.5, 10], "#m"),
    ])
    dump(STATES / "l13_smoke_detector.json", {"variants": {"": {"model": tex("l13_smoke_detector")}}})
    item("l13_smoke_detector")
    self_drop("l13_smoke_detector")

    # Ceiling red EXIT sign
    facing_block("l13_exit_sign_red", [
        box([7.5, 13, 7.5], [8.5, 16, 8.5], "#frame"),
        box([3, 8, 7], [13, 13, 9], "#face", emission=8),
    ], {"frame": tex("l13_lamp_housing"), "face": tex("l13_exit_sign_face"), "particle": tex("l13_exit_sign_face")})

    # Wall dual outlet (mounted on north wall z=0..0.6, y=3..7 -> ~0.3m high)
    facing_block("l13_outlet", [
        custom_box([6.5, 3, 0], [9.5, 7, 0.6], "#face", uv=[2, 2, 14, 14]),
    ], {"face": tex("l13_outlet_face"), "particle": tex("l13_outlet_face")})


# ------------------------------------------------------------------ B05: 64 px furniture & S05 4-tier fridge

def furniture_materials() -> None:
    # Wood tones
    for name, base, low, seed in (
        ("l13_wood_mahogany", (96, 46, 26), (58, 26, 14), 1360),
        ("l13_wood_oak_light", (176, 138, 92), (140, 106, 66), 1361),
        ("l13_wood_dark", (68, 46, 32), (44, 28, 18), 1362),
    ):
        g = l7.photo("Wood051", seed)
        grain = np.sin(Y * 0.14 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
        rgb = l7.tint(base, low, grain * 0.65) * (1.0 + g[..., None] * 0.25)
        save64(name, rgb, 0.5 + g * 0.25, np.full((S, S), 0.45, np.float32), 0.04, 0.15)

    # Fabric / bedding
    gf = l7.photo("Fabric028", 1363)
    save64("l13_bed_olive_quilt",
           l7.tint((82, 86, 64), (58, 62, 44), pfbm(S, 1364, 4, grids=(4, 8, 16))) * (1.0 + gf[..., None] * 0.22),
           0.5 + gf * 0.35, np.full((S, S), 0.10, np.float32), 0.04, 0.5)
    save64("l13_pillow_white",
           np.array((236, 234, 228), np.float32) * (1.0 + gf[..., None] * 0.12),
           0.55 + gf * 0.2, np.full((S, S), 0.12, np.float32), 0.04, 0.4)
    # BNTG orange-green striped bedspread (S04)
    stripe = ((X // 6) % 2 == 0).astype(np.float32)
    bntg_rgb = l7.tint((98, 102, 74), (206, 78, 22), stripe) * (1.0 + gf[..., None] * 0.20)
    save64("l13_bed_bntg_stripe", bntg_rgb, 0.5 + gf * 0.3, np.full((S, S), 0.12, np.float32), 0.04, 0.45)

    # Tab-top white curtain (S03) with subtle vertical pleats
    pleat = np.sin(X * 0.45) * 0.08 + 1.0
    save64("l13_curtain_white",
           np.array((232, 228, 218), np.float32) * pleat[..., None] * (1.0 + gf[..., None] * 0.12),
           0.5 + pleat * 0.15, np.full((S, S), 0.10, np.float32), 0.04, 0.4)

    # Cardboard (S02, original barcode only)
    gc = l7.photo("Cardboard004", 1365)
    cb_rgb = np.array((156, 118, 76), np.float32) * (1.0 + gc[..., None] * 0.22)
    save64("l13_cardboard", cb_rgb, 0.5 + gc * 0.25, np.full((S, S), 0.14, np.float32), 0.04, 0.4)
    cb_label = cb_rgb.copy()
    sticker = (X > 46) & (X < 92) & (Y > 56) & (Y < 86)
    bars = sticker & (Y > 64) & (Y < 80) & (((X // 3) % 2) == 0)
    cb_label = np.where(sticker[..., None], np.array((234, 232, 224), np.float32), cb_label)
    cb_label = np.where(bars[..., None], np.array((28, 28, 30), np.float32), cb_label)
    save64("l13_cardboard_label", cb_label, 0.52 + gc * 0.2, np.full((S, S), 0.16, np.float32), 0.04, 0.35)

    # Plastics, teal vinyl, blue-violet bins, wicker, stainless steel
    gp = l7.photo("Plastic006", 1366)
    save64("l13_teal_vinyl", np.array((36, 74, 78), np.float32) * (1.0 + gp[..., None] * 0.14),
           0.5 + gp * 0.12, np.full((S, S), 0.35, np.float32), 0.04, 0.05)
    save64("l13_plastic_purple", np.array((86, 82, 134), np.float32) * (1.0 + gp[..., None] * 0.14),
           0.5 + gp * 0.1, np.full((S, S), 0.52, np.float32), 0.04, 0.0)
    save64("l13_plastic_grey", np.array((164, 168, 170), np.float32) * (1.0 + gp[..., None] * 0.12),
           0.5 + gp * 0.1, np.full((S, S), 0.44, np.float32), 0.04, 0.0)
    save64("l13_black_fabric", np.array((28, 28, 32), np.float32) * (1.0 + gf[..., None] * 0.18),
           0.48 + gf * 0.2, np.full((S, S), 0.12, np.float32), 0.04, 0.35)
    save64("l13_white_sheet", np.array((236, 234, 228), np.float32) * (1.0 + gf[..., None] * 0.16),
           0.52 + gf * 0.25, np.full((S, S), 0.10, np.float32), 0.04, 0.45)
    save64("l13_blue_towel", np.array((56, 124, 146), np.float32) * (1.0 + gf[..., None] * 0.18),
           0.5 + gf * 0.25, np.full((S, S), 0.12, np.float32), 0.04, 0.45)
    save64("l13_orange_cup", np.array((224, 72, 24), np.float32) * (1.0 + gp[..., None] * 0.1),
           0.5, np.full((S, S), 0.45, np.float32), 0.04, 0.0)
    save64("l13_pink_flower", np.array((212, 112, 146), np.float32) * (1.0 + gf[..., None] * 0.15),
           0.55, np.full((S, S), 0.2, np.float32), 0.04, 0.2)

    # Wicker weave + warm pleated lampshade
    weave = (np.sin(X * 0.4) * np.sin(Y * 0.4)) * 0.22 + 1.0
    save64("l13_wicker", np.array((186, 138, 84), np.float32) * weave[..., None],
           0.5 + weave * 0.2, np.full((S, S), 0.22, np.float32), 0.04, 0.25)
    pleat_warm = np.sin(X * 0.5) * 0.08 + 1.0
    save64("l13_warm_shade", np.array((246, 204, 126), np.float32) * pleat_warm[..., None],
           0.55, np.full((S, S), 0.25, np.float32), 0.04, 0.2, 0.85)

    # Chrome / brushed steel / dark metal
    gm = l7.photo("Metal032", 1367)
    save64("l13_metal_chrome", np.array((196, 198, 202), np.float32) * (1.0 + gm[..., None] * 0.12),
           0.5 + gm * 0.1, np.full((S, S), 0.82, np.float32), 0.90, 0.0)
    save64("l13_metal_black", np.array((34, 34, 36), np.float32) * (1.0 + gm[..., None] * 0.14),
           0.5 + gm * 0.12, np.full((S, S), 0.45, np.float32), 0.75, 0.0)

    # TV screen off / static on
    save64("l13_tv_off", np.array((36, 40, 38), np.float32) * (0.9 + pfbm(S, 1368, 3)[..., None] * 0.2),
           0.5, np.full((S, S), 0.85, np.float32), 0.04, 0.0)
    snow = pfbm(S, 1369, 2, grids=(64, 128))
    band = (np.sin(Y * 0.35) > 0.3).astype(np.float32) * 0.25
    save64("l13_tv_on", np.array((156, 168, 164), np.float32) * (0.65 + snow[..., None] * 0.45 + band[..., None]),
           0.5, np.full((S, S), 0.85, np.float32), 0.04, 0.0, 0.75)

    # Chess board top (8x8 dark & ivory squares)
    cx, cy = (X // 16).astype(np.int32) % 2, (Y // 16).astype(np.int32) % 2
    dark_sq = (cx ^ cy) == 1
    save64("l13_chess_top",
           np.where(dark_sq[..., None], np.array((52, 42, 34), np.float32), np.array((224, 212, 188), np.float32)),
           0.52, np.full((S, S), 0.48, np.float32), 0.04, 0.05)

    # Re-Alliance poster (S06 original handshake redraw on white circular badge, no stolen raster)
    p = np.full((S, S, 3), (244, 244, 240), np.float32)
    dist_c = np.hypot(X - 64, Y - 60)
    ring = (dist_c > 50) & (dist_c < 53)
    p = np.where(ring[..., None], np.array((214, 214, 210), np.float32), p)
    # Left sleeve tan/olive + beige palm
    l_sleeve = (X >= 14) & (X <= 38) & (np.abs((Y - 58) - (X - 14) * 0.32) < 12)
    l_cuff = (X >= 34) & (X <= 44) & (np.abs((Y - 64) - (X - 34) * 0.32) < 12)
    l_hand = (X >= 42) & (X <= 82) & (np.abs((Y - 62) - (X - 42) * 0.12) < 11)
    # Right bright-blue hand + red/green sleeves
    r_hand = (X >= 56) & (X <= 86) & (np.abs((Y - 54) + (X - 86) * 0.18) < 10)
    r_cuff = (X >= 84) & (X <= 95) & (np.abs((Y - 52) + (X - 84) * 0.28) < 12)
    r_sleeve = (X >= 95) & (X <= 114) & (np.abs((Y - 48) + (X - 95) * 0.28) < 12)
    banner = (X >= 22) & (X <= 106) & (Y >= 114) & (Y <= 120)
    p = np.where(l_sleeve[..., None], np.array((166, 155, 92), np.float32), p)
    p = np.where(l_cuff[..., None], np.array((48, 46, 20), np.float32), p)
    p = np.where(l_hand[..., None], np.array((208, 206, 180), np.float32), p)
    p = np.where(r_hand[..., None], np.array((26, 62, 224), np.float32), p)
    p = np.where(r_cuff[..., None], np.array((224, 34, 34), np.float32), p)
    p = np.where(r_sleeve[..., None], np.array((36, 212, 48), np.float32), p)
    p = np.where(banner[..., None], np.array((48, 52, 56), np.float32), p)
    save64("l13_realliance_art", p, 0.52, np.full((S, S), 0.22, np.float32), 0.04, 0.2)


def fridge_textures_and_models() -> None:
    """S05: 2-block tall retro fridge with 90-degree openable door & 4 real 3D acrylic door racks."""
    gp = l7.photo("Plastic006", 1370)
    # Exterior warm-white retro enamel
    enamel = np.array((228, 226, 218), np.float32) * (1.0 + gp[..., None] * 0.08)
    save64("l13_fridge_enamel", enamel, 0.52, np.full((S, S), 0.68, np.float32), 0.04, 0.0)
    # Ribbed horizontal white door liner (S05 signature horizontal grooves!)
    rib = (np.sin(Y * (2.0 * np.pi / 8.0)) > 0.35).astype(np.float32)
    liner = np.array((224, 226, 226), np.float32) * (1.0 - rib[..., None] * 0.12)
    save64("l13_fridge_liner", liner, 0.55 - rib * 0.22, np.full((S, S), 0.55, np.float32), 0.04, 0.0)
    # Acrylic shelf rail (cool grey-blue glossy plastic)
    save64("l13_fridge_acrylic", np.array((172, 182, 186), np.float32) * (1.0 + gp[..., None] * 0.08),
           0.52, np.full((S, S), 0.85, np.float32), 0.04, 0.0)
    # Small bottle/jar/ointment colors (zero real trademarks)
    for cname, col, sm in (
        ("l13_bottle_clear", (214, 222, 222), 0.85),
        ("l13_bottle_orange", (222, 128, 34), 0.72),
        ("l13_bottle_redcap", (188, 38, 32), 0.65),
        ("l13_bottle_cola", (52, 28, 22), 0.82),
        ("l13_bottle_bluecap", (44, 118, 206), 0.75),
        ("l13_bottle_green", (66, 152, 68), 0.68),
        ("l13_jar_tan", (196, 152, 98), 0.72),
        ("l13_jar_mayo", (228, 220, 188), 0.72),
        ("l13_box_ointment", (224, 108, 72), 0.35),
    ):
        save64(cname, np.array(col, np.float32) * (0.94 + gp[..., None] * 0.12),
               0.55, np.full((S, S), sm, np.float32), 0.04, 0.0)

    t_base = {
        "enamel": tex("l13_fridge_enamel"),
        "liner": tex("l13_fridge_liner"),
        "acrylic": tex("l13_fridge_acrylic"),
        "chrome": tex("l13_metal_chrome"),
        "black": tex("l13_black_fabric"),
        "clear": tex("l13_bottle_clear"),
        "orange": tex("l13_bottle_orange"),
        "red": tex("l13_bottle_redcap"),
        "cola": tex("l13_bottle_cola"),
        "blue": tex("l13_bottle_bluecap"),
        "green": tex("l13_bottle_green"),
        "tan": tex("l13_jar_tan"),
        "mayo": tex("l13_jar_mayo"),
        "ointment": tex("l13_box_ointment"),
        "particle": tex("l13_fridge_enamel"),
    }

    def closed_elements(is_upper):
        y0, y1 = (0, 15.5) if is_upper else (0.5, 16)
        hy0, hy1 = (2, 7) if is_upper else (10, 15)
        return [
            box([1, 0, 2], [15, 16, 15.5], "#enamel"),
            box([1, y0, 0.6], [15, y1, 2], "#enamel"),
            box([2, hy0, 0], [3, hy1, 0.6], "#chrome"),
        ]

    # Open door swung 90 degrees forward from right hinge (x=13.5..15, z=-13.5..1.5), inner face toward -x
    def open_elements(is_upper, stocked):
        els = [
            # Hollow cabinet shell (back, left, right, top/bottom)
            box([1, 0, 14], [15, 16, 15.5], "#enamel"),
            box([1, 0, 2], [2.2, 16, 14], "#enamel"),
            box([13.8, 0, 2], [15, 16, 14], "#enamel"),
            box([2.2, 8, 3], [13.8, 9, 14], "#liner"),
            # Swung door slab (outer enamel + inner ribbed liner)
            box([14.2, 0.2, -13.5], [15.4, 15.8, 1.5], "#enamel"),
            custom_box([13.4, 0.2, -13.5], [14.2, 15.8, 1.5], "#liner", uv=[0, 0, 16, 16]),
        ]
        # Two acrylic door racks per half (lower block: racks 1 & 2; upper block: racks 3 & 4)
        for ry in (1.5, 9.0):
            els += [
                box([10.4, ry, -13.0], [13.4, ry + 0.5, 1.0], "#acrylic"),
                box([10.2, ry, -13.0], [10.6, ry + 2.2, 1.0], "#acrylic"),
                box([10.4, ry, -13.2], [13.4, ry + 2.2, -12.7], "#acrylic"),
                box([10.4, ry, 0.7], [13.4, ry + 2.2, 1.2], "#acrylic"),
            ]
        if not stocked:
            return els

        if is_upper:
            # Top rack (ry=9.0): 4 tall white-cap clear glass bottles + orange-red ointment box + black pouch
            for bz in (-9.8, -7.8, -5.8, -3.8):
                els += [
                    box([11.0, 9.5, bz], [12.8, 13.8, bz + 1.5], "#clear"),
                    box([11.3, 13.8, bz + 0.2], [12.5, 14.5, bz + 1.3], "#enamel"),
                ]
            els.append(box([11.2, 9.5, -2.0], [13.1, 11.4, 0.6], "#ointment"))
            els.append(box([11.4, 11.4, -2.2], [13.2, 14.0, 0.6], "#black"))
            # Second rack (ry=1.5): 3 mini orange juice bottles (green cap) + foil sticks + 3 red-cap jars
            for bz in (-12.0, -10.3, -8.6):
                els += [
                    box([11.2, 2.0, bz], [12.7, 5.2, bz + 1.3], "#orange"),
                    box([11.4, 5.2, bz + 0.15], [12.5, 5.7, bz + 1.15], "#green"),
                ]
            els.append(box([11.2, 2.0, -6.9], [12.8, 6.4, -5.2], "#chrome"))  # foil packs
            for bz, jtex in ((-4.8, "#mayo"), (-2.8, "#red"), (-0.8, "#tan")):
                els += [
                    box([11.0, 2.0, bz], [12.9, 5.6, bz + 1.7], jtex),
                    box([11.2, 5.6, bz + 0.1], [12.7, 6.2, bz + 1.6], "#red"),
                ]
            # Interior cabinet items
            els += [
                box([4, 9, 6], [7, 11.5, 10], "#ointment"),
                box([8, 9, 7], [11, 12.5, 10], "#clear"),
            ]
        else:
            # Third rack (ry=9.0): 4 tall square spice bottles + 2 short jars + green squeeze bottle + 2 jars
            for bz in (-12.4, -10.9, -9.4, -7.9):
                els += [
                    box([11.2, 9.5, bz], [12.8, 13.8, bz + 1.2], "#tan"),
                    box([11.4, 13.8, bz + 0.1], [12.6, 14.3, bz + 1.1], "#enamel"),
                ]
            els += [
                box([11.1, 9.5, -6.2], [12.8, 12.3, -4.6], "#green"),
                box([11.2, 9.5, -4.3], [12.8, 11.9, -2.7], "#tan"),
                box([11.1, 9.5, -2.3], [12.9, 14.2, -0.7], "#green"),
                box([11.0, 9.5, -0.4], [13.0, 12.9, 1.0], "#mayo"),
                box([11.2, 12.9, -0.3], [12.8, 13.4, 0.9], "#red"),
            ]
            # Bottom rack (ry=1.5): large red-cap dark cola + large blue-cap water + small bottles
            els += [
                box([11.2, 2.0, -12.4], [12.8, 5.2, -10.9], "#green"),
                box([11.3, 2.0, -10.5], [12.7, 4.6, -9.2], "#black"),
                box([10.8, 2.0, -8.2], [13.1, 7.6, -5.8], "#cola"),
                box([11.1, 6.2, -8.25], [12.9, 7.2, -5.75], "#red"),   # blank red label band
                box([11.5, 7.6, -7.4], [12.4, 8.3, -6.5], "#red"),     # red cap
                box([10.8, 2.0, -5.1], [13.1, 7.5, -2.7], "#blue"),
                box([11.5, 7.5, -4.3], [12.4, 8.2, -3.5], "#blue"),    # blue cap
                box([11.1, 2.0, -2.0], [12.9, 5.8, -0.2], "#clear"),
                box([11.4, 5.8, -1.5], [12.6, 6.5, -0.7], "#red"),
            ]
            els += [
                box([4, 1, 6], [8, 3.5, 10], "#mayo"),
                box([9, 1, 7], [12, 4.5, 10], "#orange"),
            ]
        return els

    variants = {}
    for half in ("lower", "upper"):
        is_upper = half == "upper"
        m_closed = f"l13_fridge_{half}_closed"
        model(m_closed, t_base, closed_elements(is_upper))
        for stocked in ("false", "true"):
            m_open = f"l13_fridge_{half}_open_{'full' if stocked == 'true' else 'empty'}"
            model(m_open, t_base, open_elements(is_upper, stocked == "true"))
        for facing, y in FACING_Y.items():
            for op in ("false", "true"):
                for stocked in ("false", "true"):
                    mname = m_closed if op == "false" else f"l13_fridge_{half}_open_{'full' if stocked == 'true' else 'empty'}"
                    mv = {"model": tex(mname)}
                    if y:
                        mv["y"] = y
                    variants[f"facing={facing},half={half},open={op},stocked={stocked}"] = mv
    dump(STATES / "l13_fridge.json", {"variants": variants})
    item("l13_fridge", tex("l13_fridge_lower_closed"))
    self_drop("l13_fridge")


def beds() -> None:
    """1-cell LongBedBlock base models (stretched into head/foot by tools/make_long_beds.py)."""
    # S03 resident bed: mahogany low frame + olive wrinkled quilt + white pillow + dark folded coat at head
    model("l13_resident_bed", {
        "frame": tex("l13_wood_mahogany"),
        "quilt": tex("l13_bed_olive_quilt"),
        "pillow": tex("l13_pillow_white"),
        "coat": tex("l13_black_fabric"),
        "particle": tex("l13_bed_olive_quilt"),
    }, [
        box([0, 0, 0], [16, 4, 16], "#frame"),
        box([0.5, 4, 0], [15.5, 10, 16], "#quilt"),
        box([2, 10, 1], [14, 12.5, 6], "#pillow"),
        box([10, 10.5, 1.5], [14.5, 13.5, 5], "#coat"),
    ])
    item("l13_resident_bed")
    self_drop("l13_resident_bed")

    # S04 BNTG striped bed: dark wood legs + bright orange-green striped spread + white pillow
    model("l13_bntg_bed", {
        "frame": tex("l13_wood_dark"),
        "quilt": tex("l13_bed_bntg_stripe"),
        "pillow": tex("l13_pillow_white"),
        "particle": tex("l13_bed_bntg_stripe"),
    }, [
        box([1, 0, 1], [3, 3, 3], "#frame"),
        box([13, 0, 1], [15, 3, 3], "#frame"),
        box([1, 0, 13], [3, 3, 15], "#frame"),
        box([13, 0, 13], [15, 3, 15], "#frame"),
        box([0.5, 3, 0], [15.5, 9.5, 16], "#quilt"),
        box([2, 9.5, 1], [14, 12, 6], "#pillow"),
    ])
    item("l13_bntg_bed")
    self_drop("l13_bntg_bed")


def furniture() -> None:
    furniture_materials()
    fridge_textures_and_models()
    beds()

    # S03 tab-top white curtain on upper wall (against north wall z=0..2, y=2..15)
    facing_block("l13_tab_curtain", [
        box([0, 14.5, 0.5], [16, 15.2, 1.2], "#rod"),
        box([0, 2, 0.6], [16, 13.8, 1.4], "#curtain"),
        box([1, 13.8, 0.7], [2.5, 15.3, 1.3], "#curtain"),
        box([5, 13.8, 0.7], [6.5, 15.3, 1.3], "#curtain"),
        box([9.5, 13.8, 0.7], [11, 15.3, 1.3], "#curtain"),
        box([13.5, 13.8, 0.7], [15, 15.3, 1.3], "#curtain"),
    ], {"rod": tex("l13_metal_chrome"), "curtain": tex("l13_curtain_white"), "particle": tex("l13_curtain_white")})

    # S03 long-arm black-shade bedside swing lamp
    facing_block("l13_swing_lamp", [
        box([5, 0, 10], [11, 1, 15], "#metal"),
        box([7.5, 1, 12], [8.5, 10, 13], "#chrome"),
        box([7.5, 10, 6], [8.5, 11, 13], "#chrome"),
        box([5.5, 7.5, 4], [10.5, 10.5, 8], "#metal"),
        box([6.5, 6.8, 5], [9.5, 7.6, 7], "#bulb", emission=12),
    ], {"metal": tex("l13_metal_black"), "chrome": tex("l13_metal_chrome"),
        "bulb": tex("l13_warm_shade"), "particle": tex("l13_metal_black")})

    # S04 wicker-base pleated nightstand lamp
    facing_block("l13_wicker_lamp", [
        box([2, 0, 2], [14, 8, 14], "#stand"),
        box([5.5, 8, 5.5], [10.5, 12.5, 10.5], "#wicker"),
        box([4.5, 12.5, 4.5], [11.5, 16, 11.5], "#shade", emission=12),
    ], {"stand": tex("l13_wood_dark"), "wicker": tex("l13_wicker"),
        "shade": tex("l13_warm_shade"), "particle": tex("l13_wicker")})

    # S03 stacked translucent purple-blue storage bins + small top box
    facing_block("l13_plastic_bin", [
        box([2, 0, 3], [14, 6.5, 13], "#bin"),
        box([1.5, 6.5, 2.5], [14.5, 7.5, 13.5], "#lid"),
        box([2.5, 7.5, 3.5], [13.5, 13.5, 12.5], "#bin"),
        box([2, 13.5, 3], [14, 14.3, 13], "#lid"),
        box([5, 14.3, 5], [11, 17, 11], "#box"),
    ], {"bin": tex("l13_plastic_purple"), "lid": tex("l13_plastic_grey"),
        "box": tex("l13_cardboard_label"), "particle": tex("l13_plastic_purple")})

    # S03 slotted grey-blue laundry basket
    facing_block("l13_laundry_basket", [
        box([2, 0, 3], [14, 1, 13], "#grey"),
        box([2, 1, 3], [14, 10, 4], "#grey"),
        box([2, 1, 12], [14, 10, 13], "#grey"),
        box([2, 1, 4], [3, 10, 12], "#grey"),
        box([13, 1, 4], [14, 10, 12], "#grey"),
        box([1.5, 9.5, 2.5], [14.5, 11, 13.5], "#rim"),
    ], {"grey": tex("l13_plastic_grey"), "rim": tex("l13_plastic_purple"), "particle": tex("l13_plastic_grey")})

    # S02 open corrugated moving box stuffed with white papers (original barcode)
    facing_block("l13_moving_box_open", [
        box([2, 0, 3], [14, 10, 13], "#label"),
        box([2, 10, 1.5], [14, 11.2, 3.5], "#plain"),
        box([2, 10, 12.5], [14, 11.2, 14.5], "#plain"),
        box([3.5, 8.5, 4.5], [12.5, 12.2, 11.5], "#paper"),
    ], {"label": tex("l13_cardboard_label"), "plain": tex("l13_cardboard"),
        "paper": tex("l13_white_sheet"), "particle": tex("l13_cardboard_label")})

    # S02 closed moving box + flat white carton
    facing_block("l13_moving_box_closed", [
        box([1.5, 0, 2.5], [13.5, 9, 13.5], "#plain"),
        box([11, 0, 1], [15.5, 2.5, 9], "#paper"),
    ], {"plain": tex("l13_cardboard"), "paper": tex("l13_white_sheet"), "particle": tex("l13_cardboard")})

    # S02 black soft satchel bag
    facing_block("l13_black_satchel", [
        box([2, 0, 5], [14, 7.5, 11], "#bag"),
        box([5, 7.5, 7], [11, 9, 9], "#bag"),
        box([7, 3, 4.5], [9, 5, 5], "#metal"),
    ], {"bag": tex("l13_black_fabric"), "metal": tex("l13_metal_chrome"), "particle": tex("l13_black_fabric")})

    # S02 scattered boots, blue towel & grey dumbbell
    facing_block("l13_floor_shoes", [
        box([2, 0, 3], [5, 5, 8], "#shoe"),
        box([6, 0, 4], [9, 4.5, 9], "#shoe"),
        box([9, 0, 9], [14.5, 1.2, 14], "#towel"),
        box([2, 0, 10], [8, 2.2, 12.5], "#metal"),
    ], {"shoe": tex("l13_black_fabric"), "towel": tex("l13_blue_towel"),
        "metal": tex("l13_plastic_grey"), "particle": tex("l13_black_fabric")})

    # S02 foreground draped sofa with wrinkled white sheet + floral pillow
    facing_block("l13_draped_sofa", [
        box([0, 0, 2], [16, 7, 15], "#sheet"),
        box([0, 7, 10], [16, 15, 15], "#sheet"),
        box([2, 7.5, 7], [7, 13, 10.5], "#pillow"),
    ], {"sheet": tex("l13_white_sheet"), "pillow": tex("l13_bed_olive_quilt"), "particle": tex("l13_white_sheet")})

    # S04 motel round wood table with Level 11 orange-red white-lid soda cup, backpacks, pink flower
    facing_block("l13_motel_table", [
        box([7, 0, 7], [9, 10, 9], "#wood"),
        box([4, 0, 4], [12, 1, 12], "#wood"),
        box([0.5, 10, 0.5], [15.5, 11.5, 15.5], "#wood"),
        # Orange soda cup + white lid
        box([2.5, 11.5, 3], [4.5, 14.5, 5], "#cup"),
        box([2.3, 14.5, 2.8], [4.7, 15.1, 5.2], "#lid"),
        # Backpacks & pink plastic flower
        box([6.5, 11.5, 6], [12.5, 13.8, 12], "#pack"),
        box([1.5, 11.5, 10], [4.2, 14.2, 13], "#flower"),
    ], {"wood": tex("l13_wood_oak_light"), "cup": tex("l13_orange_cup"), "lid": tex("l13_white_sheet"),
        "pack": tex("l13_black_fabric"), "flower": tex("l13_pink_flower"), "particle": tex("l13_wood_oak_light")})

    # S04 dark teal vinyl dining chair
    facing_block("l13_teal_chair", [
        box([2, 0, 2], [4, 7, 4], "#wood"),
        box([12, 0, 2], [14, 7, 4], "#wood"),
        box([2, 0, 12], [4, 7, 14], "#wood"),
        box([12, 0, 12], [14, 7, 14], "#wood"),
        box([2, 7, 2], [14, 9, 14], "#teal"),
        box([2, 9, 12], [4, 16, 14], "#wood"),
        box([12, 9, 12], [14, 16, 14], "#wood"),
        box([3, 11, 12.2], [13, 15.5, 13.8], "#teal"),
    ], {"wood": tex("l13_wood_oak_light"), "teal": tex("l13_teal_vinyl"), "particle": tex("l13_teal_vinyl")})

    # S04 compact white kitchenette (stove knobs + sink + styrofoam takeout box!)
    facing_block("l13_kitchenette", [
        box([0, 0, 1], [16, 13, 15], "#white"),
        box([0, 13, 1], [16, 14, 15], "#top"),
        box([2, 11, 0.5], [14, 12.5, 1], "#knobs"),
        box([9.5, 14, 3], [14.5, 14.4, 11], "#chrome"),
        box([11.5, 14, 12], [12.5, 16, 13], "#chrome"),
        # White styrofoam takeout box
        box([2, 14, 4], [6.5, 15.8, 8.5], "#foam"),
    ], {"white": tex("l13_fridge_enamel"), "top": tex("l13_wood_oak_light"), "knobs": tex("l13_metal_black"),
        "chrome": tex("l13_metal_chrome"), "foam": tex("l13_white_sheet"), "particle": tex("l13_fridge_enamel")})

    # S04 wall-mounted white twin-door cabinet
    facing_block("l13_wall_cabinet_white", [
        box([1, 2, 6], [15, 15, 16], "#white"),
        box([1.2, 2.2, 5.2], [7.8, 14.8, 6], "#white"),
        box([8.2, 2.2, 5.2], [14.8, 14.8, 6], "#white"),
        box([6.8, 6, 4.8], [7.4, 9, 5.2], "#chrome"),
        box([8.6, 6, 4.8], [9.2, 9, 5.2], "#chrome"),
    ], {"white": tex("l13_fridge_enamel"), "chrome": tex("l13_metal_chrome"), "particle": tex("l13_fridge_enamel")})

    # Retro CRT TV (on=false|true)
    tv_variants = {}
    for on_str, scr_tex, em in (("false", "l13_tv_off", 0), ("true", "l13_tv_on", 9)):
        mname = f"l13_tv_{'on' if on_str == 'true' else 'off'}"
        model(mname, {"case": tex("l13_wood_dark"), "scr": tex(scr_tex),
                      "chrome": tex("l13_metal_chrome"), "particle": tex("l13_wood_dark")}, [
            box([1, 0, 3], [15, 12, 15], "#case"),
            box([2.5, 2, 2.4], [12.5, 10, 3], "#scr", emission=em),
            box([13, 8, 2.4], [14.2, 9.5, 3], "#chrome"),
            box([13, 5.5, 2.4], [14.2, 7, 3], "#chrome"),
            box([6, 12, 11], [6.6, 15.5, 11.6], "#chrome"),
            box([9.4, 12, 11], [10, 15.5, 11.6], "#chrome"),
        ])
        for facing, y in FACING_Y.items():
            mv = {"model": tex(mname)}
            if y:
                mv["y"] = y
            tv_variants[f"facing={facing},on={on_str}"] = mv
    dump(STATES / "l13_tv.json", {"variants": tv_variants})
    item("l13_tv", tex("l13_tv_off"))
    self_drop("l13_tv")

    # Porcelain bathtub
    facing_block("l13_bathtub", [
        box([1, 0, 1], [15, 2, 15], "#tub"),
        box([1, 2, 1], [15, 10, 2.5], "#tub"),
        box([1, 2, 13.5], [15, 10, 15], "#tub"),
        box([1, 2, 2.5], [2.5, 10, 13.5], "#tub"),
        box([13.5, 2, 2.5], [15, 10, 13.5], "#tub"),
        box([7, 10, 1.2], [9, 12.5, 2.5], "#chrome"),
    ], {"tub": tex("l13_fridge_enamel"), "chrome": tex("l13_metal_chrome"), "particle": tex("l13_fridge_enamel")})

    # Chess board table (for B08 Level 157 exit)
    facing_block("l13_chess_board", [
        box([2, 0, 2], [3.5, 10, 3.5], "#wood"),
        box([12.5, 0, 2], [14, 10, 3.5], "#wood"),
        box([2, 0, 12.5], [3.5, 10, 14], "#wood"),
        box([12.5, 0, 12.5], [14, 10, 14], "#wood"),
        box([1, 10, 1], [15, 11.5, 15], "#wood"),
        box([3, 11.5, 3], [13, 12, 13], "#board"),
        box([4.5, 12, 4.5], [5.5, 14, 5.5], "#piece"),
        box([10.5, 12, 10.5], [11.5, 14, 11.5], "#dark"),
    ], {"wood": tex("l13_wood_dark"), "board": tex("l13_chess_top"),
        "piece": tex("l13_white_sheet"), "dark": tex("l13_metal_black"), "particle": tex("l13_chess_top")})

    # S06 Re-Alliance wall poster (flat against north wall z=0..0.4 -> facing south into room)
    facing_block("l13_realliance_poster", [
        custom_box([2, 2, 0], [14, 14, 0.4], "#art", uv=[0, 0, 16, 16]),
    ], {"art": tex("l13_realliance_art"), "particle": tex("l13_realliance_art")})


def item_sprites() -> None:
    """B07 regenerating fridge snacks (64x64 pixel-art item icons, zero real trademarks)."""
    tex_item_dir = ASSETS / "textures/item"
    model_item_dir = ASSETS / "models/item"
    tex_item_dir.mkdir(parents=True, exist_ok=True)
    model_item_dir.mkdir(parents=True, exist_ok=True)

    gx, gy = np.meshgrid(np.arange(64), np.arange(64))

    def save_sprite(iid: str, rgba: np.ndarray) -> None:
        Image.fromarray(rgba, "RGBA").save(tex_item_dir / f"{iid}.png")
        dump(model_item_dir / f"{iid}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"noclip_backrooms:item/{iid}"},
        })
        dump(ITEMS / f"{iid}.json", {
            "model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{iid}"},
        })

    # 1. l13_microwave_meal: foil-sealed beige tray with warm orange-brown entree band
    img = np.zeros((64, 64, 4), np.uint8)
    tray = (gx >= 10) & (gx <= 53) & (gy >= 18) & (gy <= 47)
    rim = tray & ((gx <= 13) | (gx >= 50) | (gy <= 21) | (gy >= 44))
    label = (gx >= 15) & (gx <= 48) & (gy >= 23) & (gy <= 42)
    band = (gx >= 18) & (gx <= 45) & (gy >= 28) & (gy <= 37)
    img[tray] = (206, 204, 198, 255)
    img[rim] = (158, 160, 164, 255)
    img[label] = (232, 224, 204, 255)
    img[band] = (198, 102, 52, 255)
    save_sprite("l13_microwave_meal", img)

    # 2. l13_retro_cola: dark glass cola bottle with red cap & cream waist label
    img = np.zeros((64, 64, 4), np.uint8)
    cap = (gx >= 27) & (gx <= 36) & (gy >= 8) & (gy <= 13)
    neck = (gx >= 28) & (gx <= 35) & (gy >= 14) & (gy <= 24)
    shoulder = (gy >= 25) & (gy <= 31) & (np.abs(gx - 31.5) <= (3.5 + (gy - 25) * 1.1))
    body = (gx >= 22) & (gx <= 41) & (gy >= 32) & (gy <= 55)
    stripe = (gx >= 22) & (gx <= 41) & (gy >= 37) & (gy <= 45)
    red_bar = (gx >= 22) & (gx <= 41) & (gy >= 39) & (gy <= 43)
    hi = (gx >= 25) & (gx <= 26) & (gy >= 28) & (gy <= 52)
    img[neck | shoulder | body] = (54, 28, 20, 255)
    img[cap] = (196, 40, 34, 255)
    img[stripe] = (234, 228, 214, 255)
    img[red_bar] = (176, 36, 34, 255)
    img[hi] = (122, 84, 72, 255)
    save_sprite("l13_retro_cola", img)

    # 3. l13_mini_orange_juice: small chunky bottle with green cap
    img = np.zeros((64, 64, 4), np.uint8)
    cap = (gx >= 26) & (gx <= 37) & (gy >= 13) & (gy <= 19)
    shoulder = (gy >= 20) & (gy <= 27) & (np.abs(gx - 31.5) <= (5.5 + (gy - 20) * 0.8))
    body = (gx >= 21) & (gx <= 42) & (gy >= 28) & (gy <= 52)
    label = (gx >= 21) & (gx <= 42) & (gy >= 35) & (gy <= 44)
    img[shoulder | body] = (232, 136, 34, 255)
    img[cap] = (62, 152, 66, 255)
    img[label] = (242, 238, 216, 255)
    img[(gx >= 24) & (gx <= 25) & (gy >= 26) & (gy <= 49)] = (248, 198, 92, 255)
    save_sprite("l13_mini_orange_juice", img)


PARTS = {
    "architectural": architectural,
    "lamps": lamps,
    "doors": doors_and_details,
    "furniture": furniture,
    "items": item_sprites,
}


def main(argv):
    for name in argv or PARTS:
        PARTS[name]()
        print("made", name)


if __name__ == "__main__":
    main(sys.argv[1:])
