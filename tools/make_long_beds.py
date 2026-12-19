"""Beds, cots and sleeping bags two cells long: stretches each one-cell model along its length, cuts it into head and
foot models and writes the blockstates (class: core/LongBedBlock). Loot tables are made to drop from the head only.

    py -I tools/make_long_beds.py [bed ids...]   (no ids: every bed)

The one-cell model stays as the item's model and as this tool's input, so the tool can be run again.
"""
import copy
import json
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RES / "assets/noclip_backrooms"
# id: (level folder, axis the north-facing model runs along: 0 = x, 2 = z)
BEDS = {
    "crew_bed": ("level0p1", 2), "bunk_bed": ("level0p1", 2),
    "clinic_bed": ("level1", 0), "hospital_bed": ("level1", 0), "cot": ("level1", 0), "bedroll": ("level1", 2),
    "cot_frame": ("level2", 0), "sleeping_mat": ("level2", 0),
    "meg_cot": ("level3", 2), "omega_cot": ("level4", 2), "camp_sleeping_bag": ("level4", 2),
    "l7_metal_bunk_bed": ("level7", 2),
    "l9_bed": ("level9", 2),
    "l11_bed_double": ("level11", 2), "l11_bed_single": ("level11", 2), "l11_bed_hotel": ("level11", 2), "l11_bed_hospital": ("level11", 2),
    "l13_resident_bed": ("level13", 2), "l13_bntg_bed": ("level13", 2),
}
# Textures with a pillow or a mark drawn on them: (the half that keeps it, the plain patch the other half shows)
ONCE = {
    "noclip_backrooms:block/level0p1/bed_top": ("foot", [0, 0, 16, 11]),
    "noclip_backrooms:block/level1/clinic_sheet": ("head", [0, 0, 16, 4]),
    "noclip_backrooms:block/level4/omega_cot": ("foot", [0, 4, 16, 16]),
}
LOW = {0: "west", 2: "north"}
HIGH = {0: "east", 2: "south"}


def halves(model, axis):
    """The model's elements, twice as long, as {"head": cells 0..16, "foot": cells 16..32 moved back to 0..16}."""
    lo = min(e["from"][axis] for e in model["elements"])
    hi = max(e["to"][axis] for e in model["elements"])
    new_lo, new_hi = max(lo, 0), 16 + min(hi, 16)

    def moved(c):
        return new_lo + (c - lo) * (new_hi - new_lo) / (hi - lo)

    parts = {"head": [], "foot": []}
    for element in model["elements"]:
        a, b = element["from"][axis], element["to"][axis]
        length = b - a
        if length > 8:  # frames and mattresses stretch
            start, end = moved(a), moved(b)
        elif a <= lo + 1.5:  # legs and pillows keep their size and stay at their end
            start, end = moved(a), moved(a) + length
        elif b >= hi - 1.5:
            start, end = moved(b) - length, moved(b)
        else:
            start, end = moved((a + b) / 2) - length / 2, moved((a + b) / 2) + length / 2
        for name, offset, cut_face in (("head", 0, HIGH[axis]), ("foot", 16, LOW[axis])):
            cell_start, cell_end = start - offset, end - offset
            s = max(cell_start, 0) if name == "foot" else cell_start
            t = min(cell_end, 16) if name == "head" else cell_end
            if t - s <= 0.001 or s >= 16 or t <= 0:
                continue
            piece = copy.deepcopy(element)
            piece["from"][axis], piece["to"][axis] = round(s, 3), round(t, 3)
            if (name == "head" and end > 16) or (name == "foot" and start < 16):
                piece["faces"].pop(cut_face, None)
            for side, face in piece["faces"].items():
                face.pop("cullface", None)
                texture = model["textures"].get(face["texture"].lstrip("#"))
                # the top takes the whole texture even without a uv
                if texture in ONCE and ONCE[texture][0] != name and (side == "up" or "uv" in face):
                    face["uv"] = ONCE[texture][1]
            if "rotation" in piece:
                piece["rotation"]["origin"][axis] = round(moved(piece["rotation"]["origin"][axis]) - offset, 3)
            parts[name].append(piece)
    return parts


def write(path, data):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def main(only=()):
    for bed, (level, axis) in BEDS.items():
        if only and bed not in only:
            continue
        models = ASSETS / "models/block" / level
        model = json.loads((models / f"{bed}.json").read_text(encoding="utf-8"))
        for part, elements in halves(model, axis).items():
            write(models / f"{bed}_{part}.json", {**model, "elements": elements})
        variants = {}
        for facing, turn in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            for part in ("head", "foot"):
                variant = {"model": f"noclip_backrooms:block/{level}/{bed}_{part}"}
                if turn:
                    variant["y"] = turn
                variants[f"facing={facing},part={part}"] = variant
        write(ASSETS / f"blockstates/{bed}.json", {"variants": variants})

        table_path = RES / f"data/noclip_backrooms/loot_table/blocks/{bed}.json"
        table = json.loads(table_path.read_text(encoding="utf-8"))
        head_only = {"condition": "minecraft:block_state_property", "block": f"noclip_backrooms:{bed}",
                     "properties": {"part": "head"}}
        for pool in table.get("pools", []):
            conditions = pool.setdefault("conditions", [])
            if head_only not in conditions:
                conditions.append(head_only)
        write(table_path, table)


if __name__ == "__main__":
    import sys
    main(set(sys.argv[1:]))
