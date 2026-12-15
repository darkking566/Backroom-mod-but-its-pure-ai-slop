"""Level 9 Phase 1 assets (前排郊區住宅升級 ＋ 庭院與街景小物去原版化).

Standalone rerunnable generator (does NOT touch make_level9_assets.py):
- 2 new 128px seamless siding variants: l9_siding_slate_gray, l9_siding_pale_sage (+_v1, _3 + labPBR)
- 14 64px realistic suburban bath/kitchen, collection, yard & street props (multi-element models [0..16])

Run from repo root:
  ~/miniconda3/python tools/make_level9_upgrade_p1.py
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
MODELS = ASSETS / "models/block/level9"
STATES = ASSETS / "blockstates"
ITEMS = ASSETS / "items"
LOOT = ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"

l7.TEX_BASE = ASSETS / "textures/block/level9"
l7.TEX_REAL = l7.REAL / "textures/block/level9"

S = l7.S
X, Y = l7.X, l7.Y
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def tex(name):
    return f"noclip_backrooms:block/level9/{name}"


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def save_tex64(name, rgb, hh, sm, f0, por, em=0.0):
    l7.save_pbr(name, np.clip(rgb, 0, 255), hh, sm, f0, por, em)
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


def item(name, model=None):
    dump(ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": model or tex(name)}})


def box(lo, hi, texture="#all", faces=("north", "south", "east", "west", "up", "down"), rot=None):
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
    e = {"from": lo, "to": hi, "faces": f}
    if rot is not None:
        e["rotation"] = rot
    return e


def box_full(lo, hi, texture="#all", rot=None):
    f = {side: {"uv": [0, 0, 16, 16], "texture": texture}
         for side in ("north", "south", "east", "west", "up", "down")}
    e = {"from": lo, "to": hi, "faces": f}
    if rot is not None:
        e["rotation"] = rot
    return e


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


# ------------------------------------------------------------------ 128px siding variants

def make_siding(seed, hi_rgb, lo_rgb, dirt=None, peel=False):
    g = l7.photo("Wood049", seed)
    grain = np.sin(X * l7.TAU / S * 2 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5
    yy = (Y + 8) % S
    row = (yy // 16).astype(int)
    rng = np.random.default_rng(seed)
    plank_var = rng.uniform(-0.04, 0.04, 8).astype(np.float32)[row]
    yin = yy % 16
    lap = yin >= 14
    rgb = l7.tint(hi_rgb, lo_rgb, grain * 0.28) * (1.0 + g[..., None] * 0.12 + plank_var[..., None])
    peel_mask = (np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - 0.72) * 6.0, 0, 1)
                 if peel else np.zeros((S, S), np.float32))
    if peel:
        wood = l7.tint((100, 94, 86), (72, 66, 58), grain)
        rgb = rgb + (wood - rgb) * peel_mask[..., None]
    rgb = np.where(lap[..., None], rgb * 0.58, rgb * (0.93 + yin[..., None] / 16 * 0.09))
    hh = np.where(lap, 0.2, 0.45 + yin / 16 * 0.4) - peel_mask * 0.08 + g * 0.08
    if dirt is not None:
        rgb = rgb + (np.array((72, 76, 74), np.float32) - rgb) * (dirt[..., None] * 0.65)
    return rgb, hh, 0.28 - peel_mask * 0.08, 0.04, 0.25


def cube_variants(name, variants):
    fields = l7.share([f for _, f in variants])
    names = []
    for (suffix, _), f in zip(variants, fields):
        n = name + suffix
        l7.save_pbr(n, np.clip(f[0], 0, 255), *f[1:])
        dump(MODELS / f"{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": tex(n)}})
        names.append(n)
    dump(STATES / f"{name}.json", {"variants": {"": [
        {"model": tex(m), "weight": 6 if i == 0 else 2} for i, m in enumerate(names)
    ]}})
    item(name)
    self_drop(name)


def build_sidings():
    # Slate gray (#5C6366) & pale blue-sage (#667370) weathered sidings
    for name, seed, hi, lo in (
        ("l9_siding_slate_gray", 1301, (98, 105, 108), (82, 88, 92)),
        ("l9_siding_pale_sage", 1321, (108, 122, 118), (90, 102, 100)),
    ):
        cube_variants(name, [
            ("", make_siding(seed, hi, lo)),
            ("_v1", make_siding(seed + 1000, hi, lo)),
            ("_3", make_siding(seed + 2000, hi, lo, l7.streaks(seed + 5), peel=True)),
        ])


# ------------------------------------------------------------------ 64px shared textures for props

def tex_porcelain(seed):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    grime = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.65) * 4.5, 0, 1)
    rgb = l7.tint((214, 214, 206), (186, 186, 178), n * 0.6) * (1.0 + g[..., None] * 0.1)
    rgb = rgb + (np.array((118, 114, 96), np.float32) - rgb) * (grime[..., None] * 0.45)
    return rgb, 0.5 + g * 0.08 - grime * 0.1, 0.72 - grime * 0.35, 0.04, 0.05


def tex_chrome(seed):
    g = l7.photo("Metal049A", seed)
    n = pfbm(S, seed + 1, 3, grids=(8, 16, 32))
    rgb = l7.tint((178, 182, 184), (118, 122, 126), n) * (1.0 + g[..., None] * 0.25)
    return rgb, 0.5 + g * 0.15, 0.68 - n * 0.15, 225 / 255, 0.0


def tex_mirror(seed):
    g = l7.photo("Concrete019", seed)
    edge = np.maximum(np.abs(X / S - 0.5), np.abs(Y / S - 0.5)) * 2.0
    tarnish = np.clip((edge - 0.72) * 3.2 + (pfbm(S, seed + 2, 4) - 0.58) * 1.4, 0, 1)
    rgb = l7.tint((132, 146, 148), (64, 70, 68), tarnish) * (1.0 + g[..., None] * 0.08)
    frame = (X < 10) | (X >= S - 10) | (Y < 10) | (Y >= S - 10)
    wood = np.array((76, 62, 48), np.float32) * (1.0 + g[..., None] * 0.25)
    rgb = np.where(frame[..., None], wood, rgb)
    sm = np.where(frame, 0.25, 0.94 - tarnish * 0.45)
    f0 = np.where(frame, 0.04, 210 / 255)
    return rgb, np.where(frame, 0.6, 0.45), sm, f0, 0.0


def tex_cabinet_wood(seed):
    g = l7.photo("Wood049", seed)
    grain = np.sin(Y * l7.TAU / S * 3 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    rgb = l7.tint((102, 76, 54), (72, 52, 36), grain) * (1.0 + g[..., None] * 0.3)
    border = (X < 10) | (X >= S - 10) | (Y < 10) | (Y >= S - 10) | (np.abs(Y - 56) < 3)
    rgb = np.where(border[..., None], rgb * 0.68, rgb)
    knob = (np.hypot(X - 64, Y - 28) < 5) | (np.hypot(X - 36, Y - 82) < 5)
    rgb = np.where(knob[..., None], np.array((168, 168, 160), np.float32), rgb)
    return rgb, np.where(border, 0.35, 0.55 + g * 0.2), 0.28, 0.04, 0.35


def tex_formica(seed):
    g = l7.photo("Concrete019", seed)
    fleck = pfbm(S, seed + 3, 2, grids=(32, 64)) > 0.68
    rgb = np.full((S, S, 3), (188, 184, 170), np.float32) * (1.0 + g[..., None] * 0.15)
    rgb = np.where(fleck[..., None], rgb * 0.78, rgb)
    return rgb, 0.5 + g * 0.1, 0.55, 0.04, 0.05


def tex_stove_front(seed):
    g = l7.photo("PaintedMetal004", seed)
    rgb = np.full((S, S, 3), (168, 162, 146), np.float32) * (1.0 + g[..., None] * 0.18)
    panel = Y < 28
    rgb = np.where(panel[..., None], np.array((46, 46, 48), np.float32), rgb)
    knobs = (Y >= 10) & (Y <= 20) & (((X % 24) >= 8) & ((X % 24) <= 16))
    rgb = np.where(knobs[..., None], np.array((196, 196, 188), np.float32), rgb)
    window = (Y >= 40) & (Y <= 92) & (X >= 20) & (X < S - 20)
    rgb = np.where(window[..., None], np.array((24, 26, 28), np.float32), rgb)
    handle = (Y >= 32) & (Y <= 37) & (X >= 18) & (X < S - 18)
    rgb = np.where(handle[..., None], np.array((172, 174, 176), np.float32), rgb)
    return rgb, 0.5 + g * 0.2, np.where(window, 0.85, 0.45), np.where(handle, 0.85, 0.1), 0.0


def tex_stove_top(seed):
    g = l7.photo("Metal049A", seed)
    rgb = np.full((S, S, 3), (156, 152, 138), np.float32) * (1.0 + g[..., None] * 0.2)
    for cx, cy in ((34, 34), (94, 34), (34, 94), (94, 94)):
        r = np.hypot(X - cx, Y - cy)
        ring = (r < 20) & ((r > 15) | (np.abs(X - cx) < 2) | (np.abs(Y - cy) < 2))
        pit = r < 17
        rgb = np.where(pit[..., None], np.array((32, 32, 34), np.float32), rgb)
        rgb = np.where(ring[..., None], np.array((52, 50, 48), np.float32), rgb)
    return rgb, 0.55 + g * 0.2, 0.45, 0.4, 0.05


def tex_old_photo(seed):
    g = l7.photo("Concrete019", seed)
    frame = (X < 14) | (X >= S - 14) | (Y < 14) | (Y >= S - 14)
    paper = l7.tint((162, 154, 138), (94, 88, 78), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.2)
    # Blurred monochrome faceless standing figure silhouette in center
    head = np.hypot(X - 64, Y - 46) < 13
    torso = (np.abs(X - 64) < 22) & (Y >= 60) & (Y < 114)
    sil = head | torso
    photo_rgb = np.where(sil[..., None], paper * 0.26, paper)
    wood = l7.tint((68, 52, 38), (44, 34, 24), pfbm(S, seed + 2, 3)) * (1.0 + g[..., None] * 0.3)
    rgb = np.where(frame[..., None], wood, photo_rgb)
    return rgb, np.where(frame, 0.75, 0.45), np.where(frame, 0.25, 0.78), 0.04, 0.1


def tex_specimen_jar(seed):
    g = l7.photo("Concrete019", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    glass = l7.tint((98, 128, 102), (56, 82, 64), n) * (1.0 + g[..., None] * 0.12)
    # Faint pale eye orb floating inside amber-green formalin
    r = np.hypot(X - 64, Y - 64)
    orb = r < 22
    iris = (r >= 6) & (r < 11)
    pupil = r < 5
    glass = np.where(orb[..., None], np.array((192, 190, 174), np.float32), glass)
    glass = np.where(iris[..., None], np.array((82, 108, 92), np.float32), glass)
    glass = np.where(pupil[..., None], np.array((18, 22, 20), np.float32), glass)
    highlight = (X >= 22) & (X <= 30) & (Y >= 14) & (Y <= 112)
    glass = np.where(highlight[..., None], glass * 1.35, glass)
    return glass, np.full((S, S), 0.5, np.float32) + g * 0.1, 0.90, 0.05, 0.0, 0.14


def tex_stopped_clock(seed):
    g = l7.photo("Wood049", seed)
    r = np.hypot(X - 64, Y - 64)
    face = r < 46
    ticks = (r >= 37) & (r <= 42) & ((np.abs(X - 64) < 3) | (np.abs(Y - 64) < 3))
    hands = ((np.abs(X - 64) < 3) & (Y >= 24) & (Y <= 66))  # both hands stuck straight at 12:00
    bezel = l7.tint((76, 54, 38), (48, 34, 24), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.25)
    paper = l7.tint((204, 198, 176), (168, 160, 138), pfbm(S, seed + 2, 3))
    rgb = np.where(face[..., None], paper, bezel)
    rgb = np.where((ticks | hands)[..., None], np.array((24, 24, 24), np.float32), rgb)
    return rgb, np.where(face, 0.45, 0.72), np.where(face, 0.70, 0.25), 0.04, 0.1


def tex_painted_iron(seed, hi, lo, f0=0.45, rust_amt=0.4):
    g = l7.photo("PaintedMetal004", seed)
    n = pfbm(S, seed + 1, 4, grids=(4, 8, 16, 32))
    rust = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.66) * 4.0, 0, 1) * rust_amt
    rgb = l7.tint(hi, lo, n) * (1.0 + g[..., None] * 0.35)
    rgb = rgb + (np.array((98, 56, 36), np.float32) - rgb) * rust[..., None]
    return rgb, 0.5 + g * 0.35, 0.35 - rust * 0.2, f0, 0.1


def tex_lawn_statue(seed):
    g = l7.photo("Concrete034", seed)
    n = pfbm(S, seed + 1, 4)
    moss = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32)) - 0.58) * 3.5, 0, 1)
    rgb = l7.tint((138, 140, 134), (94, 96, 92), n) * (1.0 + g[..., None] * 0.35)
    rgb = rgb + (np.array((62, 74, 54), np.float32) - rgb) * (moss[..., None] * 0.65)
    return rgb, 0.5 + g * 0.45, 0.18, 0.04, 0.45


def tex_wrong_sign(seed):
    g = l7.photo("PaintedMetal004", seed)
    border = (X < 10) | (X >= S - 10) | (Y < 10) | (Y >= S - 10)
    bar = (np.abs(Y - 64) < 10) & (X >= 20) & (X < S - 20)
    rgb = l7.tint((152, 34, 34), (108, 24, 24), pfbm(S, seed + 1, 3)) * (1.0 + g[..., None] * 0.25)
    rgb = np.where((border | bar)[..., None], np.array((214, 212, 200), np.float32) * (0.9 + g[..., None] * 0.15), rgb)
    scratch = np.clip((pfbm(S, seed + 3, 4, grids=(8, 16, 32, 64)) - 0.68) * 5.0, 0, 1)
    rgb = rgb * (1.0 - scratch[..., None] * 0.45)
    return rgb, 0.5 + g * 0.25, 0.40, 0.2, 0.05


def build_props():
    save_tex64("l9_ceramic", *tex_porcelain(1401))
    save_tex64("l9_chrome_metal", *tex_chrome(1403))
    save_tex64("l9_mirror_glass", *tex_mirror(1405))
    save_tex64("l9_cabinet_wood", *tex_cabinet_wood(1407))
    save_tex64("l9_counter_top", *tex_formica(1409))
    save_tex64("l9_stove_front", *tex_stove_front(1411))
    save_tex64("l9_stove_top", *tex_stove_top(1413))
    save_tex64("l9_old_photo_frame", *tex_old_photo(1415))
    save_tex64("l9_specimen_jar", *tex_specimen_jar(1417))
    save_tex64("l9_stopped_clock", *tex_stopped_clock(1419))
    save_tex64("l9_mailbox_metal", *tex_painted_iron(1421, (82, 92, 96), (52, 60, 64)))
    save_tex64("l9_galvanized_metal", *tex_painted_iron(1423, (146, 152, 154), (102, 108, 110), f0=0.85, rust_amt=0.25))
    save_tex64("l9_grill_metal", *tex_painted_iron(1425, (38, 40, 42), (20, 22, 24), f0=0.65, rust_amt=0.2))
    save_tex64("l9_hydrant_red", *tex_painted_iron(1427, (146, 36, 32), (102, 24, 22)))
    save_tex64("l9_lawn_statue", *tex_lawn_statue(1429))
    save_tex64("l9_wrong_road_sign", *tex_wrong_sign(1431))

    # 1. l9_toilet (north facing: back tank against +z wall)
    prop_model("l9_toilet", {"c": "l9_ceramic", "m": "l9_chrome_metal"}, [
        box([5, 0, 5], [11, 5, 11], "#c"),            # pedestal
        box([3.5, 5, 2], [12.5, 8, 11], "#c"),         # bowl
        box([4, 8, 2.5], [12, 9, 10.5], "#c"),         # lid
        box([3, 7, 11], [13, 15, 15.5], "#c"),         # tank
        box([2.5, 15, 10.5], [13.5, 16, 16], "#c"),    # tank cap
        box([2.2, 12.5, 11.5], [3, 13.5, 13], "#m"),   # flush handle
    ], "l9_ceramic")
    facing_states("l9_toilet")
    item("l9_toilet")
    self_drop("l9_toilet")

    # 2. l9_bath_sink (1x1x2 BigPropBlock: p0 vanity+basin, p1 wall mirror cabinet)
    prop_model("l9_bath_sink_p0", {"w": "l9_cabinet_wood", "c": "l9_ceramic", "m": "l9_chrome_metal"}, [
        box([1.5, 0, 3], [14.5, 12, 16], "#w"),        # cabinet base
        box([1, 12, 2], [15, 14, 16], "#c"),           # porcelain top
        box([4, 14, 4.5], [12, 14.5, 12], "#c"),       # rim
        box([7, 14, 13], [9, 16, 15], "#m"),           # faucet stem
        box([7.3, 15.2, 10.5], [8.7, 16, 13], "#m"),   # spout
        box([4.5, 14, 13], [6, 15, 14.5], "#m"),       # hot knob
        box([10, 14, 13], [11.5, 15, 14.5], "#m"),     # cold knob
    ], "l9_ceramic")
    prop_model("l9_bath_sink_p1", {"mir": "l9_mirror_glass", "w": "l9_cabinet_wood"}, [
        box([2, 1, 13.5], [14, 14, 16], "#w"),
        box_full([2.5, 1.5, 13.3], [13.5, 13.5, 13.6], "#mir"),
    ], "l9_mirror_glass")
    big_prop_states("l9_bath_sink", 2)
    item("l9_bath_sink", tex("l9_bath_sink_p0"))
    self_drop("l9_bath_sink")

    # 3. l9_bathtub (2x1x1 BigPropBlock: p0 left drain/faucet half x=0..16, p1 right backrest half x=0..16)
    prop_model("l9_bathtub_p0", {"c": "l9_ceramic", "m": "l9_chrome_metal"}, [
        box([0, 0, 2], [16, 3, 14], "#c"),             # base
        box([0, 3, 2], [16, 11, 4], "#c"),             # front rim (z=2..4)
        box([0, 3, 12], [16, 11, 14], "#c"),           # back rim (z=12..14)
        box([0, 3, 4], [2.5, 11, 12], "#c"),           # left end wall (x=0..2.5)
        box([1.5, 11, 7], [4.5, 13, 9], "#m"),         # faucet & spout
        box([2, 11, 5], [3.5, 12.2, 6.2], "#m"),       # tap
        box([2, 11, 9.8], [3.5, 12.2, 11], "#m"),      # tap
    ], "l9_ceramic")
    prop_model("l9_bathtub_p1", {"c": "l9_ceramic"}, [
        box([0, 0, 2], [16, 3, 14], "#c"),
        box([0, 3, 2], [16, 11, 4], "#c"),
        box([0, 3, 12], [16, 11, 14], "#c"),
        box([13.5, 3, 4], [16, 12, 12], "#c"),         # sloped head end (x=13.5..16)
    ], "l9_ceramic")
    big_prop_states("l9_bathtub", 2)
    item("l9_bathtub", tex("l9_bathtub_p0"))
    self_drop("l9_bathtub")

    # 4. l9_kitchen_counter
    prop_model("l9_kitchen_counter", {"w": "l9_cabinet_wood", "t": "l9_counter_top", "m": "l9_chrome_metal"}, [
        box([0, 0, 1], [16, 14, 16], "#w"),
        box([0, 14, 0], [16, 16, 16], "#t"),
        box([0, 14, 14.5], [16, 16, 16], "#m"),        # metal backsplash lip
    ], "l9_cabinet_wood")
    facing_states("l9_kitchen_counter")
    item("l9_kitchen_counter")
    self_drop("l9_kitchen_counter")

    # 5. l9_stove_range
    prop_model("l9_stove_range", {"f": "l9_stove_front", "t": "l9_stove_top", "s": "l9_counter_top"}, [
        box([0.5, 0, 1], [15.5, 15, 16], "#s"),
        box_full([0.5, 0, 0.9], [15.5, 15, 1.2], "#f"),
        box_full([0.5, 14.8, 1], [15.5, 15.1, 16], "#t"),
        box([0.5, 15, 14], [15.5, 16, 16], "#f"),      # upper dial ridge
    ], "l9_stove_front")
    facing_states("l9_stove_range")
    item("l9_stove_range")
    self_drop("l9_stove_range")

    # 6. l9_old_photo_frame (wall-mounted thin frame against +z=16)
    prop_model("l9_old_photo_frame", {"f": "l9_old_photo_frame"}, [
        box_full([2, 2, 14.5], [14, 14, 16], "#f"),
    ])
    facing_states("l9_old_photo_frame")
    item("l9_old_photo_frame")
    self_drop("l9_old_photo_frame")

    # 7. l9_specimen_jar (formalin glass jar with metallic lid)
    prop_model("l9_specimen_jar", {"j": "l9_specimen_jar", "m": "l9_chrome_metal"}, [
        box_full([4, 0, 4], [12, 9.5, 12], "#j"),
        box([4.5, 9.5, 4.5], [11.5, 11.5, 11.5], "#m"),
    ], "l9_specimen_jar")
    facing_states("l9_specimen_jar")
    item("l9_specimen_jar")
    self_drop("l9_specimen_jar")

    # 8. l9_stopped_clock (wall-mounted round/square clock against +z=16)
    prop_model("l9_stopped_clock", {"c": "l9_stopped_clock"}, [
        box_full([3, 3, 14.2], [13, 13, 16], "#c"),
    ])
    facing_states("l9_stopped_clock")
    item("l9_stopped_clock")
    self_drop("l9_stopped_clock")

    # 9. l9_mailbox (wood post + arched metal mailbox + red flag)
    prop_model("l9_mailbox", {"w": "l9_porch_planks", "m": "l9_mailbox_metal", "r": "l9_hydrant_red"}, [
        box([6.8, 0, 6.8], [9.2, 11, 9.2], "#w"),       # wood post
        box([5, 11, 3], [11, 15.5, 13.5], "#m"),        # curved metal mailbox body
        box([5.5, 15.5, 3], [10.5, 16, 13.5], "#m"),    # arched crown
        box([11, 12.5, 6], [11.6, 15.8, 7.5], "#r"),    # raised red flag
    ], "l9_mailbox_metal")
    facing_states("l9_mailbox")
    item("l9_mailbox")
    self_drop("l9_mailbox")

    # 10. l9_porch_bucket (galvanized bucket sitting on porch floor)
    prop_model("l9_porch_bucket", {"g": "l9_galvanized_metal", "m": "l9_chrome_metal"}, [
        box([4.5, 0, 4.5], [11.5, 9, 11.5], "#g"),
        box([4, 9, 4], [12, 10, 12], "#g"),
        box([3.5, 9.5, 7.5], [4.2, 11.5, 8.5], "#m"),   # bail bracket left
        box([11.8, 9.5, 7.5], [12.5, 11.5, 8.5], "#m"), # bail bracket right
    ], "l9_galvanized_metal")
    facing_states("l9_porch_bucket")
    item("l9_porch_bucket")
    self_drop("l9_porch_bucket")

    # 11. l9_backyard_grill (kettle charcoal grill on legs + lid handle)
    prop_model("l9_backyard_grill", {"g": "l9_grill_metal", "m": "l9_chrome_metal"}, [
        box([3, 0, 3], [4.2, 7.5, 4.2], "#m"),
        box([11.8, 0, 3], [13, 7.5, 4.2], "#m"),
        box([7.4, 0, 11.8], [8.6, 7.5, 13], "#m"),      # tripod legs
        box([2.5, 7.5, 2.5], [13.5, 11.5, 13.5], "#g"), # kettle bowl
        box([2.2, 11.5, 2.2], [13.8, 14.2, 13.8], "#g"),# domed lid
        box([6.5, 14.2, 7.3], [9.5, 15.2, 8.7], "#m"),  # lid handle
    ], "l9_grill_metal")
    facing_states("l9_backyard_grill")
    item("l9_backyard_grill")
    self_drop("l9_backyard_grill")

    # 12. l9_fire_hydrant (classic dark red hydrant with side nozzles & pentagonal cap)
    prop_model("l9_fire_hydrant", {"r": "l9_hydrant_red", "m": "l9_chrome_metal"}, [
        box([4.5, 0, 4.5], [11.5, 2.5, 11.5], "#r"),    # base flange
        box([5, 2.5, 5], [11, 11.5, 11], "#r"),         # barrel
        box([4.5, 11.5, 4.5], [11.5, 13.5, 11.5], "#r"),# bonnet flange
        box([6.5, 13.5, 6.5], [9.5, 15, 9.5], "#m"),    # top nut
        box([3, 8, 6.5], [5, 10.5, 9.5], "#m"),         # left nozzle
        box([11, 8, 6.5], [13, 10.5, 9.5], "#m"),       # right nozzle
        box([6.5, 8, 3.2], [9.5, 10.8, 5], "#r"),       # front steamer cap
    ], "l9_hydrant_red")
    facing_states("l9_fire_hydrant")
    item("l9_fire_hydrant")
    self_drop("l9_fire_hydrant")

    # 13. l9_lawn_statue (weathered mossy garden plinth & blocky uncanny figure)
    prop_model("l9_lawn_statue", {"s": "l9_lawn_statue"}, [
        box([3.5, 0, 3.5], [12.5, 3, 12.5], "#s"),      # plinth base
        box([4.5, 3, 4.5], [11.5, 6, 11.5], "#s"),      # pedestal step
        box([5.5, 6, 5.5], [10.5, 12.5, 10.5], "#s"),   # draped body
        box([6, 12.5, 6], [10, 16, 10], "#s"),          # worn blank head
    ], "l9_lawn_statue")
    facing_states("l9_lawn_statue")
    item("l9_lawn_statue")
    self_drop("l9_lawn_statue")

    # 14. l9_wrong_road_sign (tilted crooked red traffic sign on galvanized post, strictly within [0..16])
    tilt = {"angle": -22.5, "axis": "z", "origin": [8, 10.5, 8]}
    prop_model("l9_wrong_road_sign", {"m": "l9_galvanized_metal", "s": "l9_wrong_road_sign"}, [
        box([7.3, 0, 7.3], [8.7, 13, 8.7], "#m"),
        box_full([4, 7, 7.5], [12, 14, 8.5], "#s", rot=tilt),
    ], "l9_wrong_road_sign")
    facing_states("l9_wrong_road_sign")
    item("l9_wrong_road_sign")
    self_drop("l9_wrong_road_sign")


def main():
    build_sidings()
    build_props()
    print("generated Phase 1 sidings (2x3) and props (14)")


if __name__ == "__main__":
    main()
