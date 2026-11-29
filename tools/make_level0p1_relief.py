"""Gives some Level 0.1 full blocks real grooves: py -I tools/make_level0p1_relief.py (re-runnable).

The block stays a full cube to the game; only the seams drawn in the texture are sunk. All groove quads carry the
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


# template: (groove depth, grooves)
TEMPLATES = {
    "relief_panel": (0.5, grid(0.5, [8])),
    "relief_quarters": (0.5, grid(0.5, [4, 8, 12])),
    "relief_tile": (0.25, grid(0.5, [2, 4, 6, 8, 10, 12, 14])),
    # hull_seam: the rail (v 7.25..8.875) stays flush, a groove along each side of it, the vertical seam stops at it
    "relief_rail": (0.5, [(0, 6.75, 16, 7.25), (0, 8.875, 16, 9.375), (7.75, 0, 8.25, 7.25), (7.75, 8.875, 8.25, 16)]),
}
BLOCKS = {"hull_plate": "relief_panel", "inner_hull_plate": "relief_panel", "wall_panel": "relief_panel",
          "station_corridor_floor": "relief_panel", "deck_ceiling": "relief_panel", "deck_floor": "relief_quarters",
          "kitchen_tile": "relief_tile", "hull_seam": "relief_rail"}

# face: (axis it looks along, side of the block it is on)
FACES = {"west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16), "north": (2, 0), "south": (2, 16)}


def texture_axes(axis, side):
    """(u axis, u flipped, v axis, v flipped) of Minecraft's automatic UVs on one face."""
    if axis == 1:
        return 0, False, 2, side == 0
    return (2 if axis == 0 else 0), (axis, side) in ((0, 16), (2, 0)), 1, True


def build(depth, grooves):
    cuts = [sorted({0, 16, *(g[i] for g in grooves), *(g[i + 2] for g in grooves)}) for i in (0, 1)]
    us, vs = (list(zip(c, c[1:])) for c in cuts)

    def sunk(i, j):
        u, v = sum(us[i]) / 2, sum(vs[j]) / 2
        return any(g[0] < u < g[2] and g[1] < v < g[3] for g in grooves)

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

        element((0, 16), (0, 16), depth, 16 - depth, [face])  # the groove floor
        for i, su in enumerate(us):
            for j, sv in enumerate(vs):
                if sunk(i, j):
                    continue
                walls = [face]  # then only the walls that look into a groove, never ones on the block edge
                for di, dj in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    ni, nj = i + di, j + dj
                    if 0 <= ni < len(us) and 0 <= nj < len(vs) and sunk(ni, nj):
                        a, high, flip = (ua, di > 0, uflip) if di else (va, dj > 0, vflip)
                        walls.append(side_name(a, high != flip))
                element(su, sv, 0, depth, walls)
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
        sunk = sum(any(g[0] < x / 8 + 1 / 16 < g[2] and g[1] < y / 8 + 1 / 16 < g[3] for g in spec[1])
                   for x in range(128) for y in range(128)) / 64  # every groove sits on a 1/8 grid
        assert all(v == 256 - sunk for v in area.values()), (name, area, 256 - sunk)
        (DIR / f"{name}.json").write_text(json.dumps(model, separators=(",", ":")) + "\n", encoding="utf-8")
    count = 0
    for block, template in BLOCKS.items():
        for path in [DIR / f"{block}.json", *DIR.glob(f"{block}_v[0-9].json")]:
            model = json.loads(path.read_text(encoding="utf-8"))
            assert set(model["textures"]) == {"all"}, path
            model["parent"] = f"noclip_backrooms:block/level0p1/{template}"
            path.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
            count += 1
    print(f"{count} models use {len(TEMPLATES)} relief templates")


if __name__ == "__main__":
    main()
