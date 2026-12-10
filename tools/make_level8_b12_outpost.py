"""Level 8 B12: the Empty Nest's camp cot l8_cot (core/LongBedBlock): a one-cell model of a steel frame with olive canvas
(vanilla textures, so no other level's textures are borrowed), cut into head and foot by make_long_beds.halves, and its
blockstate. No loot table: the outpost's cots cannot be broken. Safe to run again.

    py -I tools/make_level8_b12_outpost.py
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from make_long_beds import ASSETS, halves, write  # noqa: E402

BED, LEVEL, AXIS = "l8_cot", "level8", 0


def leg(x, z):
    return {"from": [x, 0, z], "to": [x + 1.5, 6, z + 1.5], "faces": {f: {"texture": "#frame"} for f in
            ("north", "south", "east", "west", "down")}}


def model():
    canvas = {"from": [0.5, 5, 2], "to": [15.5, 6, 14], "faces": {
        "up": {"texture": "#canvas"}, "down": {"texture": "#canvas"},
        "north": {"texture": "#canvas"}, "south": {"texture": "#canvas"}, "east": {"texture": "#canvas"}, "west": {"texture": "#canvas"}}}
    rails = [{"from": [0, 5, z], "to": [16, 6.5, z + 1.5], "faces": {f: {"texture": "#frame"} for f in
              ("north", "south", "east", "west", "up", "down")}} for z in (1, 13.5)]
    pillow = {"from": [1, 6, 3], "to": [4, 7.2, 13], "faces": {f: {"texture": "#pillow"} for f in
              ("north", "south", "east", "west", "up")}}
    return {"parent": "minecraft:block/block", "textures": {"particle": "minecraft:block/green_wool", "canvas": "minecraft:block/green_wool",
            "frame": "minecraft:block/iron_block", "pillow": "minecraft:block/white_wool"},
            "elements": [canvas, *rails, pillow, leg(0.5, 1), leg(0.5, 13.5), leg(14, 1), leg(14, 13.5)]}


def main():
    models = ASSETS / "models/block" / LEVEL
    one = model()
    write(models / f"{BED}.json", one)
    for part, elements in halves(one, AXIS).items():
        write(models / f"{BED}_{part}.json", {**one, "elements": elements})
    variants = {}
    for facing, turn in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for part in ("head", "foot"):
            variant = {"model": f"noclip_backrooms:block/{LEVEL}/{BED}_{part}"}
            if turn:
                variant["y"] = turn
            variants[f"facing={facing},part={part}"] = variant
    write(ASSETS / f"blockstates/{BED}.json", {"variants": variants})


if __name__ == "__main__":
    main()
