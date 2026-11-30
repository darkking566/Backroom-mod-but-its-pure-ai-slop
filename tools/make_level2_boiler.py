"""The Zero Boiler's furnace window (Level 2): a riveted iron hatch with a barred slot, dark when cold, glowing lit.

Writes its textures (with labPBR maps), models, blockstate, item definition, loot table and pickaxe tag entry.
Run from the repository root:  py -I tools/make_level2_boiler.py   then  py -I tools/make_level_block_drops.py
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "noclip_backrooms")
DATA = os.path.join(ROOT, "src", "main", "resources", "data")
TEX = os.path.join(ASSETS, "textures", "block", "level2")
NS = "noclip_backrooms:block/level2/"


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def texture(name, lit):
    rng = random.Random(215)
    img = Image.new("RGBA", (64, 64))
    spec = Image.new("RGBA", (64, 64), (90, 200, 0, 255))
    for y in range(64):
        for x in range(64):
            d = rng.randint(-7, 7)
            c = (46 + d, 40 + d, 36 + d)
            if x in (3, 4, 59, 60) or y in (3, 4, 59, 60):
                c = (74 + d, 62 + d, 52 + d)
            if (x % 14 in (8, 9)) and y in (8, 9, 54, 55):
                c = (120 + d, 108 + d, 96 + d)
            if 14 <= x < 50 and 20 <= y < 44:  # the slot
                if x % 8 in (0, 1) or y in (20, 21, 42, 43):
                    c = (28 + d, 24 + d, 22 + d)  # bars and frame
                elif lit:
                    heat = 1 - abs(y - 36) / 24
                    c = (255, int(90 + 140 * heat) + d, int(20 + 60 * heat))
                    spec.putpixel((x, y), (40, 10, 0, 230))  # labPBR emissive in alpha
                else:
                    c = (12, 10, 10)
            img.putpixel((x, y), tuple(max(0, min(255, v)) for v in c) + (255,))
    img.save(os.path.join(TEX, name + ".png"))
    Image.new("RGBA", (64, 64), (128, 128, 255, 255)).save(os.path.join(TEX, name + "_n.png"))
    spec.save(os.path.join(TEX, name + "_s.png"))
    write(os.path.join(ASSETS, "models", "block", "level2", name + ".json"),
          {"parent": "minecraft:block/cube_all", "textures": {"all": NS + name}})


texture("furnace_window", False)
texture("furnace_window_lit", True)
write(os.path.join(ASSETS, "blockstates", "furnace_window.json"),
      {"variants": {"lit=false": {"model": NS + "furnace_window"}, "lit=true": {"model": NS + "furnace_window_lit"}}})
write(os.path.join(ASSETS, "items", "furnace_window.json"),
      {"model": {"type": "minecraft:model", "model": NS + "furnace_window"}})
loot = os.path.join(DATA, "noclip_backrooms", "loot_table", "blocks", "furnace_window.json")
if not os.path.exists(loot):
    write(loot, {"type": "minecraft:block", "pools": [{"rolls": 1.0,
                 "conditions": [{"condition": "minecraft:survives_explosion"}],
                 "entries": [{"type": "minecraft:item", "name": "noclip_backrooms:furnace_window"}]}],
                 "random_sequence": "noclip_backrooms:blocks/furnace_window"})
tag = os.path.join(DATA, "minecraft", "tags", "block", "mineable", "pickaxe.json")
with open(tag, "rb") as f:
    text = f.read().decode("utf-8")
values = json.loads(text)["values"]
if "noclip_backrooms:furnace_window" not in values:
    nl = "\r\n" if "\r\n" in text else "\n"
    last = '"%s"' % values[-1]
    at = text.rindex(last) + len(last)
    with open(tag, "wb") as f:
        f.write((text[:at] + ',%s    "noclip_backrooms:furnace_window"' % nl + text[at:]).encode("utf-8"))
print("ok")
