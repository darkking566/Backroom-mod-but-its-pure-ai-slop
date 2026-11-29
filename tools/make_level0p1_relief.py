"""Gives some Level 0.1 full blocks real grooves: py -I tools/make_level0p1_relief.py (re-runnable).

The block stays a full cube to the game; only the seams and holes drawn in the texture are sunk. All groove quads carry the
face's cullface, so buried faces cost nothing.
shortcut: grooves run to the block edge so they join across blocks; next to a different solid block the groove end is a
tiny open slit. Cap the ends if that ever shows.
"""
import json
from pathlib import Path

DIR = Path(__file__).resolve().parents[1] / "src/main/resources/assets/noclip_backrooms/models/block/level0p1"



def grid(width, centres):
    """Groove rectangles (u0, v0, u1, v1) in texture space, 1/16 block: full-length lines both ways."""
    lines = [(c - width / 2, c + width / 2) for c in centres]
    return [(a, 0, b, 16) for a, b in lines] + [(0, a, 16, b) for a, b in lines]


def hole(u, v, ru, rv):
    """A stepped round hole centred on (u, v): three levels, 1, 2 and 3 deep, each a plus-shaped pair of rectangles."""
    snap = lambda x: round(x * 4) / 4
    return [(snap(u - ru * k * a), snap(v - rv * k * b), snap(u + ru * k * a), snap(v + rv * k * b), depth)
            for depth, k in ((1, 1), (2, .72), (3, .45)) for a, b in ((1, .6), (.65, 1))]


# template: (groove depth, grooves); a rectangle may carry its own depth as a fifth number, the deepest one wins
TEMPLATES = {
    "relief_panel": (0.5, grid(0.5, [8])),
    "relief_quarters": (0.5, grid(0.5, [4, 8, 12])),
    "relief_tile": (0.25, grid(0.5, [2, 4, 6, 8, 10, 12, 14])),
    # hull_seam: the rail (v 7.25..8.875) stays flush, a groove along each side of it, the vertical seam stops at it
    # damaged_wall and its variants draw their holes in different places (v2 has none: it uses relief_panel)
    "relief_hole": (0.5, grid(0.5, [8]) + hole(8.75, 8, 3.5, 3)),
    "relief_hole_low": (0.5, grid(0.5, [8]) + hole(8, 10.5, 2.25, 2)),
    "relief_hole_high": (0.5, grid(0.5, [8]) + hole(8.5, 5.5, 2, 1.75)),
    "relief_rail": (0.5, [(0, 6.75, 16, 7.25), (0, 8.875, 16, 9.375), (7.75, 0, 8.25, 7.25), (7.75, 8.875, 8.25, 16)]),
}
BLOCKS = {"hull_plate": "relief_panel", "inner_hull_plate": "relief_panel", "wall_panel": "relief_panel",
          "station_corridor_floor": "relief_panel", "deck_ceiling": "relief_panel", "deck_floor": "relief_quarters",
          "kitchen_tile": "relief_tile", "hull_seam": "relief_rail", "gym_wall": "relief_quarters",
          "kitchen_wall": "relief_tile", "damaged_wall": "relief_hole"}
# variants that differ from their block's template
MODELS = {"damaged_wall_v1": "relief_hole_low", "damaged_wall_v2": "relief_panel", "damaged_wall_v3": "relief_hole_high"}

# face: (axis it looks along, side of the block it is on)
FACES = {"west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16), "north": (2, 0), "south": (2, 16)}


def texture_axes(axis, side):
    """(u axis, u flipped, v axis, v flipped) of Minecraft's automatic UVs on one face."""
    if axis == 1:
        return 0, False, 2, side == 0
    return (2 if axis == 0 else 0), (axis, side) in ((0, 16), (2, 0)), 1, True


def depth_at(u, v, depth, grooves):
    return max((g[4] if len(g) > 4 else depth for g in grooves if g[0] < u < g[2] and g[1] < v < g[3]), default=0)


def build(depth, grooves):
    cuts = [sorted({0, 16, *(g[i] for g in grooves), *(g[i + 2] for g in grooves)}) for i in (0, 1)]
    us, vs = (list(zip(c, c[1:])) for c in cuts)

    depths = [[depth_at(sum(su) / 2, sum(sv) / 2, depth, grooves) for sv in vs] for su in us]
    floor = max(map(max, depths))

    elements = []
    for face, (axis, side) in FACES.items():
        ua, uflip, va, vflip = texture_axes(axis, side)
        inward = 1 if side == 0 else -1

        def element(su, sv, near, far, faces):
            lo, hi = [0] * 3, [0] * 3
            for a, span, flip in ((ua, su, uflip), (va, sv, vflip)):
                lo[a], hi[a] = (16 - span[1], 16 - span[0]) if flip else span
            lo[axis], hi[axis] = sorted((side + inward * near, side + inward * far))
            elements.append({"from": lo, "to": hi,
                             "faces": {f: {"texture": "#all", "cullface": face} for f in faces}})

        def side_name(a, high):
            return next(f for f, (ax, s) in FACES.items() if ax == a and (s == 16) == high)

        element((0, 16), (0, 16), floor, 16 - floor, [face])  # the deepest floor
        def deeper(i, j, than):
            return 0 <= i < len(us) and 0 <= j < len(vs) and depths[i][j] > than

        for j, sv in enumerate(vs):
            i = 0
            while i < len(us):
                top, start = depths[i][j], i
                key = (top, deeper(i, j - 1, top), deeper(i, j + 1, top))
                i += 1
                while i < len(us) and (depths[i][j], deeper(i, j - 1, top), deeper(i, j + 1, top)) == key:
                    i += 1  # merge cells that look the same into one box
                if top == floor:
                    continue
                walls = [face]  # then only the walls that look into something deeper, never ones on the block edge
                for wanted, a, high, flip in ((deeper(start - 1, j, top), ua, False, uflip), (deeper(i, j, top), ua, True, uflip),
                                              (key[1], va, False, vflip), (key[2], va, True, vflip)):
                    if wanted:
                        walls.append(side_name(a, high != flip))
                element((us[start][0], us[i - 1][1]), sv, top, floor, walls)
    return {"parent": "minecraft:block/block", "textures": {"particle": "#all"}, "elements": elements}


def main():
    for name, spec in TEMPLATES.items():
        model = build(*spec)
        area = {f: 0.0 for f in FACES}  # self-check: the flush plates plus grooves cover each face exactly once
        for e in model["elements"]:
            for f in e["faces"]:
                axis, side = FACES[f]
                if side in (e["from"][axis], e["to"][axis]):  # a quad on the block's own surface
                    a, b = [i for i in range(3) if i != axis]
                    area[f] += (e["to"][a] - e["from"][a]) * (e["to"][b] - e["from"][b])
        flush = sum(not depth_at(x / 8 + 1 / 16, y / 8 + 1 / 16, *spec) for x in range(128) for y in range(128)) / 64
        assert all(v == flush for v in area.values()), (name, area, flush)  # every edge sits on a 1/8 grid
        (DIR / f"{name}.json").write_text(json.dumps(model, separators=(",", ":")) + "\n", encoding="utf-8")
    count = 0
    for block, template in BLOCKS.items():
        for path in [DIR / f"{block}.json", *DIR.glob(f"{block}_v[0-9].json")]:
            model = json.loads(path.read_text(encoding="utf-8"))
            assert set(model["textures"]) == {"all"}, path
            model["parent"] = f"noclip_backrooms:block/level0p1/{MODELS.get(path.stem, template)}"
            path.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
            count += 1
    print(f"{count} models use {len(TEMPLATES)} relief templates")


if __name__ == "__main__":
    main()
