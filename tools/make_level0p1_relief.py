"""Gives some Level 0.1 full blocks real grooves: py -I tools/make_level0p1_relief.py (re-runnable).

The block stays a full cube to the game. Every face keeps a flush outer rim (no see-through between blocks) and only
the seams drawn inside the texture are sunk. All groove quads carry the face's cullface, so buried faces cost nothing.
"""
import json
from pathlib import Path

DIR = Path(__file__).resolve().parents[1] / "src/main/resources/assets/noclip_backrooms/models/block/level0p1"

# template: (groove depth, groove width, groove centres along both axes), in 1/16 block
TEMPLATES = {"relief_panel": (0.5, 0.5, [8]), "relief_tile": (0.25, 0.5, [2, 4, 6, 8, 10, 12, 14])}
BLOCKS = {"hull_plate": "relief_panel", "inner_hull_plate": "relief_panel", "wall_panel": "relief_panel",
          "station_corridor_floor": "relief_panel", "kitchen_tile": "relief_tile"}

# face: (axis it looks along, side of the block it is on)
FACES = {"west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16), "north": (2, 0), "south": (2, 16)}


def build(depth, width, centres):
    spans, at = [], 0
    for c in centres:
        spans.append((at, c - width / 2))
        at = c + width / 2
    spans.append((at, 16))
    elements = []
    for face, (axis, side) in FACES.items():
        a, b = [i for i in range(3) if i != axis]
        inward = 1 if side == 0 else -1

        def element(sa, sb, near, far, faces):
            lo, hi = [0] * 3, [0] * 3
            lo[a], hi[a] = sa
            lo[b], hi[b] = sb
            lo[axis], hi[axis] = sorted((side + inward * near, side + inward * far))
            elements.append({"from": lo, "to": hi,
                             "faces": {f: {"texture": "#all", "cullface": face} for f in faces}})

        element((0, 16), (0, 16), depth, 16 - depth, [face])  # the groove floor
        names = {i: [f for f, (ax, _) in FACES.items() if ax == i] for i in (a, b)}  # [low side, high side]
        for sa in spans:
            for sb in spans:
                walls = [face]
                for i, span in ((a, sa), (b, sb)):  # only walls that look into a groove, never ones on the block edge
                    walls += [n for n, edge, end in zip(names[i], span, (0, 16)) if edge != end]
                element(sa, sb, 0, depth, walls)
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
        plates = (16 - len(spec[2]) * spec[1]) ** 2
        assert all(v == plates for v in area.values()), area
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
