"""Level 7 entrance house shell (2026-12-08, user: make it look like a house, not two boxes).

Writes the 128px labPBR textures, models, blockstates and items of the shingled gable roof (l7_house_shingles and
its stair), the white board trim of the sill and gable ends, the window, the door and the subfloor seen from under
the floating house; then points the wet carpet models' underside at that subfloor (make_level7_b04_assets.UNDERSIDE).
Reuses the b04 helpers, so the look matches the rest of Level 7; grain only from cached ambientCG CC0 sets.

Run from repo root (rerunnable, deterministic, touches only the files named above):
  ~/miniconda3/python tools/make_level7_house_assets.py
Then: py -I tools/make_level_block_drops.py
"""
import json

import numpy as np
from PIL import Image

import make_level7_b04_assets as b
import make_level7_props as props
from make_level6_seamless import pfbm

S, X, Y = b.S, b.X, b.Y
NS = "noclip_backrooms:block/level7/"
LOOT = b.ROOT / "src/main/resources/data/noclip_backrooms/loot_table/blocks"
PAINT = (192, 187, 170)  # old white exterior paint, yellowed


def shingles(seed, dirt=None):
    """Asphalt three-tab shingles: 8 courses of 16 px, tabs 32 wide staggered by half a tab, each tab its own shade."""
    g = b.photo("Concrete019", seed)
    yy = (Y + 8) % S  # courses offset half a course, so the wrap falls mid-course (tiles like any other row)
    row = (yy // 16).astype(int)
    xx = (X + 8 + (row % 2) * 16) % S  # tab edges kept off the texture edge too
    col = (xx // 32).astype(int)
    rng = np.random.default_rng(seed)
    shade = rng.uniform(-0.12, 0.12, (8, 4)).astype(np.float32)[row, col % 4]
    yin = yy % 16
    gap = ((xx % 32) < 1.5) & (yin > 5)  # the slots between tabs
    lip = yin >= 14  # the shadowed bottom edge of each course
    algae = np.clip((pfbm(S, seed + 3, 4) - 0.55) * 3.0, 0, 1)
    rgb = b.tint((70, 74, 74), (52, 64, 50), algae) * (1.0 + shade[..., None] + g[..., None] * 0.35)
    rgb = np.where(gap[..., None], rgb * 0.35, np.where(lip[..., None], rgb * 0.62, rgb))
    h = np.where(gap, 0.1, np.where(lip, 0.35, 0.55 + yin / 16 * 0.3)) + g * 0.15
    if dirt is not None:
        rgb = rgb + (np.array((40, 44, 38), np.float32) - rgb) * (dirt[..., None] * 0.7)
    return rgb, h, 0.18 + algae * 0.2, 0.04, 0.35


def boards(seed, dirt=None):
    """Horizontal clapboard in flaking old white paint over grey wood; 8 boards of 16 px with a shadowed lap."""
    g = b.photo("Wood049", seed)
    grain = np.sin(X * 0.09 + pfbm(S, seed + 1, 3) * 7.0) * 0.5 + 0.5
    yin = (Y + 8) % 16  # laps off the texture edge, as with the shingles
    peel = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - 0.68) * 6.0, 0, 1)
    wood = b.tint((112, 102, 88), (78, 70, 60), grain)
    rgb = b.tint(PAINT, (170, 166, 150), grain * 0.2) * (1.0 + g[..., None] * 0.12)
    rgb = rgb + (wood - rgb) * peel[..., None]
    lap = yin >= 14
    rgb = np.where(lap[..., None], rgb * 0.55, rgb * (0.92 + yin[..., None] / 16 * 0.1))
    h = np.where(lap, 0.2, 0.45 + yin / 16 * 0.4) - peel * 0.1 + g * 0.08
    if dirt is not None:
        rgb = rgb + (np.array((96, 98, 88), np.float32) - rgb) * (dirt[..., None] * 0.8)
    return rgb, h, 0.3 - peel * 0.1, 0.04, 0.25


def window(seed):
    """A four-light sash: painted frame and cross bar, grimy salt-streaked glass you can half see through."""
    g = b.photo("Wood049", seed)
    frame = (X < 9) | (X >= S - 9) | (Y < 9) | (Y >= S - 9) | (np.abs(X - S / 2 + 0.5) < 3.5) | (np.abs(Y - S / 2 + 0.5) < 3.5)
    streak = b.streaks(seed + 2)
    n = pfbm(S, seed + 1, 4)
    frame_rgb = np.array(PAINT, np.float32) * (0.85 + g[..., None] * 0.2)
    glass_rgb = b.tint((40, 52, 56), (126, 134, 128), streak * 0.5 + np.clip((n - 0.5) * 2, 0, 1) * 0.3)
    alpha = np.where(frame, 255.0, np.clip(150 + streak * 50 + np.clip((n - 0.5) * 60, 0, 30), 130, 215))
    rgb = np.where(frame[..., None], frame_rgb, glass_rgb)
    rgba = np.dstack([np.clip(rgb, 0, 255), alpha])
    return rgba, np.where(frame, 0.7, 0.3), np.where(frame, 0.3, 0.85), 0.04, 0.0


def subfloor(seed):
    """Underside of the floor: dark wet planks running along x, a heavier joist every 64 px."""
    g = b.photo("Wood051", seed)
    grain = np.sin(X * b.TAU / S * 2 + pfbm(S, seed + 1, 3) * 6.0) * 0.5 + 0.5  # two waves across: it wraps
    seam = ((Y + 16) % 32) < 1.5
    joist = (Y % 64 >= 24) & (Y % 64 < 40)
    rgb = b.tint((84, 66, 50), (54, 42, 34), grain * 0.6) * (1.0 + g[..., None] * 0.3)
    rgb = np.where(joist[..., None], rgb * 0.7, np.where(seam[..., None], rgb * 0.4, rgb))
    wet = np.clip((pfbm(S, seed + 4, 4) - 0.5) * 3, 0, 1)
    rgb = rgb * (1 - wet[..., None] * 0.25)
    return rgb, np.where(joist, 0.75, np.where(seam, 0.1, 0.5)) + g * 0.1, 0.25 + wet * 0.35, 0.04, 0.5


def door_half(seed, top):
    """Half of a six-panel door in faded green paint, peeling at the bottom; knob on the lower half, a peephole above."""
    g = b.photo("Wood049", seed)
    grain = np.sin(Y * 0.08 + pfbm(S, seed + 1, 3) * 5.0) * 0.5 + 0.5
    rgb = b.tint((96, 112, 102), (78, 92, 84), grain * 0.4) * (1.0 + g[..., None] * 0.15)
    h = np.full((S, S), 0.6, np.float32)
    panels = [(20, 60), (68, 108)]
    rows = [(14, 56), (66, 114)] if top else [(10, 52), (62, 114)]
    for x0, x1 in panels:
        for y0, y1 in rows:
            inner = (X >= x0) & (X < x1) & (Y >= y0) & (Y < y1)
            edge = inner & ((X < x0 + 3) | (X >= x1 - 3) | (Y < y0 + 3) | (Y >= y1 - 3))
            rgb = np.where(edge[..., None], rgb * 0.62, np.where(inner[..., None], rgb * 0.9, rgb))
            h = np.where(edge, 0.3, np.where(inner, 0.45, h))
    peel = np.clip((pfbm(S, seed + 2, 4, grids=(8, 16, 32, 64)) - (0.5 if not top else 0.66)) * 5.0, 0, 1)
    rgb = rgb + (b.tint((104, 92, 76), (72, 62, 52), grain) - rgb) * peel[..., None]
    if top:
        hole = np.hypot(X - 64, Y - 40) < 3.5
        rgb = np.where(hole[..., None], np.array((150, 130, 70), np.float32), rgb)
    else:
        knob = np.hypot(X - 108, Y - 8) < 6
        rgb = np.where(knob[..., None], np.array((156, 128, 66), np.float32) * (0.8 + g[..., None] * 0.4), rgb)
        h = np.where(knob, 0.95, h)
    return rgb, h, 0.28, 0.04, 0.2


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def door_block(name):
    """Eight vanilla door models on our two textures, the 32 blockstate variants, an item, loot from the lower half."""
    for half in ("bottom", "top"):
        for side in ("left", "right"):
            for op in ("", "_open"):
                write(b.MODELS / f"{name}_{half}_{side}{op}.json", {"parent": f"minecraft:block/door_{half}_{side}{op}",
                      "textures": {"bottom": NS + name + "_bottom", "top": NS + name + "_top"}})
    closed = {"east": 0, "south": 90, "west": 180, "north": 270}
    open_l = {"east": 90, "south": 180, "west": 270, "north": 0}
    open_r = {"east": 270, "south": 0, "west": 90, "north": 180}
    variants = {}
    for facing in closed:
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for op in ("false", "true"):
                    v = {"model": f"{NS}{name}_{part}_{hinge}{'_open' if op == 'true' else ''}"}
                    rot = (open_l if hinge == "left" else open_r)[facing] if op == "true" else closed[facing]
                    if rot:
                        v["y"] = rot
                    variants[f"facing={facing},half={half},hinge={hinge},open={op}"] = v
    write(b.ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    write(b.ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}{name}_bottom_left"}})
    table = LOOT / f"{name}.json"
    if not table.exists():  # make_level_block_drops.py swaps the item for materials and keeps the lower-half condition
        write(table, {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item",
              "name": f"noclip_backrooms:{name}"}], "conditions": [{"condition": "minecraft:survives_explosion"},
              {"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{name}",
               "properties": {"half": "lower"}}]}], "random_sequence": f"noclip_backrooms:blocks/{name}"})


def main():
    v = lambda seed, k: seed + 1000 * k  # noqa: E731
    made = []
    made += b.block("l7_house_shingles", [("", shingles(1101)), ("_v1", shingles(v(1101, 1))),
                                          ("_1", shingles(v(1101, 2), b.stain(1102)))], [5, 5, 2])
    made += b.block("l7_house_trim", [("", boards(1111)), ("_v1", boards(v(1111, 1))),
                                      ("_3", boards(v(1111, 2), b.streaks(1112)))], [5, 5, 2])
    made += b.block_rgba("l7_house_window", window(1121))
    b.save_pbr("l7_house_subfloor", *subfloor(1131))
    made.append("l7_house_subfloor")
    b.save_pbr("l7_house_door_bottom", *door_half(1141, False))  # a door does not tile: left out of the seam check
    b.save_pbr("l7_house_door_top", *door_half(1142, True))
    # the stair takes the plain shingle texture; uvlock keeps the courses level on every facing
    props.stair("l7_house_shingle_stair", NS + "l7_house_shingles")
    door_block("l7_house_door")
    for f in sorted(b.MODELS.glob("l7_wet_carpet*.json")):
        write(f, b.variant_model(f.stem))
    b.self_check(made)
    door = np.asarray(Image.open(b.TEX_BASE / "l7_house_door_bottom.png"))
    assert door.shape == (S, S, 3), door.shape
    print("wrote", len(made), "textures, the shingle stair, the door and the carpet undersides")


if __name__ == "__main__":
    main()
