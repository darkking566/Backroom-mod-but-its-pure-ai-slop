"""Level 8 Phase 1 assets: settlements spatial & prop de-vanillafication + 4 survival items.

Standalone rerunnable generator (does NOT touch make_level8_b07_assets.py / b09 / b12):
- 17 l8_ blocks (8 construction & tent kit blocks + 9 settlement/pool props) with base + realistic (_n/_s) textures
- 4 64px item textures (l8_caving_suit, l8_hot_soup, l8_kazoo, l8_pocket_heater) + item/equipment JSONs
- Custom 64x32 humanoid armor texture for l8_caving_suit with reflective orange/silver caving safety stripes

Run from repo root:
  ~/miniconda3/python tools/make_level8_upgrade_p1.py
  ~/miniconda3/python tools/resize_realistic.py
  ~/miniconda3/python tools/make_level_block_drops.py
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_level7_b04_assets as l7  # noqa: E402
from make_level6_seamless import pfbm  # noqa: E402

ROOT = l7.ROOT
ASSETS = l7.ASSETS
MODELS = ASSETS / "models/block/level8"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
ITEM_MODELS = ASSETS / "models/item"
ITEM_TEX = ASSETS / "textures/item"
EQUIP = ASSETS / "equipment"
ARMOR_TEX = ASSETS / "textures/entity/equipment"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"

l7.TEX_BASE = ASSETS / "textures/block/level8"
l7.TEX_REAL = l7.REAL / "textures/block/level8"

S = l7.S
X, Y = l7.X, l7.Y
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def tex(name):
    return f"noclip_backrooms:block/level8/{name}"


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def save_tex64(name, rgb, hh, sm, f0, por, em=0.0):
    hh2 = np.broadcast_to(np.asarray(hh, np.float32), (S, S))
    l7.save_pbr(name, np.clip(rgb, 0, 255), hh2, sm, f0, por, em)
    for p in (l7.TEX_BASE / f"{name}.png", l7.TEX_REAL / f"{name}.png",
              l7.TEX_REAL / f"{name}_n.png", l7.TEX_REAL / f"{name}_s.png"):
        im = Image.open(p)
        if im.size != (64, 64):
            im.resize((64, 64), Image.Resampling.NEAREST if p.stem.endswith(("_n", "_s"))
                      else Image.Resampling.LANCZOS).save(p)


def self_drop(name):
    table = LOOT / f"{name}.json"
    if not table.exists():
        dump(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"noclip_backrooms:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": f"noclip_backrooms:blocks/{name}"})


def block_item(name, model=None):
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": model or tex(name)}})


def box(lo, hi, texture="#all", faces=("north", "south", "east", "west", "up", "down")):
    for v in lo + hi:
        assert 0.0 <= v <= 16.0, f"model coordinate out of [0,16]: {lo}..{hi}"
    f = {}
    for side in faces:
        if side in ("up", "down"):
            uv = [lo[0], lo[2], hi[0], hi[2]]
        elif side in ("north", "south"):
            uv = [lo[0], 16 - hi[1], hi[0], 16 - lo[1]]
        else:
            uv = [lo[2], 16 - hi[1], hi[2], 16 - lo[1]]
        uv = [min(16.0, max(0.0, float(u))) for u in uv]
        if uv[0] == uv[2]:
            uv[2] = min(16.0, uv[0] + 1.0)
        if uv[1] == uv[3]:
            uv[3] = min(16.0, uv[1] + 1.0)
        f[side] = {"uv": uv, "texture": texture}
    return {"from": lo, "to": hi, "faces": f}


def prop_model(name, textures_map, elements, particle=None):
    textures_full = {k: tex(v) for k, v in textures_map.items()}
    textures_full["particle"] = tex(particle or next(iter(textures_map.values())))
    dump(MODELS / f"{name}.json", {
        "parent": "minecraft:block/block",
        "textures": textures_full,
        "elements": elements,
    })


def facing_states(name, model_name=None):
    m = model_name or name
    variants = {}
    for facing, rot in FACING_Y.items():
        v = {"model": tex(m)}
        if rot:
            v["y"] = rot
        variants[f"facing={facing}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})


def big_prop_states(name, parts_count):
    variants = {}
    for part in range(12):
        model_suffix = f"_p{part if part < parts_count else 0}"
        for facing, rot in FACING_Y.items():
            v = {"model": tex(name + model_suffix)}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},part={part}"] = v
    dump(STATES / f"{name}.json", {"variants": variants})


def cube_variants(name, variants, weights=None):
    fields = l7.share([f for _, f in variants]) if len(variants) > 1 else [list(variants[0][1])]
    names = []
    for (suffix, _), f in zip(variants, fields):
        n = name + suffix
        l7.save_pbr(n, np.clip(f[0], 0, 255), *f[1:])
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}})
        names.append(n)
    w = weights or ([6] + [2] * (len(names) - 1))
    state = ({"model": tex(names[0])} if len(names) == 1
             else [{"model": tex(m), "weight": wt} for m, wt in zip(names, w)])
    dump(STATES / f"{name}.json", {"variants": {"": state}})
    block_item(name)
    self_drop(name)


# ------------------------------------------------------------------ 128px surface & sheet blocks

def make_outpost_floor(seed, dirt=None):
    g = l7.photo("Metal032", seed)
    # Diamond anti-slip tread ribs
    u = (X + Y) % 16
    v = (X - Y) % 16
    diamond = ((np.abs(u - 8) < 2.1) & (np.abs(v - 8) < 4.8)) | ((np.abs(v - 8) < 2.1) & (np.abs(u - 8) < 4.8))
    seam = (X < 2) | (X >= S - 2) | (Y < 2) | (Y >= S - 2)
    rivet = ((np.abs(X - 8) < 1.6) | (np.abs(X - (S - 8)) < 1.6)) & ((np.abs(Y - 8) < 1.6) | (np.abs(Y - (S - 8)) < 1.6))
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((74, 78, 84), (48, 52, 56), n * 0.6) * (1.0 + g[..., None] * 0.25)
    rgb = np.where(diamond[..., None], rgb * 1.16 + 8, rgb)
    rgb = np.where(seam[..., None], rgb * 0.65, rgb)
    rgb = np.where(rivet[..., None], rgb * 1.25 + 12, rgb)
    hh = 0.45 + g * 0.12 + np.where(diamond, 0.18, 0.0) + np.where(rivet, 0.25, 0.0) - np.where(seam, 0.22, 0.0)
    sm = 0.38 + np.where(diamond, 0.14, 0.0)
    if dirt is not None:
        rgb = rgb + (np.array((42, 40, 36), np.float32) - rgb) * (dirt[..., None] * 0.65)
        sm = sm * (1.0 - dirt * 0.5)
    return rgb, hh, sm, 0.78, 0.05


def make_steel_strut(seed, rust=None):
    g = l7.photo("Metal049A", seed)
    rg = l7.photo("Rust004", seed + 3)
    flange = (X < 18) | (X >= S - 18)
    web_bolt = (np.abs(X - 9) < 2.2) | (np.abs(X - (S - 9)) < 2.2)
    bolt_row = (Y % 32 >= 14) & (Y % 32 <= 18) & web_bolt
    n = pfbm(S, seed + 2, 3, grids=(8, 16, 32))
    rgb = l7.tint((86, 90, 96), (56, 58, 62), n * 0.65) * (1.0 + g[..., None] * 0.22)
    rgb = np.where(flange[..., None], rgb * 1.12, rgb * 0.88)
    rust_mask = np.clip((pfbm(S, seed + 7, 4, grids=(8, 16, 32, 64)) - 0.55) * 3.5, 0, 1)
    if rust is not None:
        rust_mask = np.maximum(rust_mask, rust * 0.85)
    rust_col = l7.tint((112, 58, 32), (68, 38, 22), np.clip(rg + 0.5, 0, 1))
    rgb = rgb + (rust_col - rgb) * rust_mask[..., None] * 0.75
    rgb = np.where(bolt_row[..., None], np.array((128, 132, 138), np.float32), rgb)
    hh = 0.45 + np.where(flange, 0.16, 0.0) + np.where(bolt_row, 0.22, 0.0) + g * 0.1 - rust_mask * 0.08
    sm = 0.45 * (1.0 - rust_mask * 0.75)
    return rgb, hh, sm, 0.75 * (1.0 - rust_mask * 0.85), 0.1


def make_crate_stack(seed, dirty=False):
    g = l7.photo("Wood051", seed)
    frame = (X < 12) | (X >= S - 12) | (Y < 12) | (Y >= S - 12)
    brace = (np.abs(X - Y) < 7) & (~frame)
    plank_gap = (Y % 24 < 2) & (~frame)
    rgb = l7.tint((132, 102, 68), (94, 70, 44), pfbm(S, seed + 1, 3) * 0.65) * (1.0 + g[..., None] * 0.28)
    rgb = np.where(frame[..., None], rgb * 0.82, rgb)
    rgb = np.where(brace[..., None], rgb * 0.92, rgb)
    rgb = np.where(plank_gap[..., None], rgb * 0.5, rgb)
    # Corner steel brackets & stenciled stripe
    corner = ((X < 18) | (X >= S - 18)) & ((Y < 18) | (Y >= S - 18))
    stencil = (Y >= 56) & (Y <= 72) & (X >= 34) & (X <= 94) & ((X // 6) % 2 == 0)
    rgb = np.where(corner[..., None], np.array((56, 60, 64), np.float32), rgb)
    rgb = np.where(stencil[..., None], np.array((42, 44, 38), np.float32), rgb)
    if dirty:
        d = l7.stain(seed + 5)
        rgb = rgb * (1.0 - d[..., None] * 0.35)
    hh = 0.5 + np.where(frame, 0.15, 0.0) + np.where(corner, 0.22, 0.0) - np.where(plank_gap, 0.25, 0.0) + g * 0.12
    sm = np.where(corner, 0.42, 0.16)
    f0 = np.where(corner, 0.72, 0.04)
    return rgb, hh, sm, f0, 0.35


def make_canvas(seed, hi, lo, dirty=False):
    g = l7.photo("Fabric030", seed)
    weave = ((X % 4 < 2) ^ (Y % 4 < 2)).astype(np.float32) * 0.08
    seam = (X < 4) | (X >= S - 4) | (np.abs(Y - S // 2) < 2)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint(hi, lo, n * 0.65) * (1.0 + g[..., None] * 0.24 + weave[..., None])
    rgb = np.where(seam[..., None], rgb * 0.74, rgb)
    if dirty:
        mud = np.clip((pfbm(S, seed + 4, 4, grids=(8, 16, 32)) - 0.48) * 3.0, 0, 1)
        rgb = rgb + (np.array((58, 48, 38), np.float32) - rgb) * mud[..., None] * 0.72
    hh = 0.5 + weave + g * 0.12 - np.where(seam, 0.1, 0.0)
    return rgb, hh, 0.12, 0.04, 0.65


def build_surfaces_and_tents():
    cube_variants("l8_outpost_floor", [
        ("", make_outpost_floor(8401)),
        ("_v1", make_outpost_floor(8402)),
        ("_1", make_outpost_floor(8403, l7.stain(8404))),
    ], [6, 4, 2])
    cube_variants("l8_steel_strut", [
        ("", make_steel_strut(8411)),
        ("_v1", make_steel_strut(8412)),
        ("_9", make_steel_strut(8413, l7.spots(8414))),
    ], [6, 4, 2])
    cube_variants("l8_crate_stack", [
        ("", make_crate_stack(8421)),
        ("_v1", make_crate_stack(8422)),
        ("_9", make_crate_stack(8423, dirty=True)),
    ], [5, 5, 2])

    # Tent canvas (clean orange & olive green), 128px since elements span 16x16
    for name, seed, hi, lo in (
        ("l8_tent_canvas_orange", 8431, (224, 114, 38), (178, 82, 24)),
        ("l8_tent_canvas_green", 8432, (88, 108, 68), (58, 74, 44)),
        ("l8_tent_canvas_dirty", 8433, (118, 98, 74), (78, 62, 46)),
    ):
        rgb, hh, sm, f0, por = make_canvas(seed, hi, lo, dirty=("dirty" in name))
        l7.save_pbr(name, rgb, hh, sm, f0, por)

    tent_elems = [
        box([0, 0, 0], [16, 4, 16]),
        box([1, 4, 1], [15, 7, 15]),
        box([3, 7, 2], [13, 10, 14]),
    ]
    prop_model("l8_tent_canvas_orange", {"all": "l8_tent_canvas_orange"}, tent_elems)
    prop_model("l8_tent_canvas_green", {"all": "l8_tent_canvas_green"}, tent_elems)
    dump(STATES / "l8_tent_canvas.json", {"variants": {
        "green=false": {"model": tex("l8_tent_canvas_orange")},
        "green=true": {"model": tex("l8_tent_canvas_green")},
    }})
    block_item("l8_tent_canvas", tex("l8_tent_canvas_orange"))
    self_drop("l8_tent_canvas")

    prop_model("l8_tent_canvas_dirty", {"all": "l8_tent_canvas_dirty"}, tent_elems)
    dump(STATES / "l8_tent_canvas_dirty.json", {"variants": {"": {"model": tex("l8_tent_canvas_dirty")}}})
    block_item("l8_tent_canvas_dirty")
    self_drop("l8_tent_canvas_dirty")

    # Tattered sheet (128px groundsheet/curtain)
    rgb, hh, sm, f0, por = make_canvas(8434, (142, 132, 118), (88, 78, 66), dirty=True)
    l7.save_pbr("l8_tattered_sheet", rgb, hh, sm, f0, por)
    prop_model("l8_tattered_sheet", {"all": "l8_tattered_sheet"}, [
        box([0, 0, 0], [16, 1.0, 16]),
        box([1.5, 1.0, 2.0], [14.0, 1.5, 13.5]),
    ])
    dump(STATES / "l8_tattered_sheet.json", {"variants": {"": {"model": tex("l8_tattered_sheet")}}})
    block_item("l8_tattered_sheet")
    self_drop("l8_tattered_sheet")


# ------------------------------------------------------------------ 64px props & welcome sign

def build_tent_frame():
    g = l7.photo("Metal032", 8441)
    rgb = l7.tint((152, 156, 160), (96, 100, 106), pfbm(S, 8442, 3) * 0.6) * (1.0 + g[..., None] * 0.2)
    save_tex64("l8_tent_frame", rgb, 0.5 + g * 0.1, 0.45, 0.72, 0.08)
    prop_model("l8_tent_frame", {"all": "l8_tent_frame"}, [
        box([6.5, 0, 6.5], [9.5, 16, 9.5]),
        box([4.0, 0, 4.0], [12.0, 1.5, 12.0]),
        box([5.5, 3.0, 5.5], [10.5, 4.5, 10.5]),
        box([5.5, 11.5, 5.5], [10.5, 13.0, 10.5]),
    ])
    dump(STATES / "l8_tent_frame.json", {"variants": {"": {"model": tex("l8_tent_frame")}}})
    block_item("l8_tent_frame")
    self_drop("l8_tent_frame")


def build_work_lamp():
    g = l7.photo("Metal049A", 8451)
    frame_rgb = l7.tint((68, 72, 74), (42, 44, 46), pfbm(S, 8452, 3) * 0.5) * (1.0 + g[..., None] * 0.2)
    save_tex64("l8_work_lamp_frame", frame_rgb, 0.5 + g * 0.1, 0.35, 0.72, 0.1)

    bulb_on = np.broadcast_to(np.array((255, 226, 146), np.float32), (S, S, 3)).copy()
    bulb_on += pfbm(S, 8453, 2)[..., None] * 18.0
    save_tex64("l8_work_lamp_bulb_on", bulb_on, 0.7, 0.85, 0.04, 0.0, em=0.94)

    bulb_off = np.broadcast_to(np.array((76, 80, 82), np.float32), (S, S, 3)).copy()
    bulb_off += pfbm(S, 8454, 2)[..., None] * 14.0
    save_tex64("l8_work_lamp_bulb_off", bulb_off, 0.5, 0.55, 0.04, 0.0, em=0.0)

    for hanging in (True, False):
        for lit in (True, False):
            suffix = f"_{'hanging' if hanging else 'standing'}_{'on' if lit else 'off'}"
            bulb = "l8_work_lamp_bulb_on" if lit else "l8_work_lamp_bulb_off"
            if hanging:
                elems = [
                    box([7.2, 13.0, 7.2], [8.8, 16.0, 8.8], "#frame"),
                    box([5.0, 11.5, 5.0], [11.0, 13.5, 11.0], "#frame"),
                    box([5.6, 8.0, 5.6], [10.4, 11.5, 10.4], "#bulb"),
                    box([5.0, 7.0, 5.0], [11.0, 8.2, 11.0], "#frame"),
                ]
            else:
                elems = [
                    box([5.0, 0.0, 5.0], [11.0, 1.5, 11.0], "#frame"),
                    box([5.6, 1.5, 5.6], [10.4, 5.5, 10.4], "#bulb"),
                    box([5.0, 5.5, 5.0], [11.0, 7.5, 11.0], "#frame"),
                    box([7.0, 7.5, 7.0], [9.0, 9.0, 9.0], "#frame"),
                ]
            prop_model(f"l8_work_lamp{suffix}", {"frame": "l8_work_lamp_frame", "bulb": bulb}, elems, "l8_work_lamp_frame")
    dump(STATES / "l8_work_lamp.json", {"variants": {
        "hanging=true,lit=true": {"model": tex("l8_work_lamp_hanging_on")},
        "hanging=true,lit=false": {"model": tex("l8_work_lamp_hanging_off")},
        "hanging=false,lit=true": {"model": tex("l8_work_lamp_standing_on")},
        "hanging=false,lit=false": {"model": tex("l8_work_lamp_standing_off")},
    }})
    block_item("l8_work_lamp", tex("l8_work_lamp_hanging_on"))
    self_drop("l8_work_lamp")


def build_welcome_sign():
    g = l7.photo("PaintedMetal004", 8461)
    # 6 panels: row 0 = bottom (p0,p1,p2), row 1 = top (p3,p4,p5). Outer edge carries glowing #C9E05A border!
    variants = {}
    for part in range(6):
        row, col = divmod(part, 3)
        name = f"l8_welcome_sign_p{part}"
        rgb = l7.tint((42, 48, 42), (28, 32, 28), pfbm(S, 8462 + part, 3) * 0.5) * (1.0 + g[..., None] * 0.18)
        em = np.zeros((S, S), np.float32)
        border = np.zeros((S, S), bool)
        if row == 1:
            border |= (Y >= 8) & (Y <= 16)
        else:
            border |= (Y >= S - 16) & (Y <= S - 8)
        if col == 0:
            border |= (X >= 8) & (X <= 16)
        if col == 2:
            border |= (X >= S - 16) & (X <= S - 8)
        # Corner M.E.G. diagonal stencil ticks on top-left and bottom-right panels
        if part in (3, 5):
            diag = (np.abs((X - 36) + (Y - 36)) < 4) & (X >= 22) & (X <= 50) & (Y >= 22) & (Y <= 50)
            border |= diag
        glow_col = np.array((201, 224, 90), np.float32)  # #C9E05A M.E.G. fluorescent yellow-green
        rgb = np.where(border[..., None], glow_col, rgb)
        em = np.where(border, 0.90, 0.06)
        l7.save_pbr(name, rgb, 0.5 + g * 0.08 + np.where(border, 0.05, 0.0), 0.3, 0.2, 0.1, em)
        prop_model(name, {"all": name}, [
            box([0.0, 0.0, 11.0], [16.0, 16.0, 15.0]),
        ])
        variants[f"part={part}"] = {"model": tex(name)}
    dump(STATES / "l8_welcome_sign.json", {"variants": variants})


def build_radio_desk():
    g_metal = l7.photo("Metal032", 8471)
    desk = l7.tint((74, 82, 72), (50, 56, 48), pfbm(S, 8472, 3) * 0.5) * (1.0 + g_metal[..., None] * 0.2)
    save_tex64("l8_radio_desk_body", desk, 0.5 + g_metal * 0.1, 0.35, 0.65, 0.1)

    face = l7.tint((38, 42, 40), (26, 28, 28), pfbm(S, 8473, 2) * 0.4)
    dial = (X >= 22) & (X <= 106) & (Y >= 36) & (Y <= 66)
    needle = (X >= 62) & (X <= 66) & (Y >= 36) & (Y <= 66)
    led = ((X - 34) ** 2 + (Y - 94) ** 2 <= 25)
    face = np.where(dial[..., None], np.array((218, 178, 86), np.float32), face)
    face = np.where(needle[..., None], np.array((220, 62, 42), np.float32), face)
    face = np.where(led[..., None], np.array((110, 232, 128), np.float32), face)
    em = np.where(dial, 0.78, 0.0) + np.where(led, 0.92, 0.0)
    save_tex64("l8_radio_desk_face", face, 0.5, 0.4, 0.2, 0.05, em=em)

    elems = [
        box([1.5, 0.0, 2.5], [3.5, 7.0, 4.5], "#body"),
        box([12.5, 0.0, 2.5], [14.5, 7.0, 4.5], "#body"),
        box([1.5, 0.0, 11.5], [3.5, 7.0, 13.5], "#body"),
        box([12.5, 0.0, 11.5], [14.5, 7.0, 13.5], "#body"),
        box([1.0, 7.0, 2.0], [15.0, 8.5, 14.0], "#body"),
        box([2.0, 8.5, 4.5], [11.5, 13.0, 11.5], "#face"),
        box([12.0, 8.5, 5.5], [14.5, 11.0, 9.5], "#body"),
        box([3.0, 13.0, 5.5], [3.8, 16.0, 6.3], "#body"),
    ]
    prop_model("l8_radio_desk", {"body": "l8_radio_desk_body", "face": "l8_radio_desk_face"}, elems, "l8_radio_desk_body")
    facing_states("l8_radio_desk")
    block_item("l8_radio_desk")
    self_drop("l8_radio_desk")


def build_map_table():
    g_wood = l7.photo("Wood049", 8481)
    wood = l7.tint((116, 86, 56), (78, 56, 36), pfbm(S, 8482, 3) * 0.55) * (1.0 + g_wood[..., None] * 0.25)
    save_tex64("l8_map_table_wood", wood, 0.5 + g_wood * 0.12, 0.22, 0.04, 0.3)

    g_paper = l7.photo("Paper001", 8483)
    paper = l7.tint((188, 184, 168), (154, 150, 136), pfbm(S, 8484, 3) * 0.5) * (1.0 + g_paper[..., None] * 0.18)
    # Blueprint grid & contour rings
    grid = (X % 16 == 0) | (Y % 16 == 0)
    r = np.hypot(X - 64, Y - 64)
    rings = (np.abs(r - 22) < 1.4) | (np.abs(r - 40) < 1.4) | (np.abs(r - 54) < 1.2)
    route = (np.abs((Y - 64) - 18 * np.sin(X * 0.08)) < 1.8)
    paper = np.where(grid[..., None], paper * 0.86, paper)
    paper = np.where(rings[..., None], np.array((56, 98, 128), np.float32), paper)
    paper = np.where(route[..., None], np.array((176, 52, 42), np.float32), paper)
    save_tex64("l8_map_table_sheet", paper, 0.5 + g_paper * 0.08, 0.15, 0.04, 0.4)

    # p0 (west half x=1..16), p1 (east half x=0..15)
    p0_elems = [
        box([1.5, 0.0, 1.5], [3.5, 11.5, 3.5], "#wood"),
        box([1.5, 0.0, 12.5], [3.5, 11.5, 14.5], "#wood"),
        box([1.0, 11.5, 1.0], [16.0, 13.5, 15.0], "#wood"),
        box([2.0, 13.5, 2.0], [16.0, 14.0, 14.0], "#sheet"),
        box([5.0, 14.0, 5.0], [6.2, 15.0, 6.2], "#wood"),
    ]
    p1_elems = [
        box([12.5, 0.0, 1.5], [14.5, 11.5, 3.5], "#wood"),
        box([12.5, 0.0, 12.5], [14.5, 11.5, 14.5], "#wood"),
        box([0.0, 11.5, 1.0], [15.0, 13.5, 15.0], "#wood"),
        box([0.0, 13.5, 2.0], [14.0, 14.0, 14.0], "#sheet"),
        box([9.5, 14.0, 7.5], [11.0, 15.0, 9.0], "#wood"),
    ]
    prop_model("l8_map_table_p0", {"wood": "l8_map_table_wood", "sheet": "l8_map_table_sheet"}, p0_elems, "l8_map_table_wood")
    prop_model("l8_map_table_p1", {"wood": "l8_map_table_wood", "sheet": "l8_map_table_sheet"}, p1_elems, "l8_map_table_wood")
    big_prop_states("l8_map_table", 2)
    block_item("l8_map_table", tex("l8_map_table_p0"))
    self_drop("l8_map_table")


def build_lab_bench():
    g = l7.photo("Metal032", 8491)
    steel = l7.tint((138, 144, 148), (94, 98, 102), pfbm(S, 8492, 3) * 0.5) * (1.0 + g[..., None] * 0.18)
    save_tex64("l8_lab_bench_steel", steel, 0.5 + g * 0.1, 0.55, 0.80, 0.05)

    flask = np.broadcast_to(np.array((74, 212, 188), np.float32), (S, S, 3)).copy()
    flask += pfbm(S, 8493, 2)[..., None] * 24.0
    save_tex64("l8_lab_bench_sample", flask, 0.6, 0.85, 0.12, 0.0, em=0.78)

    p0_elems = [
        box([1.5, 0.0, 1.5], [3.5, 10.5, 3.5], "#steel"),
        box([1.5, 0.0, 12.5], [3.5, 10.5, 14.5], "#steel"),
        box([1.0, 10.5, 1.0], [16.0, 12.0, 15.0], "#steel"),
        box([3.0, 12.0, 4.0], [12.0, 13.2, 7.0], "#steel"),
        box([4.0, 13.2, 4.8], [5.5, 16.0, 6.3], "#sample"),
        box([7.0, 13.2, 4.8], [8.5, 15.8, 6.3], "#sample"),
        box([10.0, 13.2, 4.8], [11.5, 15.5, 6.3], "#sample"),
    ]
    p1_elems = [
        box([12.5, 0.0, 1.5], [14.5, 10.5, 3.5], "#steel"),
        box([12.5, 0.0, 12.5], [14.5, 10.5, 14.5], "#steel"),
        box([0.0, 10.5, 1.0], [15.0, 12.0, 15.0], "#steel"),
        box([3.0, 12.0, 3.5], [8.0, 15.8, 8.5], "#sample"),
        box([9.5, 12.0, 8.0], [13.5, 13.2, 12.0], "#steel"),
    ]
    prop_model("l8_lab_bench_p0", {"steel": "l8_lab_bench_steel", "sample": "l8_lab_bench_sample"}, p0_elems, "l8_lab_bench_steel")
    prop_model("l8_lab_bench_p1", {"steel": "l8_lab_bench_steel", "sample": "l8_lab_bench_sample"}, p1_elems, "l8_lab_bench_steel")
    big_prop_states("l8_lab_bench", 2)
    block_item("l8_lab_bench", tex("l8_lab_bench_p0"))
    self_drop("l8_lab_bench")


def build_soup_cauldron():
    g = l7.photo("Metal049A", 8501)
    iron = l7.tint((54, 54, 58), (32, 32, 36), pfbm(S, 8502, 3) * 0.5) * (1.0 + g[..., None] * 0.2)
    save_tex64("l8_soup_cauldron_iron", iron, 0.45 + g * 0.12, 0.35, 0.72, 0.1)

    soup_n = pfbm(S, 8503, 3, grids=(8, 16, 32))
    soup = l7.tint((214, 124, 38), (156, 68, 22), soup_n)
    veg = pfbm(S, 8504, 2, grids=(32, 64)) > 0.72
    soup = np.where(veg[..., None], np.array((86, 122, 48), np.float32), soup)
    save_tex64("l8_soup_cauldron_soup", soup, 0.5, 0.75, 0.06, 0.0, em=0.45)

    ember = l7.tint((238, 108, 28), (58, 28, 18), pfbm(S, 8505, 3))
    save_tex64("l8_soup_cauldron_ember", ember, 0.45, 0.15, 0.04, 0.2, em=0.88)

    elems = [
        box([3.0, 0.0, 3.0], [13.0, 2.5, 13.0], "#ember"),
        box([2.0, 0.0, 2.0], [3.5, 11.5, 3.5], "#iron"),
        box([12.5, 0.0, 2.0], [14.0, 11.5, 3.5], "#iron"),
        box([2.0, 0.0, 12.5], [3.5, 11.5, 14.0], "#iron"),
        box([12.5, 0.0, 12.5], [14.0, 11.5, 14.0], "#iron"),
        box([2.5, 4.0, 2.5], [13.5, 13.0, 13.5], "#iron"),
        box([2.0, 12.5, 2.0], [14.0, 14.0, 14.0], "#iron"),
        box([3.5, 12.6, 3.5], [12.5, 13.5, 12.5], "#soup"),
        box([9.5, 13.2, 7.0], [10.8, 15.8, 8.3], "#iron"),
    ]
    prop_model("l8_soup_cauldron", {
        "iron": "l8_soup_cauldron_iron",
        "soup": "l8_soup_cauldron_soup",
        "ember": "l8_soup_cauldron_ember",
    }, elems, "l8_soup_cauldron_iron")
    facing_states("l8_soup_cauldron")
    block_item("l8_soup_cauldron")
    self_drop("l8_soup_cauldron")


def build_hot_bath_tub():
    g = l7.photo("Wood066", 8511)
    stave = (X % 16 < 2)
    hoop = (Y >= 36) & (Y <= 48)
    wood = l7.tint((142, 92, 52), (96, 58, 32), pfbm(S, 8512, 3) * 0.55) * (1.0 + g[..., None] * 0.25)
    wood = np.where(stave[..., None], wood * 0.65, wood)
    wood = np.where(hoop[..., None], np.array((52, 54, 58), np.float32), wood)
    save_tex64("l8_hot_bath_tub_wood", wood, 0.5 + g * 0.12 - np.where(stave, 0.15, 0.0), 0.28, np.where(hoop, 0.72, 0.04), 0.35)

    wn = pfbm(S, 8513, 3, grids=(8, 16, 32))
    water = l7.tint((98, 168, 184), (68, 134, 152), wn)
    save_tex64("l8_hot_bath_tub_water", water, 0.5 + wn * 0.06, 0.88, 0.04, 0.0, em=0.12)

    p0_elems = [
        box([1.0, 0.0, 1.0], [16.0, 3.0, 15.0], "#wood"),
        box([1.0, 3.0, 1.0], [3.0, 14.0, 15.0], "#wood"),
        box([3.0, 3.0, 1.0], [16.0, 14.0, 3.0], "#wood"),
        box([3.0, 3.0, 13.0], [16.0, 14.0, 15.0], "#wood"),
        box([3.0, 10.5, 3.0], [16.0, 11.8, 13.0], "#water"),
    ]
    p1_elems = [
        box([0.0, 0.0, 1.0], [15.0, 3.0, 15.0], "#wood"),
        box([13.0, 3.0, 1.0], [15.0, 14.0, 15.0], "#wood"),
        box([0.0, 3.0, 1.0], [13.0, 14.0, 3.0], "#wood"),
        box([0.0, 3.0, 13.0], [13.0, 14.0, 15.0], "#wood"),
        box([0.0, 10.5, 3.0], [13.0, 11.8, 13.0], "#water"),
    ]
    prop_model("l8_hot_bath_tub_p0", {"wood": "l8_hot_bath_tub_wood", "water": "l8_hot_bath_tub_water"}, p0_elems, "l8_hot_bath_tub_wood")
    prop_model("l8_hot_bath_tub_p1", {"wood": "l8_hot_bath_tub_wood", "water": "l8_hot_bath_tub_water"}, p1_elems, "l8_hot_bath_tub_wood")
    big_prop_states("l8_hot_bath_tub", 2)
    block_item("l8_hot_bath_tub", tex("l8_hot_bath_tub_p0"))
    self_drop("l8_hot_bath_tub")


def build_gear_rack():
    g = l7.photo("Metal032", 8521)
    steel = l7.tint((74, 78, 82), (48, 52, 56), pfbm(S, 8522, 3) * 0.5) * (1.0 + g[..., None] * 0.2)
    save_tex64("l8_gear_rack_steel", steel, 0.5 + g * 0.1, 0.4, 0.72, 0.1)

    rope = l7.tint((188, 162, 106), (138, 114, 68), (Y % 8) / 8.0)
    save_tex64("l8_gear_rack_rope", rope, 0.55, 0.15, 0.04, 0.6)

    helm = l7.tint((226, 174, 42), (186, 132, 24), pfbm(S, 8523, 2) * 0.4)
    save_tex64("l8_gear_rack_helmet", helm, 0.6, 0.65, 0.06, 0.05)

    elems = [
        box([2.0, 0.0, 4.0], [3.5, 16.0, 5.5], "#steel"),
        box([12.5, 0.0, 4.0], [14.0, 16.0, 5.5], "#steel"),
        box([2.0, 0.0, 10.5], [3.5, 16.0, 12.0], "#steel"),
        box([12.5, 0.0, 10.5], [14.0, 16.0, 12.0], "#steel"),
        box([2.0, 14.5, 4.0], [14.0, 16.0, 12.0], "#steel"),
        box([2.5, 5.5, 4.5], [13.5, 6.8, 11.5], "#steel"),
        box([3.8, 6.8, 5.5], [8.5, 10.2, 10.2], "#rope"),
        box([9.5, 6.8, 6.0], [13.0, 9.8, 9.8], "#helmet"),
        box([6.5, 9.5, 7.2], [7.8, 14.5, 8.5], "#rope"),
    ]
    prop_model("l8_gear_rack", {
        "steel": "l8_gear_rack_steel",
        "rope": "l8_gear_rack_rope",
        "helmet": "l8_gear_rack_helmet",
    }, elems, "l8_gear_rack_steel")
    facing_states("l8_gear_rack")
    block_item("l8_gear_rack")
    self_drop("l8_gear_rack")


def build_founder_frame():
    g_wood = l7.photo("Wood066", 8531)
    wood = l7.tint((78, 52, 34), (52, 34, 22), pfbm(S, 8532, 3) * 0.5) * (1.0 + g_wood[..., None] * 0.2)
    save_tex64("l8_founder_frame_wood", wood, 0.55, 0.3, 0.04, 0.2)

    g_paper = l7.photo("Paper001", 8533)
    sepia = l7.tint((178, 152, 118), (118, 92, 66), pfbm(S, 8534, 3) * 0.5) * (1.0 + g_paper[..., None] * 0.2)
    # Victorian caver silhouette (hat, coat shoulders, nameplate)
    head = ((X - 64) ** 2 + (Y - 48) ** 2 <= 16 ** 2)
    brim = (Y >= 32) & (Y <= 37) & (X >= 40) & (X <= 88)
    crown = (Y >= 18) & (Y <= 32) & (X >= 50) & (X <= 78)
    coat = (Y >= 64) & (Y <= 108) & (np.abs(X - 64) <= 28 + (Y - 64) * 0.25)
    plate = (Y >= 112) & (Y <= 122) & (X >= 36) & (X <= 92)
    sil = head | brim | crown | coat
    sepia = np.where(sil[..., None], np.array((56, 42, 30), np.float32), sepia)
    sepia = np.where(plate[..., None], np.array((162, 134, 72), np.float32), sepia)
    save_tex64("l8_founder_frame_photo", sepia, 0.45, 0.2, 0.04, 0.35)

    elems = [
        box([2.0, 2.0, 14.5], [14.0, 14.0, 15.6], "#wood"),
        box([3.2, 3.2, 14.2], [12.8, 12.8, 14.6], "#photo"),
    ]
    prop_model("l8_founder_frame", {"wood": "l8_founder_frame_wood", "photo": "l8_founder_frame_photo"}, elems, "l8_founder_frame_wood")
    facing_states("l8_founder_frame")
    block_item("l8_founder_frame")
    self_drop("l8_founder_frame")


def build_field_desk():
    g_wood = l7.photo("Wood049", 8541)
    desk_wood = l7.tint((102, 78, 54), (68, 52, 36), pfbm(S, 8542, 3) * 0.5) * (1.0 + g_wood[..., None] * 0.22)
    save_tex64("l8_field_desk_wood", desk_wood, 0.5 + g_wood * 0.1, 0.22, 0.04, 0.3)

    g_metal = l7.photo("Metal032", 8543)
    steel = l7.tint((74, 80, 76), (48, 52, 50), pfbm(S, 8544, 3) * 0.5) * (1.0 + g_metal[..., None] * 0.18)
    save_tex64("l8_field_desk_steel", steel, 0.5 + g_metal * 0.1, 0.4, 0.72, 0.08)

    cloth_or = l7.tint((222, 112, 36), (174, 82, 24), pfbm(S, 8545, 2) * 0.4)
    save_tex64("l8_field_desk_cloth", cloth_or, 0.5, 0.15, 0.04, 0.6)

    kit = np.broadcast_to(np.array((218, 222, 216), np.float32), (S, S, 3)).copy()
    cross = ((np.abs(X - 64) < 10) & (np.abs(Y - 64) < 28)) | ((np.abs(Y - 64) < 10) & (np.abs(X - 64) < 28))
    kit = np.where(cross[..., None], np.array((186, 44, 38), np.float32), kit)
    save_tex64("l8_field_desk_medkit", kit, 0.55, 0.35, 0.06, 0.1)

    # variant 0: tactical reception / leader desk
    prop_model("l8_field_desk_0", {"wood": "l8_field_desk_wood", "steel": "l8_field_desk_steel", "cloth": "l8_map_table_sheet"}, [
        box([0.5, 0.0, 1.5], [2.5, 13.0, 14.5], "#steel"),
        box([13.5, 0.0, 1.5], [15.5, 13.0, 14.5], "#steel"),
        box([2.5, 2.0, 11.5], [13.5, 13.0, 14.0], "#steel"),
        box([0.0, 13.0, 1.0], [16.0, 15.0, 15.0], "#wood"),
        box([3.0, 15.0, 4.0], [11.0, 15.5, 11.0], "#cloth"),
    ], "l8_field_desk_wood")
    # variant 1: tailor sewing workbench + orange waterproof cloth roll
    prop_model("l8_field_desk_1", {"wood": "l8_field_desk_wood", "steel": "l8_field_desk_steel", "cloth": "l8_field_desk_cloth"}, [
        box([0.5, 0.0, 1.5], [2.5, 12.0, 14.5], "#wood"),
        box([13.5, 0.0, 1.5], [15.5, 12.0, 14.5], "#wood"),
        box([0.0, 12.0, 1.0], [16.0, 13.8, 15.0], "#wood"),
        box([2.5, 13.8, 4.5], [9.5, 15.0, 10.5], "#steel"),
        box([3.0, 15.0, 5.5], [9.0, 16.0, 8.5], "#steel"),
        box([10.8, 13.8, 2.5], [15.0, 16.0, 13.5], "#cloth"),
    ], "l8_field_desk_wood")
    # variant 2: medical supply rack
    prop_model("l8_field_desk_2", {"steel": "l8_field_desk_steel", "med": "l8_field_desk_medkit"}, [
        box([1.0, 0.0, 1.0], [2.5, 16.0, 2.5], "#steel"),
        box([13.5, 0.0, 1.0], [15.0, 16.0, 2.5], "#steel"),
        box([1.0, 0.0, 13.5], [2.5, 16.0, 15.0], "#steel"),
        box([13.5, 0.0, 13.5], [15.0, 16.0, 15.0], "#steel"),
        box([1.0, 1.0, 1.0], [15.0, 2.2, 15.0], "#steel"),
        box([1.0, 7.5, 1.0], [15.0, 8.7, 15.0], "#steel"),
        box([1.0, 14.5, 1.0], [15.0, 16.0, 15.0], "#steel"),
        box([3.5, 2.2, 3.5], [12.5, 7.0, 12.5], "#med"),
        box([3.5, 8.7, 3.5], [11.5, 13.5, 11.5], "#med"),
    ], "l8_field_desk_steel")

    variants = {}
    for var in (0, 1, 2):
        for facing, rot in FACING_Y.items():
            v = {"model": tex(f"l8_field_desk_{var}")}
            if rot:
                v["y"] = rot
            variants[f"facing={facing},variant={var}"] = v
    dump(STATES / "l8_field_desk.json", {"variants": variants})
    block_item("l8_field_desk", tex("l8_field_desk_0"))
    self_drop("l8_field_desk")


# ------------------------------------------------------------------ 64px items + caving suit armor

def paint_item_64(name, fn):
    ITEM_TEX.mkdir(parents=True, exist_ok=True)
    img = fn()
    assert img.shape == (64, 64, 4)
    Image.fromarray(img, mode="RGBA").save(ITEM_TEX / f"{name}.png")
    dump(ITEM_MODELS / f"{name}.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": f"noclip_backrooms:item/{name}"},
    })
    dump(ITEMS / f"{name}.json", {
        "model": {"type": "minecraft:model", "model": f"noclip_backrooms:item/{name}"},
    })


def item_caving_suit():
    yy, xx = np.mgrid[0:64, 0:64]
    img = np.zeros((64, 64, 4), np.uint8)
    torso = (xx >= 18) & (xx <= 45) & (yy >= 12) & (yy <= 54)
    sleeves = ((xx >= 6) & (xx <= 19) & (yy >= 14) & (yy <= 38)) | ((xx >= 44) & (xx <= 57) & (yy >= 14) & (yy <= 38))
    neck = (xx >= 25) & (xx <= 38) & (yy >= 10) & (yy <= 18)
    body = (torso | sleeves) & (~neck)
    img[body] = (218, 112, 34, 255)
    # Shading & collar
    collar = (xx >= 23) & (xx <= 40) & (yy >= 10) & (yy <= 19) & (~neck)
    img[collar] = (144, 68, 22, 255)
    zipper = (xx >= 31) & (xx <= 32) & (yy >= 18) & (yy <= 54) & body
    img[zipper] = (56, 58, 62, 255)
    # High-vis reflective silver & neon yellow chest/sleeve stripes
    chest_stripe = torso & ((yy >= 28) & (yy <= 32) | (yy >= 42) & (yy <= 45))
    sleeve_stripe = sleeves & (yy >= 27) & (yy <= 30)
    img[chest_stripe | sleeve_stripe] = (232, 236, 234, 255)
    img[(torso & ((yy == 27) | (yy == 33)))] = (204, 224, 88, 255)
    # Outline
    pad = np.pad(body, 1)
    edge = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & (~body)
    img[edge] = (46, 26, 14, 255)
    return img


def item_hot_soup():
    yy, xx = np.mgrid[0:64, 0:64]
    img = np.zeros((64, 64, 4), np.uint8)
    bowl = (((xx - 32) / 22.0) ** 2 + ((yy - 36) / 14.0) ** 2 <= 1.0) & (yy >= 30)
    rim = (((xx - 32) / 22.0) ** 2 + ((yy - 30) / 8.0) ** 2 <= 1.0)
    soup = (((xx - 32) / 18.5) ** 2 + ((yy - 30) / 6.2) ** 2 <= 1.0)
    img[bowl] = (64, 68, 72, 255)
    img[rim] = (92, 96, 100, 255)
    img[soup] = (218, 126, 38, 255)
    chunk = soup & (((xx - 26) ** 2 + (yy - 29) ** 2 <= 9) | ((xx - 38) ** 2 + (yy - 31) ** 2 <= 9))
    herb = soup & ((xx - 33) ** 2 + (yy - 28) ** 2 <= 4)
    img[chunk] = (158, 72, 26, 255)
    img[herb] = (98, 148, 56, 255)
    # Wooden spoon handle
    spoon = (yy >= 12) & (yy <= 30) & (np.abs((xx - 40) - (30 - yy) * 0.45) <= 2.2)
    img[spoon] = (156, 114, 68, 255)
    # Steam wisps
    for sx in (24, 32, 41):
        steam = (yy >= 8) & (yy <= 21) & (np.abs(xx - (sx + 2 * np.sin(yy * 0.45))) <= 1.3)
        img[steam] = (232, 236, 238, 165)
    return img


def item_kazoo():
    yy, xx = np.mgrid[0:64, 0:64]
    img = np.zeros((64, 64, 4), np.uint8)
    # Diagonal brushed-brass kazoo body
    u = (xx - 32) * 0.707 + (yy - 32) * 0.707
    v = -(xx - 32) * 0.707 + (yy - 32) * 0.707
    width = np.where(u > 6, 4.5 - (u - 6) * 0.12, 5.5)
    body = (u >= -20) & (u <= 22) & (np.abs(v) <= np.maximum(2.5, width))
    turret = ((u + 6) ** 2 + (v + 5.5) ** 2 <= 5.5 ** 2)
    img[body | turret] = (204, 162, 62, 255)
    highlight = (body | turret) & (v < -1.5)
    img[highlight] = (236, 202, 108, 255)
    ring = ((u + 6) ** 2 + (v + 5.5) ** 2 <= 3.0 ** 2)
    img[ring] = (72, 52, 24, 255)
    pad = np.pad(body | turret, 1)
    edge = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & (~(body | turret))
    img[edge] = (64, 46, 16, 255)
    return img


def item_pocket_heater():
    yy, xx = np.mgrid[0:64, 0:64]
    img = np.zeros((64, 64, 4), np.uint8)
    case = (((xx - 32) / 14.0) ** 2 + ((yy - 34) / 20.0) ** 2 <= 1.0) | ((xx >= 20) & (xx <= 44) & (yy >= 24) & (yy <= 48))
    cap = case & (yy <= 27)
    body = case & (yy > 27)
    img[body] = (182, 134, 62, 255)
    img[cap] = (146, 150, 156, 255)
    # Warm glowing catalytic vent slots
    vents = cap & (yy >= 18) & (yy <= 25) & (xx >= 24) & (xx <= 40) & (xx % 4 < 2)
    img[vents] = (255, 148, 42, 255)
    rim = case & (yy >= 26) & (yy <= 28)
    img[rim] = (62, 58, 54, 255)
    pad = np.pad(case, 1)
    edge = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & (~case)
    img[edge] = (44, 34, 22, 255)
    return img


def build_caving_suit_armor():
    # 64x32 humanoid armor sheet (torso + arms UV boxes in MC humanoid armor layout)
    sheet = np.zeros((32, 64, 4), np.uint8)
    # Torso region (16..40, 16..32) and arms (40..56, 16..32)
    sheet[16:32, 16:56] = (214, 108, 32, 255)
    # Clear unused top-corner UV squares inside torso & arms headers
    sheet[16:20, 16:20] = (0, 0, 0, 0)
    sheet[16:20, 36:40] = (0, 0, 0, 0)
    sheet[16:20, 40:44] = (0, 0, 0, 0)
    sheet[16:20, 52:56] = (0, 0, 0, 0)
    # Reflective silver & yellow-green chest/back/sleeve safety stripes
    sheet[23:25, 16:40] = (232, 236, 234, 255)
    sheet[25:26, 16:40] = (201, 224, 90, 255)
    sheet[28:30, 16:40] = (232, 236, 234, 255)
    sheet[24:26, 40:56] = (232, 236, 234, 255)
    # Dark harness straps & front zipper
    sheet[20:32, 23:25] = (62, 58, 54, 255)
    sheet[20:32, 20:21] = (146, 70, 22, 255)
    sheet[20:32, 27:28] = (146, 70, 22, 255)
    for sub in ("humanoid", "humanoid_leggings"):
        out = ARMOR_TEX / sub / "l8_caving_suit.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(sheet, mode="RGBA").save(out)
    dump(EQUIP / "l8_caving_suit.json", {
        "layers": {
            "humanoid": [{"texture": "noclip_backrooms:l8_caving_suit"}],
            "humanoid_leggings": [{"texture": "noclip_backrooms:l8_caving_suit"}],
        }
    })


def main():
    build_surfaces_and_tents()
    build_tent_frame()
    build_work_lamp()
    build_welcome_sign()
    build_radio_desk()
    build_map_table()
    build_lab_bench()
    build_soup_cauldron()
    build_hot_bath_tub()
    build_gear_rack()
    build_founder_frame()
    build_field_desk()
    paint_item_64("l8_caving_suit", item_caving_suit)
    paint_item_64("l8_hot_soup", item_hot_soup)
    paint_item_64("l8_kazoo", item_kazoo)
    paint_item_64("l8_pocket_heater", item_pocket_heater)
    build_caving_suit_armor()
    print("wrote Level 8 Phase 1 assets (17 blocks + 4 items + caving suit equipment)")


if __name__ == "__main__":
    main()
