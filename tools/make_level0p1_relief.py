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


def build(depth, grooves, only=None, textures=None):
    """only: the faces that get the grooves (default all); textures: face -> texture key (default #all)."""
    cuts = [sorted({0, 16, *(g[i] for g in grooves), *(g[i + 2] for g in grooves)}) for i in (0, 1)]
    us, vs = (list(zip(c, c[1:])) for c in cuts)

    cut = [[depth_at(sum(su) / 2, sum(sv) / 2, depth, grooves) for sv in vs] for su in us]

    elements = []
    for face, (axis, side) in FACES.items():
        depths = cut if only is None or face in only else [[0] * len(vs) for _ in us]
        floor = max(map(max, depths))
        texture = textures[face] if textures else "#all"
        ua, uflip, va, vflip = texture_axes(axis, side)
        inward = 1 if side == 0 else -1

        def element(su, sv, near, far, faces):
            lo, hi = [0] * 3, [0] * 3
            for a, span, flip in ((ua, su, uflip), (va, sv, vflip)):
                lo[a], hi[a] = (16 - span[1], 16 - span[0]) if flip else span
            lo[axis], hi[axis] = sorted((side + inward * near, side + inward * far))
            elements.append({"from": lo, "to": hi,
                             "faces": {f: {"texture": texture, "cullface": face} for f in faces}})

        def side_name(a, high):
            return next(f for f, (ax, s) in FACES.items() if ax == a and (s == 16) == high)

        element((0, 16), (0, 16), floor, 16 - floor, [face])  # the deepest floor
        if not floor:
            continue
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


# ------------------------------------------------------------------ machines: positions measured off their textures

def slab(lo, hi, texture, uv, faces=("north", "south", "east", "west", "up", "down"), **extra):
    """One box with the same piece of texture on every face; extra goes on the element."""
    return {"from": [round(v, 4) for v in lo], "to": [round(v, 4) for v in hi],
            "faces": {f: {"texture": texture, "uv": [round(v, 4) for v in uv]} for f in faces}, **extra}


def on_front(u0, v0, u1, v1, z0, z1, texture, x=(0, 16), y=(0, 16), v=(0, 16), faces=None, **extra):
    """A box on a north-facing panel spanning x, y that shows rows v of the texture; (u0..v1) is in texture space."""
    sx = lambda u: x[1] - u / 16 * (x[1] - x[0])
    sy = lambda t: y[1] - (t - v[0]) / (v[1] - v[0]) * (y[1] - y[0])
    box = slab((sx(u1), sy(v1), z0), (sx(u0), sy(v0), z1), texture, (u0, v0, u1, v1), **extra)
    if faces:
        box["faces"] = {f: box["faces"][f] for f in faces}
    return box


def front_cube(depth, grooves):
    """A full cube whose north face (texture #front) is cut."""
    textures = {f: "#front" if f == "north" else "#top" if f in ("up", "down") else "#side" for f in FACES}
    return build(depth, grooves, only=("north",), textures=textures)["elements"]


def server_rack():
    return front_cube(0.5, [(1.75, c - 0.5, 14.5, c + 0.625) for c in (1.75, 3.5, 5.25, 7, 8.75, 10.5, 12.25, 14)])


def fridge():
    handles = [on_front(12.5, a, 13.625, b, -0.75, 0, "#front") for a, b in ((2.25, 6.625), (9.5, 14.125))]
    return front_cube(0.5, [(0, 7.5, 16, 8.25)]) + handles


def speaker():
    """The grille's slots on the underside; the blue lamp in the middle stays flush."""
    grooves = []
    for k in range(2, 14):
        a, b = 2 if k == 2 else k + 0.125, k + 0.875 if k < 13 else 14
        for v0, v1 in ((2, 7.25), (8.875, 14)) if a < 8.875 and b > 7.25 else ((2, 14),):
            grooves.append((a, v0, b, v1))
    textures = {f: "#bottom" if f == "down" else "#top" if f == "up" else "#side" for f in FACES}
    return build(0.75, grooves, only=("down",), textures=textures)["elements"]


def console(lit=True):
    """The keyboard moves to the front of the desk (it was under the screen) and gets raised keys; the screen gets a
    bezel."""
    base = {"from": [0, 0, 0], "to": [16, 8, 16],
            "faces": {f: {"texture": "#top" if f == "up" else "#side"} for f in FACES}}
    base["faces"]["up"]["uv"] = [0, 16, 16, 0]
    keys = []
    for u in (1.75 + 2.25 * k for k in range(6)):
        for v in (8.75, 10.75, 12.75):
            key = slab((u, 8, 16 - v - 1.375), (u + 1.625, 8.4, 16 - v), "#top", (u, v, u + 1.625, v + 1.375))
            key["faces"]["up"]["uv"] = [u, v + 1.375, u + 1.625, v]
            keys.append(key)
    tilt = {"angle": -22.5, "axis": "x", "origin": [8, 8, 12]}
    screen = {"from": [1, 8, 11], "to": [15, 14, 14], "rotation": tilt,
              "faces": {f: {"texture": "#side"} for f in ("north", "south", "east", "west", "up")}}
    screen["faces"]["north"] = {"texture": "#screen", "uv": [0, 1, 16, 13]}
    if lit:
        screen["faces"]["north"]["light_emission"] = 12
    bezel = [on_front(*r, 10.5, 11, "#screen", x=(1, 15), y=(8, 14), v=(1, 13), rotation=tilt)
             for r in ((0, 1, 16, 2.5), (0, 12.125, 16, 13), (0, 2.5, 1.75, 12.125), (14.25, 2.5, 16, 12.125))]
    return [base, screen, *keys, *bezel]


def stove():
    """The whole front texture now fits the 14 high body (its knobs were cut off); the oven window sinks."""
    body = slab((0, 0, 0.5), (16, 14, 16), "#side", (0, 0, 16, 16))
    body["faces"]["up"] = {"texture": "#top"}
    body["faces"]["north"] = {"texture": "#front", "uv": [0, 0, 16, 16]}
    front = dict(texture="#front", y=(0, 14))
    around = [on_front(*r, 0, 0.5, faces=("north", "east", "west", "up", "down"), **front)
              for r in ((0, 0, 16, 5.5), (0, 12.875, 16, 16), (0, 5.5, 2.5, 12.875), (13.625, 5.5, 16, 12.875))]
    knobs = [on_front(u - 0.5, 1, u + 0.5, 2.125, -0.75, 0, **front) for u in (3.625, 6.625, 9.625, 12.625)]
    return [body, *around, *knobs, on_front(2.75, 3, 13.375, 3.875, -0.75, 0, **front)]


def vent():
    """The glowing bars stand proud of the floor plate (its top texture is squeezed from 16 to 14)."""
    plate = slab((1, 0, 1), (15, 1.5, 15), "#side", (0, 0, 16, 16))
    plate["faces"]["up"] = {"texture": "#top", "uv": [0, 0, 16, 16]}
    at = lambda t: 1 + t * 0.875
    bars = [slab((at(u - 0.375), 1.5, at(1)), (at(u + 0.375), 2.25, at(15.25)), "#top", (u - 0.375, 1, u + 0.375, 15.25))
            for u in (2, 4, 6, 8, 10, 12, 14)]
    return [plate, *bars]


MACHINES = {"server_rack": server_rack, "fridge": fridge, "ceiling_speaker": speaker, "console": console,
            "broken_console": lambda: console(False), "stove": stove, "heat_vent": vent}


def machines():
    for name, make in MACHINES.items():
        path = DIR / f"{name}.json"
        textures = json.loads(path.read_text(encoding="utf-8"))["textures"]
        textures.setdefault("particle", textures.get("front", textures.get("side")))
        out = {"parent": "minecraft:block/block", "textures": textures, "elements": make()}
        for e in out["elements"]:
            assert all(-16 <= a <= b <= 32 for a, b in zip(e["from"], e["to"])), (name, e)
            assert all(q["texture"][1:] in textures for q in e["faces"].values()), (name, textures)
        path.write_text(json.dumps(out, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{len(MACHINES)} machine models rebuilt")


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
    machines()


if __name__ == "__main__":
    main()
